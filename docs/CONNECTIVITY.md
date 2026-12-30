# Sync Connectivity, Bluetooth & Troubleshooting Guide

Authoritative reference for how **Sync** (`desktop` + `android`) discovers, authenticates, and maintains connections across **LAN / Wi-Fi**, **WireGuard**, and **Bluetooth (RFCOMM)** — plus the exact root causes and fixes found in production. For overall repo architecture and build/release details, see [ARCHITECTURE.md](ARCHITECTURE.md).

---

## 1. Link Providers & Config Locations

| Provider ID | Transport | Ports / UUID | Default on Desktop | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `lan` | UDP discovery + TCP/TLS (protocol v8) | UDP `1716`, TCP `1716-1764`, mDNS `_kdeconnect._udp` | `enabled` | Primary fast path for clipboard, files, screen mirroring |
| `bluetooth` | RFCOMM + custom multiplexer (`Multiplexing protocol.md`) | UUID `185f3df4-3268-4e3f-9fca-d4d5059915bd` | `enabled` (`disabled_providers_v2` defaults to `cloud, loopback`) | Fallback only; lower bandwidth. Stability fixes are merged in source (Section 3A). |
| `cloud` | WebSocket relay (`ws://` / `wss://`) — **legacy, UI removed in `v1.0.9+`** | Configured via `cloud_server_url` + `cloud_room_token` | `disabled` | No relay container runs by default |
| `loopback` | Localhost test provider | n/a | `disabled` | Testing only |

