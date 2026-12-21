import asyncio
import http
import json
import logging
import os
import sqlite3
import time
from typing import Dict, Any

import websockets
from websockets.server import WebSocketServerProtocol

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
)
log = logging.getLogger("sync-cloud")

PORT = int(os.environ.get("SYNC_CLOUD_PORT", "8716"))
DB_PATH = os.environ.get("SYNC_CLOUD_DB", "/data/sync_cloud.db")
MAX_QUEUE_PER_DEVICE = int(os.environ.get("SYNC_MAX_QUEUE", "100"))
MAX_QUEUED_PACKET_BYTES = int(os.environ.get("SYNC_MAX_PACKET_BYTES", "262144"))  # 256 KB
REQUIRED_TOKEN = os.environ.get("SYNC_ROOM_TOKEN", "").strip()

# rooms[room_token][device_id] = {"ws": WebSocketServerProtocol, "identity": dict}
rooms: Dict[str, Dict[str, Dict[str, Any]]] = {}


def init_db() -> sqlite3.Connection:
    os.makedirs(os.path.dirname(DB_PATH) or ".", exist_ok=True)
    conn = sqlite3.connect(DB_PATH)
    conn.execute(
        """
        CREATE TABLE IF NOT EXISTS offline_queue (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            room_token TEXT NOT NULL,
            target_device_id TEXT NOT NULL,
            from_device_id TEXT NOT NULL,
            payload TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )
        """
    )
    conn.execute(
        "CREATE INDEX IF NOT EXISTS idx_queue_target ON offline_queue (room_token, target_device_id, id)"
    )
    conn.commit()
    return conn


db = init_db()


def enqueue_packet(room_token: str, target_id: str, from_id: str, payload: str) -> None:
    if len(payload.encode("utf-8")) > MAX_QUEUED_PACKET_BYTES:
        log.debug("Skipping offline queue for oversized packet (%d bytes)", len(payload))
        return
    db.execute(
        "INSERT INTO offline_queue (room_token, target_device_id, from_device_id, payload, created_at) VALUES (?, ?, ?, ?, ?)",
        (room_token, target_id, from_id, payload, int(time.time())),
    )
    # Trim oldest if exceeding MAX_QUEUE_PER_DEVICE
    db.execute(
        """
        DELETE FROM offline_queue
        WHERE room_token = ? AND target_device_id = ?
          AND id NOT IN (
            SELECT id FROM offline_queue
            WHERE room_token = ? AND target_device_id = ?
            ORDER BY id DESC LIMIT ?
          )
        """,
        (room_token, target_id, room_token, target_id, MAX_QUEUE_PER_DEVICE),
    )
    db.commit()


def pop_queued_packets(room_token: str, target_id: str):
    cur = db.execute(
        "SELECT id, from_device_id, payload FROM offline_queue WHERE room_token = ? AND target_device_id = ? ORDER BY id ASC",
        (room_token, target_id),
    )
    rows = cur.fetchall()
    if rows:
        db.execute(
            "DELETE FROM offline_queue WHERE room_token = ? AND target_device_id = ?",
            (room_token, target_id),
        )
        db.commit()
    return rows


async def send_json(ws: WebSocketServerProtocol, data: Dict[str, Any]) -> None:
    await ws.send(json.dumps(data, separators=(",", ":")))


