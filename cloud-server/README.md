# Sync Cloud Hub (Oracle Cloud / umbrelOS)

Lightweight WebSocket relay + SQLite offline queue server for Sync.

## 1. Deploy on Oracle Cloud / umbrelOS

```bash
cd cloud-server
docker compose up -d --build
```

It listens on port `8716` and stores queued offline packets in `./data/sync_cloud.db`.

## 2. Connect via NetBird (Recommended)

1. Install **NetBird** on your Oracle Cloud VM (`umbrelOS`), Windows PC, and Android phone.
2. Do **not** expose port `8716` to the public internet in OCI Security List — keep it inside your NetBird mesh (`100.x.x.x`).
3. In Sync Settings (both Desktop and Android):
   - Enable **Cloud Sync**
   - **Server URL:** `ws://<oci-netbird-ip>:8716` (or `wss://...` if behind HTTPS reverse proxy)
   - **Room Token:** any strong secret string shared across your devices (must match `SYNC_ROOM_TOKEN` if set).