### Config Paths (never commit or share private keys)
- **Windows Desktop:** `%LOCALAPPDATA%\kdeconnect\config` (`[General]`), `trusted_devices`, `certificate.pem`, `privateKey.pem`
  - Keys: `disabled_providers_v2`, `customDevices`, `name`, `keyAlgorithm`, `cloud_server_url`, `cloud_room_token`
  - Installed binaries: `C:\Program Files\Sync\bin\` (`sync-app.exe`, `sync-indicator.exe`, `sync-cli.exe`, `dbus-daemon.exe`)
  - Note: `qt.conf` sits in `C:\Program Files\Sync\bin\qt.conf` pointing `Plugins = plugins` (`qopensslbackend.dll` + `qschannelbackend.dll`).
- **Android (`com.svishops.sync` / `com.svishops.sync.debug`):**
  - SharedPreferences: `<package>_preferences.xml` (`bluetooth_enabled`, `cloud_enabled`, `device_id_preference`, `device_name_preference`)
  - Trusted peers: `trusted_devices.xml` and `<peerDeviceId>.xml`
- **Source Reference:**
  - Desktop LAN: `desktop/core/backends/lan/lanlinkprovider.cpp`
  - Desktop BT: `desktop/core/backends/bluetooth/bluetoothlinkprovider.cpp`, `bluetoothlinkproviderimpl.cpp`
  - Desktop Cloud: `desktop/core/backends/cloud/cloudlinkprovider.cpp`
  - Desktop Config: `desktop/core/kdeconnectconfig.cpp`
  - Android LAN: `android/src/main/java/org/kde/kdeconnect/backends/lan/LanLinkProvider.kt`
  - Android BT: `android/src/main/java/org/kde/kdeconnect/backends/bluetooth/BluetoothLinkProvider.kt`

---

## 2. Protocol v8 Handshake Contract (Important)

Do **not** confuse UDP discovery packets with TCP connection packets:

1. **UDP Discovery Packet (`toUdpDiscoveryPacket`, port `1716`):**
   - Contains `deviceId`, `deviceName`, `protocolVersion` (`8`), `tcpPort` (`1716-1764`).
   - Does **not** contain `targetDeviceId`.
   - Desktop listens on `QHostAddress::Any:1716` (`ShareAddress`); Android listens on `*:1716`.
   - Rate limit: `500 ms` per IP and per `deviceId` on both sides.
2. **TCP Connection Packet (`toConnectionPacket`, sent by the TCP client to peer's `tcpPort`):**
   - **Must** include `targetDeviceId` (validated by `DeviceInfo::isValidConnectionPacket` on Desktop `lanlinkprovider.cpp:524` and `targetDeviceId` / `targetProtocolVersion` checks on Android `LanLinkProvider.kt:188`).
   - A manual TCP probe omitting `targetDeviceId` is **silently aborted** by Desktop (0 bytes replied).
3. **TLS Upgrade (inverted roles):**
   - TCP client becomes **TLS server** (`startServerEncryption()` on Desktop).
   - TCP server becomes **TLS client** (`startClientEncryption()` on Desktop).
   - Self-signed peer certificates are pinned to `trusted_devices` (`CN` must match `deviceId`).
4. **Encrypted Identity Exchange:**
   - Immediately after TLS succeeds, both sides exchange full `toIdentityPacket()` over the encrypted socket and verify `deviceId` and `protocolVersion` did not change.

---

## 3. Known Bugs & Root Causes

### A. Bluetooth Bugs (Desktop `bluetoothlinkproviderimpl.cpp`)
**Fixed in `v1.0.14`:**
1. **Heap leak every discovery cycle (`serviceDiscovered`):** `auto info = *(new QBluetoothServiceInfo(old_info));` leaked on every discovered service -> replaced with stack object `QBluetoothServiceInfo info(old_info);`.
2. **Stale server / dangling state on stop (`onStop`):** `mBluetoothServer->deleteLater()` did not stop `mServiceDiscoveryAgent` or immediately clear `mBluetoothServer = nullptr` -> now stops active discovery and nulls `mBluetoothServer`.
3. **Overlapping SDP discovery (`onStartDiscovery`):** 30-second timer called `mServiceDiscoveryAgent->start()` without checking `isActive()` -> guarded with `!mServiceDiscoveryAgent->isActive()`.
4. **Null dereference on disconnect (`clientIdentityReceived` / `serverDataReceived`):** `mSockets.take(peer)->deleteLater()` could dereference `nullptr` if `socketDisconnected` already removed `peer` -> guarded with null check.

**Operational note (pre-rebuild):** On Windows with Qt 6.12, enabling the `bluetooth` backend has coincided with `sync-indicator.exe` DBus hangs (`Did not receive a reply`), heap corruption (`0xc0000374` in `ntdll.dll`), and stack overflows (`0xc00000fd`). Keep `bluetooth` disabled in `%LOCALAPPDATA%\kdeconnect\config` until a rebuilt desktop installer is deployed. Meanwhile, disable Bluetooth on Android if Desktop BT is off so the phone stops spamming `BTLinkProvider/Client: IOException: read failed`.

### B. Portmaster / Firewall Dropping Inbound Connections
Windows Defender Firewall alone is **not** enough if **Safing Portmaster** is running:
- Earlier incident: Portmaster dropped inbound connections to `sync-indicator.exe` with `dropped: inbound connections blocked` from the phone's LAN IP (`192.168.29.x`).
- Required rules:
  - **Windows Firewall:** Allow inbound TCP & UDP `1714-1764` on `Any` profile.
  - **Portmaster:** Ensure `sync-indicator.exe` allows inbound connections for `scope matches LAN` (covers `192.168.29.0/24` and WireGuard `10.8.0.0/24`).
- Check Portmaster drops:
  ```powershell
  $log = Get-ChildItem "C:\ProgramData\Portmaster\logs" -Recurse -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
  Select-String -Path $log.FullName -Pattern "sync-indicator" | Select-Object -Last 30
  ```

### C. WireGuard (`10.8.0.x`), Multi-NIC Discovery & Fragmented UDP Drop (Major Bug)
- **Root cause found live:** Small UDP packets (`6 B`) pass both LAN (`192.168.29.x`) and WireGuard (`10.8.0.x`), whereas **1600 B fragmented UDP packets are silently dropped** on Windows (Ethernet MTU `1500`, WireGuard `1420`, Android `tun0` `1280`).
- Android `LanLinkProvider.kt` previously sent full `toIdentityPacket()` (with all capability lists, > 1,500 B) over UDP `1716` instead of a compact discovery packet like Desktop `deviceinfo.h`.
- **Fixed in `v1.0.14`** (`DeviceInfo.kt` + `LanLinkProvider.kt`): Android sends `toUdpDiscoveryPacket(tcpPort)` (~140 B, never fragments).
- UDP broadcast (`255.255.255.255`) and mDNS (`224.0.0.251`) **do not cross WireGuard** (`10.8.0.0/24`).
- Having a second VPN tunnel active (e.g., ProtonVPN `10.2.0.2`) causes Desktop `sendUdpDiscoveryPacket` to emit duplicate packets across all active IPv4 interfaces.
- **Config:** Add the peer's static WireGuard IP in **both** apps:
  - Desktop `%LOCALAPPDATA%\kdeconnect\config`: `customDevices=10.8.0.3` (comma-separated for multiple IPs; avoid relying on DHCP LAN IPs like `192.168.29.25` which change).
  - Android Sync app -> **Add devices by IP**: `10.8.0.2`.

### D. DBus Hangs on Windows
If `sync-cli.exe --list-devices` hangs or prints `error: Did not receive a reply`:
```powershell
Get-Process sync-indicator,sync-app,dbus-daemon -ErrorAction SilentlyContinue | Stop-Process -Force
Start-Process "C:\Program Files\Sync\bin\sync-indicator.exe"
Start-Sleep -Seconds 3
& "C:\Program Files\Sync\bin\sync-cli.exe" --list-backends
& "C:\Program Files\Sync\bin\sync-cli.exe" --list-devices
& "C:\Program Files\Sync\bin\sync-cli.exe" --list-available
```

### E. Legacy Cloud Relay (`cloud` provider)
- The Cloud/OCI UI was removed from both apps in `v1.0.9+`. The desktop `cloud` provider remains disabled by default in `kdeconnectconfig.cpp` (`disabled_providers_v2=cloud, loopback`).

---

## 4. Recommended Known-Good Config

### Windows Desktop (`%LOCALAPPDATA%\kdeconnect\config`)
```ini
[General]
keyAlgorithm=EC
disabled_providers_v2=loopback, cloud, bluetooth
name=SvishOps PC
customDevices=10.8.0.3
```

### Android (`com.svishops.sync` / `.debug`)
- Enable **LAN**; add **`10.8.0.2`** under **Add devices by IP** (and trust your home Wi-Fi network / disable battery optimization).
- Keep **Cloud** disabled (unless running the OCI relay).
- Keep **Bluetooth** disabled until the rebuilt Windows binary (with the fixes in Section 3A) is installed.

---

## 5. Fast Verification Commands

```powershell
# 1. Check Desktop daemon & backends (should return immediately, not hang)
& "C:\Program Files\Sync\bin\sync-cli.exe" --list-backends
& "C:\Program Files\Sync\bin\sync-cli.exe" --refresh
& "C:\Program Files\Sync\bin\sync-cli.exe" --list-available