async def handle_client(ws: WebSocketServerProtocol) -> None:
    room_token = None
    device_id = None
    try:
        raw = await asyncio.wait_for(ws.recv(), timeout=15)
        hello = json.loads(raw)
        if hello.get("type") != "hello":
            await ws.close(1008, "Expected hello")
            return

        room_token = str(hello.get("roomToken", "")).strip()
        device_id = str(hello.get("deviceId", "")).strip()
        identity = hello.get("identity")

        if not room_token or not device_id or not isinstance(identity, dict):
            await ws.close(1008, "Invalid hello")
            return

        if REQUIRED_TOKEN and room_token != REQUIRED_TOKEN:
            await ws.close(1008, "Unauthorized room token")
            return

        room = rooms.setdefault(room_token, {})
        old = room.get(device_id)
        if old and old["ws"] is not ws:
            try:
                await old["ws"].close(1000, "Replaced by newer connection")
            except Exception:
                pass

        room[device_id] = {"ws": ws, "identity": identity}
        log.info("Device online: %s (room=%s..., peers=%d)", device_id, room_token[:4], len(room))

        # Send existing online peers to newly connected device
        for peer_id, peer in list(room.items()):
            if peer_id != device_id:
                await send_json(ws, {"type": "peer_online", "deviceId": peer_id, "identity": peer["identity"]})
                try:
                    await send_json(peer["ws"], {"type": "peer_online", "deviceId": device_id, "identity": identity})
                except Exception:
                    pass

        # Flush offline queued packets for this device
        queued = pop_queued_packets(room_token, device_id)
        for _, from_id, payload_str in queued:
            try:
                payload_obj = json.loads(payload_str)
            except Exception:
                payload_obj = payload_str
            await send_json(ws, {"type": "packet", "from": from_id, "payload": payload_obj})

        async for msg in ws:
            frame = json.loads(msg)
            ftype = frame.get("type")
            if ftype == "ping":
                await send_json(ws, {"type": "pong"})
                continue

            if ftype == "packet":
                target_id = str(frame.get("to", "")).strip()
                payload = frame.get("payload")
                if not target_id or payload is None:
                    continue
                target = room.get(target_id)
                if target:
                    try:
                        await send_json(target["ws"], {"type": "packet", "from": device_id, "payload": payload})
                        continue
                    except Exception:
                        pass
                # Target offline: queue small packets for delivery on reconnect
                enqueue_packet(room_token, target_id, device_id, json.dumps(payload, separators=(",", ":")))

    except (asyncio.TimeoutError, websockets.ConnectionClosed):
        pass
    except Exception as exc:
        log.warning("Client error (%s): %s", device_id, exc)
    finally:
        if room_token and device_id and room_token in rooms:
            room = rooms[room_token]
            entry = room.get(device_id)
            if entry and entry["ws"] is ws:
                del room[device_id]
                log.info("Device offline: %s", device_id)
                for peer in list(room.values()):
                    try:
                        await send_json(peer["ws"], {"type": "peer_offline", "deviceId": device_id})
                    except Exception:
                        pass
                if not room:
                    del rooms[room_token]


ICON_SVG = (
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 128 128" width="128" height="128">'
    '<rect x="0" y="0" width="128" height="128" rx="28" ry="28" fill="#F9DF9F"/>'
    '<circle cx="105" cy="24" r="4.5" fill="#F4B41A"/>'
    '<circle cx="97" cy="21" r="1.8" fill="#F4B41A"/>'
    '<circle cx="111" cy="34" r="2.6" fill="#E63946"/>'
    '<circle cx="18" cy="38" r="2.6" fill="#E63946"/>'
    '<circle cx="23" cy="83" r="4.5" fill="#F4B41A"/>'
    '<circle cx="29" cy="89" r="1.8" fill="#F4B41A"/>'
    '<circle cx="34" cy="108" r="2.6" fill="#E63946"/>'
    '<circle cx="102" cy="100" r="2.2" fill="#F4B41A"/>'
    '<circle cx="27" cy="70" r="3.2" fill="#FFFFFF"/>'
    '<circle cx="100" cy="40" r="1.6" fill="#FFFFFF"/>'
    '<circle cx="64" cy="64" r="33" fill="#49B694" stroke="#2D2D2D" stroke-width="3.2"/>'
    '<circle cx="64" cy="64" r="27.5" fill="none" stroke="#2D2D2D" stroke-width="1.6" '
    'stroke-linecap="round" stroke-dasharray="14 5 2 5 22 6"/>'
    '<path d="M 48 59 A 17 17 0 0 1 75 49 L 75 44.5 A 2 2 0 0 1 79 44.5 L 79 53.5 '
    'A 2.5 2.5 0 0 1 76.5 56 L 67.5 56 A 2 2 0 0 1 67.5 52 L 71.8 52 '
    'A 12.5 12.5 0 0 0 52.2 61 A 2.2 2.2 0 0 1 48 59 Z" '
    'fill="#FFFFFF" stroke="#2D2D2D" stroke-width="2.4" stroke-linejoin="round"/>'
    '<path d="M 80 69 A 17 17 0 0 1 53 79 L 53 83.5 A 2 2 0 0 1 49 83.5 L 49 74.5 '
    'A 2.5 2.5 0 0 1 51.5 72 L 60.5 72 A 2 2 0 0 1 60.5 76 L 56.2 76 '
    'A 12.5 12.5 0 0 0 75.8 67 A 2.2 2.2 0 0 1 80 69 Z" '
    'fill="#FFFFFF" stroke="#2D2D2D" stroke-width="2.4" stroke-linejoin="round"/>'
    '</svg>'
).encode("utf-8")


