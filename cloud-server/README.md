# Sync Cloud Hub (Oracle Cloud / umbrelOS)

Lightweight WebSocket relay + SQLite offline queue server for Sync.

## 1. Deploy on Oracle Cloud / umbrelOS

```bash
cd cloud-server
docker compose up -d --build
```

It listens on port `8716` and stores queued offline packets in `./data/sync_cloud.db`.

## 2. Connect via WireGuard (Recommended)

1. Connect your Oracle Cloud VM (`wg0`), Windows PC, and Android phone to your **WireGuard** tunnel.
2. Bind port `8716` to your WireGuard interface (`10.8.0.1:8716:8716`) and keep it closed in your OCI Security List.
3. In Sync Settings (both Desktop and Android):
   - Enable **Cloud Sync**
   - **Server URL:** `ws://10.8.0.1:8716` (or `wss://...` if behind an HTTPS reverse proxy)
   - **Room Token:** strong shared secret matching `SYNC_ROOM_TOKEN` in `.env`.