# 2. Check active TCP 1716 connection
$p = Get-Process sync-indicator -ErrorAction SilentlyContinue
Get-NetTCPConnection -OwningProcess $p.Id -ErrorAction SilentlyContinue | Format-Table LocalAddress,LocalPort,RemoteAddress,RemotePort,State

# 3. Check Android side (if USB/ADB attached)
adb logcat -d | Select-String -Pattern "KDE/LanLinkProvider|LanLinkProvider|BTLinkProvider" | Select-Object -Last 30

# 4. Check Windows Event Log for recent Sync crashes
Get-WinEvent -FilterHashtable @{ LogName='Application'; Level=2; StartTime=(Get-Date).AddDays(-7) } -ErrorAction SilentlyContinue |
  Where-Object { $_.Message -match 'sync-indicator|sync-app|kdeconnect|dbus-daemon' } |
  Select-Object -First 10 TimeCreated, Id, Message
```

---

## 6. Companion Note: Syncthing `.stignore` (Separate App)

Syncthing never syncs `.stignore` between devices. To prevent stale `.stfolder (1)`, `.stfolder.removed-*`, `.thumbnails`, `.trashed-*`, and `desktop.ini` entries from reappearing, paste these **7 lines** into every shared folder's **Ignore Patterns** on Android, Windows, and OCI:

```text
(?d).*
(?d)(?i)*.ini
(?d)(?i)*.tmp
(?d)(?i)*.temp
(?d)(?i)thumbs.db
(?d)$*
(?d)~$*
```
*(Never delete the real `.stfolder` containing `syncthing-folder-*.txt`; only delete `.stfolder (1)`, `.stfolder (2)`, and `.stfolder.removed-*`.)*