async def process_request(path: str, request_headers):
    upgrade = (request_headers.get("Upgrade") or "").lower()
    if upgrade == "websocket":
        return None
    if path.startswith("/favicon.ico") or path.startswith("/icon.svg"):
        return (http.HTTPStatus.OK, [("Content-Type", "image/svg+xml")], ICON_SVG)
    online_count = sum(len(r) for r in rooms.values())
    queued_count = db.execute("SELECT COUNT(*) FROM offline_queue").fetchone()[0]
    body = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Sync Cloud</title>
<link rel="icon" type="image/svg+xml" href="/icon.svg">
<style>
  body{{margin:0;min-height:100vh;display:grid;place-items:center;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;background:#ECE7DD;color:#262421}}
  @media(prefers-color-scheme:dark){{body{{background:#161618;color:#F5F3EE}}.card{{background:#242427;border-color:rgba(255,255,255,.10)}}.tile{{background:#2B2B2F}}.muted{{color:#9E9B95}}}}
  .card{{width:min(420px,90vw);background:#F7F4EC;border:1px solid rgba(0,0,0,.07);border-radius:26px;padding:24px;box-shadow:0 12px 32px rgba(0,0,0,.08)}}
  .row{{display:flex;align-items:center;gap:14px;margin-bottom:18px}}
  .dot{{width:10px;height:10px;border-radius:50%;background:#2E9B77;box-shadow:0 0 0 4px rgba(46,155,119,.18)}}
  .grid{{display:grid;grid-template-columns:1fr 1fr;gap:12px}}
  .tile{{background:#ECE7DD;border-radius:18px;padding:14px}}
  .val{{font-size:24px;font-weight:700;margin-top:4px}}
  .muted{{color:#6A665E;font-size:12px}}
</style>
</head>
<body>
  <main class="card">
    <div class="row">
      <img src="/icon.svg" width="44" height="44" alt="Sync Cloud">
      <div style="flex:1">
        <div style="font-size:18px;font-weight:700">Sync Cloud</div>
        <div class="muted">WireGuard Relay · 10.8.0.1:8716</div>
      </div>
      <div class="dot" title="Online"></div>
    </div>
    <div class="grid">
      <div class="tile"><div class="muted">Connected devices</div><div class="val">{online_count}</div></div>
      <div class="tile"><div class="muted">Queued packets</div><div class="val">{queued_count}</div></div>
    </div>
  </main>
</body>
</html>""".encode("utf-8")
    return (http.HTTPStatus.OK, [("Content-Type", "text/html; charset=utf-8")], body)


async def main() -> None:
    log.info("Starting Sync Cloud Relay on 0.0.0.0:%d (db=%s)", PORT, DB_PATH)
    async with websockets.serve(
        handle_client,
        "0.0.0.0",
        PORT,
        process_request=process_request,
        max_size=4 * 1024 * 1024,
        ping_interval=30,
        ping_timeout=15,
    ):
        await asyncio.Future()


if __name__ == "__main__":
    asyncio.run(main())
