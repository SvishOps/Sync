# Sync Architecture & Maintainer Guide

Complete reference for how **Sync** works across Android, Windows, and Linux — including codebase layout, binaries, D-Bus IPC, transports, Protocol v8 pairing, plugins, screen mirroring, and the CI/release pipeline.

For step-by-step connection debugging (firewall, Safing Portmaster, WireGuard MTU fragmentation, Bluetooth, D-Bus hangs), see [CONNECTIVITY.md](CONNECTIVITY.md).

---

## 1. System Overview

Sync is a fork and rebrand of [KDE Connect](https://kdeconnect.kde.org/) combining the Android app (`android/`) and the Qt 6 / KDE Frameworks 6 desktop suite (`desktop/`) in one monorepo, plus a GitHub Pages site (`docs/`), CI workflows (`.github/workflows/build.yml`), and release tooling (`scripts/`).

```mermaid
flowchart LR
    subgraph Android["Android (com.svishops.sync / .debug)"]
        AUI["UI: Compose (Sync Beam, Drawer, Plugins) + legacy XML Fragments"]
        ABG["BackgroundService & PairingHandler"]
        APL["Plugins (Clipboard, Share, ScreenMirror, SMS, etc.)"]
        ABK["Backends: LAN (UDP/TCP+TLS) | Bluetooth (RFCOMM)"]
    end

    subgraph Transport["Local Network / Wireless"]
        LAN["Wi-Fi / LAN / WireGuard\nUDP 1716 discovery · TCP 1716-1764 TLS v8"]
        BT["Bluetooth RFCOMM\nUUID 185f3df4-... + multiplexer"]
    end

    subgraph Desktop["Desktop (Windows & Linux)"]
        DBK["Backends: LAN | Bluetooth"]
        CORE["Core library (Daemon, Device, PluginLoader, SslHelper)"]
        DPL["Plugins (Share, Clipboard, ScreenMirror, MPRIS, etc.)"]
        DBUS["Session D-Bus"]
        DAEMON["syncd / sync-indicator (TrayFlyout)"]
        APPS["sync-app (QML) · sync-cli · sync-sms · sync-handler"]
    end

    AUI --> ABG --> APL --> ABK
    ABK <--> LAN <--> DBK
    ABK <--> BT <--> DBK
    DBK --> CORE --> DPL
    CORE <--> DBUS
    DAEMON <--> DBUS
    APPS <--> DBUS
```

Key design choices in Sync:
- **Zero-cloud default:** Local Wi-Fi/LAN and Bluetooth RFCOMM are the active transports. The legacy `cloud` (WebSocket relay) UI was removed in `v1.0.9+`; `cloud` and `loopback` remain disabled by default in desktop config.
- **Unified rebrand:** Desktop executables are renamed to `sync-*` (`OUTPUT_NAME` in CMake), while keeping KDE Connect's underlying protocol v8, D-Bus namespaces, and `%LOCALAPPDATA%\kdeconnect` config compatibility.
- **Direct pairing UX:** Both platforms feature the **Sync Beam** radar, QR-code pairing (`Pair QR` hub attached to the bottom pill bar), protocol switcher popup, and automated readiness checks (Windows Firewall + BT power saving; Android Doze/battery optimization + BT state).

---

## 2. Repository Structure

```text
Sync/
├── android/                     # Android app (Kotlin/Java, Jetpack Compose + ViewBinding, Gradle)
│   ├── build.gradle.kts         # App ID (com.svishops.sync / .debug), SDK 23-37, signing, Compose
│   ├── src/main/java/org/kde/kdeconnect/
│   │   ├── backends/            # bluetooth/, cloud/ (legacy), lan/, loopback/
│   │   ├── plugins/             # 25 feature plugins (see Section 5)
│   │   ├── ui/                  # MainActivity, QrScannerActivity, Settings/Plugin XML screens
│   │   │   └── compose/         # PairingScreen (Sync Beam), SyncDrawerContent, PluginsScreen, etc.
│   │   └── *.kt                 # BackgroundService, Device, DeviceInfo, NetworkPacket, PairingHandler
│   └── README.md                # Android-specific summary and build commands
├── desktop/                     # Windows & Linux desktop suite (C++20, Qt 6.9+, KF 6.3+, CMake/Ninja)
│   ├── app/                     # sync-app (QML UI in app/qml/)
│   ├── cli/                     # sync-cli (command-line tool over D-Bus)
│   ├── core/                    # Shared core lib: daemon, device, config, SSL, packets, backends/
│   ├── daemon/                  # syncd (headless background daemon)
│   ├── dbusinterfaces/          # D-Bus interface wrappers
│   ├── declarativeplugin/       # QML plugin exposing core models/interfaces
│   ├── indicator/               # sync-indicator (system tray + TrayFlyout)
│   ├── plugins/                 # 32 desktop plugins (see Section 5)
│   ├── scripts/
│   │   ├── configure-windows-firewall.ps1  # Adds TCP/UDP 1714-1764 firewall rules
│   │   └── sync-installer.nsi              # Branded NSIS Windows installer
│   ├── smsapp/                  # sync-sms (desktop SMS viewer/sender)
│   ├── tests/                   # Qt/CTest automated test suite
│   ├── urlhandler/              # sync-handler (Windows "Send via Sync" & URL/tel handler)
│   ├── AGENTS.md / CONTRIBUTING.md         # Retained from upstream KDE Connect
│   └── README.md                # Desktop-specific summary and build commands
├── docs/
│   ├── ARCHITECTURE.md          # This document
│   ├── CONNECTIVITY.md          # Protocol v8 details, troubleshooting & known-good configs
│   ├── icon.png                 # App icon (sandal squircle)
│   └── index.html               # GitHub Pages product site (svishops.github.io/Sync)
├── scripts/
│   └── push-release.ps1         # Helper to commit, push main, bump/push v* tag
├── .github/workflows/
│   └── build.yml                # CI: Android APK, Linux tar.gz + tests, Windows Craft + NSIS exe
├── dist/                        # Local build/staging output (untracked/local artifacts)
├── CHANGELOG.md                 # Release notes (v1.0.0 - v1.0.16)
├── LICENSE                      # GNU GPL license text
└── README.md                    # Top-level overview, downloads, quick start
```

---

## 3. Desktop Architecture (`desktop/`)

### Executables

Defined via `OUTPUT_NAME` in each component's `CMakeLists.txt`:

| Binary | CMake Target | Source Dir | Role |
| :--- | :--- | :--- | :--- |
| `sync-app` | `kdeconnect-app` | `desktop/app/` | Main Qt Quick/QML window (`Main.qml`, `WelcomePage.qml`, `DevicePage.qml`, `Settings.qml`, `PluginSettings.qml`, remote input/media views). |
| `sync-indicator` | `kdeconnect-indicator` | `desktop/indicator/` | System tray icon and custom `TrayFlyout` popup with 1-tap Wi-Fi/LAN & Bluetooth toggles and device quick actions. On Windows, auto-started at sign-in and acts as the notification identity. |
| `syncd` | `kdeconnectd` | `desktop/daemon/` | Background daemon hosting `Daemon`, link providers, TLS certificates, and loaded plugins over session D-Bus. |
| `sync-cli` | `kdeconnect-cli` | `desktop/cli/` | Scriptable CLI (`--list-backends`, `--list-devices`, `--list-available`, `--refresh`, file sharing, etc.). |
| `sync-sms` | `kdeconnect-sms` | `desktop/smsapp/` | Standalone SMS/messaging app talking to the daemon over D-Bus. |
| `sync-handler` | `kdeconnect-handler` | `desktop/urlhandler/` | Handles `tel:`/`sms:` URLs and the Windows Explorer **Send via Sync** context menu (`"%1"`). |

### Windows Integration (`desktop/scripts/sync-installer.nsi`)

The NSIS installer installs to `C:\Program Files\Sync` (admin required) and automatically:
1. Stops any running `sync-*` / `kdeconnect-*` / `dbus-daemon.exe` processes before overwriting binaries.
2. Creates Start Menu and Desktop shortcuts for `Sync` (`sync-app.exe`), `Sync (System Tray)` (`sync-indicator.exe`), and `Uninstall Sync`.
3. Adds Windows Defender Firewall inbound allow rules for **TCP and UDP `1714-1764`** across all profiles (same rules as `configure-windows-firewall.ps1`).
4. Registers the Windows Explorer right-click **Send via Sync** entry pointing to `sync-handler.exe`.
5. Registers `AppUserModelId` notification entries so toasts display as **Sync** and persist in Action Center.
6. Disables Bluetooth adapter power saving (`MSPower_DeviceEnable` via WMI) for `VID_8087|BTH|Bluetooth` devices so Windows doesn't drop Bluetooth links.
7. Adds `SyncIndicator` to `HKLM\...\Run` so the tray flyout launches at sign-in.

> **Qt runtime layout:** On Windows, `bin\qt.conf` is generated during packaging so Qt locates bundled `plugins/` (including TLS backends) and `qml/` relative to `C:\Program Files\Sync\bin`.

---

## 4. Android Architecture (`android/`)

- **Namespace:** `org.kde.kdeconnect_tp`
- **Application ID:** `com.svishops.sync` (release) / `com.svishops.sync.debug` (debug & CI APK builds, signed with `android/debug.keystore`)
- **SDK targets:** `minSdk = 23`, `compileSdk = 37`, `targetSdk = 37`
- **Toolchain:** Kotlin + Java (`JVM 11`), core library desugaring, Jetpack Compose + ViewBinding, KSP, Kotlin Serialization.

### Key Layers

- **Core service & protocol:** `KdeConnect.kt`, `BackgroundService.kt`, `Device.kt`, `DeviceHost.kt`, `DeviceInfo.kt`, `NetworkPacket.kt`, `PairingHandler.kt`.
- **Backends (`backends/`):**
  - `lan/` — Primary Wi-Fi/LAN/WireGuard provider (UDP discovery on `1716`, TCP/TLS v8 on `1716-1764`, mDNS). Sends compact `toUdpDiscoveryPacket(tcpPort)` payloads to prevent MTU fragmentation.
  - `bluetooth/` — RFCOMM fallback provider using the KDE Connect multiplexing protocol (`desktop/core/backends/bluetooth/Multiplexing protocol.md`).
  - `cloud/` — Legacy WebSocket relay code (UI removed in `v1.0.9+`; unused by default).
  - `loopback/` — Development/testing loopback provider.
- **UI (`ui/` and `ui/compose/`):**
  - Hybrid Jetpack Compose + legacy XML/Fragment architecture hosted by `MainActivity.kt`.
  - Compose screens include `PairingScreen.kt` (Sync Beam radar, readiness pills, bottom protocol hub), `SyncDrawerContent.kt`, `PluginsScreen.kt`, `DevicePairingScreen.kt`, `CustomDevicesScreen.kt`, `ShareScreen.kt`, `AboutScreen.kt`, and `LicensesScreen.kt`.
  - Supporting Activities/Fragments include `QrScannerActivity.kt`, `SettingsFragment.kt`, `PluginSettingsActivity.kt`, `CustomDevicesActivity.kt`, and `TrustedNetworksActivity.kt`.

---

## 5. Transports, Protocol v8 & Pairing

### Link Providers

| Provider ID | Transport | Ports / UUID | Default on Desktop (`kdeconnectconfig.cpp`) |
| :--- | :--- | :--- | :--- |
| `lan` | UDP discovery + TCP/TLS (protocol v8) | UDP `1716`, TCP `1716-1764`, mDNS `_kdeconnect._udp` | Enabled |
| `bluetooth` | RFCOMM + custom multiplexer | UUID `185f3df4-3268-4e3f-9fca-d4d5059915bd` | Enabled |
| `cloud` | WebSocket relay (`ws://` / `wss://`) | Configured via `cloud_server_url` + `cloud_room_token` | Disabled (`disabled_providers_v2`) |
| `loopback` | Localhost test provider | n/a | Disabled (`disabled_providers_v2`) |

### Handshake Summary

1. **UDP Discovery (`1716`):** Peers broadcast/send a compact `toUdpDiscoveryPacket()` containing `deviceId`, `deviceName`, `protocolVersion` (`8`), and `tcpPort` (`1716-1764`). It omits `targetDeviceId` and stays well under typical MTUs.
2. **TCP Connection (`tcpPort`):** The initiating peer sends `toConnectionPacket()` which **must** include `targetDeviceId` (otherwise the receiver drops it silently).
3. **TLS Upgrade (inverted roles):** The TCP client calls `startServerEncryption()` and the TCP server calls `startClientEncryption()`. Self-signed peer certificates are pinned in `trusted_devices` (`CN` matches `deviceId`).
4. **Encrypted Identity Exchange:** Both sides exchange full `toIdentityPacket()` capabilities over the encrypted stream and verify `deviceId` and `protocolVersion`.

For packet-level quirks and production failure modes (Portmaster, WireGuard `10.8.0.x`, BT stability, D-Bus hangs), see [CONNECTIVITY.md](CONNECTIVITY.md).

### QR Pairing & Readiness Checks

- Desktop displays a QR code containing its connection info and certificate fingerprint so Android can open a direct TCP connection (with Bluetooth RFCOMM fallback when LAN is unavailable) and verify the TLS certificate automatically.
- **Windows readiness check:** Surfaces a one-click **`Fix Windows Access (Firewall + Bluetooth Power)`** action when inbound `1714-1764` rules are missing, hiding it once configured.
- **Android readiness check:** The bottom pill flags **`Fix Battery`** (launches Doze whitelist prompt) or **`BT Off`** as needed.

---

## 6. Plugin System

Both platforms communicate using JSON `NetworkPacket` messages (`type`, `id`, `body`, optional binary payload). Plugins declare incoming/outgoing packet types, are matched dynamically after the encrypted identity exchange, and can be toggled per device.

| Area | Android (`android/.../plugins/`) | Desktop (`desktop/plugins/`) |
| :--- | :--- | :--- |
| **Screen Mirroring** | `screenmirror` | `screenmirror` |
| **Clipboard & Share** | `clipboard`, `share`, `sftp` | `clipboard`, `share`, `sftp` |
| **Notifications** | `notifications`, `receivenotifications` | `notifications`, `sendnotifications` |
| **Calls, SMS & Contacts** | `telephony`, `sms`, `contacts` | `telephony`, `mmtelephony`, `sms`, `contacts` |
| **Input & Control** | `mousepad`, `mousereceiver`, `remotekeyboard`, `remotekeyboardime`, `inputdevicesreceiver`, `presenter`, `digitizer` | `mousepad`, `remotecontrol`, `remotekeyboard`, `shareinputdevices`, `shareinputdevicesremote`, `presenter`, `digitizer` |
| **Media & Audio** | `mpris`, `mprisreceiver`, `systemvolume` | `mpriscontrol`, `mprisremote`, `pausemusic`, `systemvolume`, `remotesystemvolume` |
| **Device Status & Actions** | `battery`, `connectivityreport`, `ping`, `findmyphone`, `findremotedevice`, `runcommand` | `battery`, `connectivity-report`, `ping`, `findmyphone`, `findthisdevice`, `lockdevice`, `runcommand`, `remotecommands`, `screensaver-inhibit`, `virtualmonitor` |

---

## 7. Screen Mirroring

Sync includes a native wireless screen mirroring plugin alongside optional `scrcpy` Pro Control:

- **Android (`android/src/main/java/org/kde/kdeconnect/plugins/screenmirror/`):**
  - `ScreenMirrorPlugin.kt` — Negotiates start/stop packets with the desktop.
  - `ScreenMirrorActivity.kt` — Requests Android `MediaProjection` permission via a user prompt (no Developer Options or USB debugging required).
  - `ScreenMirrorService.kt` — Foreground service capturing frames and registering `MediaProjection.Callback` (required on Android 14+).
- **Desktop (`desktop/plugins/screenmirror/`):**
  - `screenmirrorplugin.cpp` / `.h` — Hosts the viewer window, handles incoming frames with a single-render guard, and exposes optional `scrcpy` Pro Control when available.

---

## 8. Config & Runtime Data Locations

Never commit or share generated private keys or certificates.

- **Windows Desktop:** `%LOCALAPPDATA%\kdeconnect\`
  - `config` (`[General]`: `disabled_providers_v2`, `customDevices`, `name`, `keyAlgorithm`, optional legacy `cloud_server_url` / `cloud_room_token`)
  - `trusted_devices`, `certificate.pem`, `privateKey.pem`
  - Installed binaries: `C:\Program Files\Sync\bin\`
- **Linux Desktop:** `~/.config/kdeconnect/` (standard XDG config dir for KDE Connect)
- **Android:** App SharedPreferences (`<package>_preferences.xml`), `trusted_devices.xml`, and `<peerDeviceId>.xml` inside private app storage.

---

## 9. Build, CI & Release Pipeline

### Automated CI (`.github/workflows/build.yml`)

Triggered on pushes to `main`, tags matching `v*`, pull requests to `main`, and `workflow_dispatch`:

1. **`build-android` (Ubuntu, Temurin JDK 17):**
   - Runs `./gradlew assembleDebug` in `android/`.
   - Uploads `android/build/outputs/apk/debug/*.apk` as artifact `sync-android-debug-apk`.
2. **`build-desktop-linux` (Fedora Rawhide container):**
   - Installs Qt 6, KF 6, QCA, OpenSSL, Wayland, libei/libevdev, D-Bus, etc.
   - Configures with `cmake -B build -S desktop -G Ninja -DBUILD_TESTING=ON -DWITH_PULSEAUDIO=OFF` and builds.
   - Runs `dbus-run-session -- env QT_QPA_PLATFORM=offscreen ctest --test-dir build --output-on-failure`.
   - Stages via `DESTDIR="$PWD/pkg" cmake --install build` and archives `sync-linux-x86_64.tar.gz`.
3. **`build-desktop-windows` (Windows runner, KDE Craft + MSVC 2022):**
   - Uses cached `C:\CraftRoot` (`craft-win-qt6-v6`) with KDE GitHub mirrors.
   - Compiles `desktop/` via Craft, stages the archive, runs a PE-import graph pruner to strip unreferenced DLLs from `bin\` (while preserving TLS/OpenSSL/ANGLE/MSVC runtime DLLs), writes `bin\qt.conf`, and packages `sync-windows-setup.exe` with `makensis.exe` using `desktop/scripts/sync-installer.nsi`.
4. **`release` (runs on `v*` tags / `workflow_dispatch`):**
   - Publishes three assets to GitHub Releases:
     - `sync-android.apk`
     - `sync-windows-setup.exe`
     - `sync-linux-x86_64.tar.gz`

### Cutting a Release (`scripts/push-release.ps1`)

```powershell
# Auto-bumps patch version from latest v* tag, commits pending changes if -Message is given, pushes main & tag
./scripts/push-release.ps1 -Message "Short commit message"

# Or specify an explicit tag
./scripts/push-release.ps1 -Tag v1.0.14
```

Pushing the `v*` tag triggers `.github/workflows/build.yml`, which builds all three platforms and creates the GitHub Release automatically.
