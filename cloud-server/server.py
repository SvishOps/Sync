import asyncio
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


async def main() -> None:
    log.info("Starting Sync Cloud Relay on 0.0.0.0:%d (db=%s)", PORT, DB_PATH)
    async with websockets.serve(handle_client, "0.0.0.0", PORT, max_size=4 * 1024 * 1024, ping_interval=30, ping_timeout=15):
        await asyncio.Future()


if __name__ == "__main__":
    asyncio.run(main())
