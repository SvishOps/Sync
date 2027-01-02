<div align="center">
  <img src="docs/icon.png" width="96" height="96" alt="Sync Icon" />
  <h1>Sync</h1>
  <p>
    <strong>Your phone and PC, finally one workspace.</strong><br />
    Universal clipboard, LAN-speed file transfer, mirrored notifications, and zero-setup screen mirroring across Android, Windows, and Linux.
  </p>
  <p>
    <a href="https://svishops.github.io/Sync/">Website</a> &middot;
    <a href="https://github.com/SvishOps/Sync/releases/latest">Download</a> &middot;
    <a href="docs/ARCHITECTURE.md">Architecture</a> &middot;
    <a href="docs/CONNECTIVITY.md">Connectivity Guide</a> &middot;
    <a href="https://github.com/SvishOps/Sync/actions/workflows/build.yml">CI Builds</a>
  </p>
</div>

---

## Overview

Sync connects your Android phone with Windows and Linux over **TLS-encrypted local Wi-Fi / LAN** (with **Bluetooth RFCOMM** fallback) — no cloud accounts, no file-size limits, and no USB cables.

| Capability | What it does |
| :--- | :--- |
| **Zero-Setup Screen Mirroring** | Cast your phone screen to your desktop over Wi-Fi via Android `MediaProjection` — no Developer Options or USB debugging required (plus optional `scrcpy` Pro Control). |
| **Universal Clipboard** | Copy text, links, or 2FA codes on one device and paste immediately on the other. |
| **LAN-Speed File Drop** | Right-click any file in Windows Explorer (**Send via Sync**), drag and drop onto the Sync window, or tap your desktop in Android's Share Sheet. |
| **Actionable Notifications** | Read phone notifications on your PC and reply or dismiss them without picking up your phone. |
| **Remote Input & Media** | Use your phone as a wireless touchpad/keyboard and control desktop media playback. |
| **SMS, Calls & Device Tools** | View/send SMS, check battery/signal, ring your phone, lock your PC, and run custom commands. |

---

## Downloads

Installers and packages are published on the [Releases page](https://github.com/SvishOps/Sync/releases/latest) and [svishops.github.io/Sync](https://svishops.github.io/Sync/):

| Platform | Artifact | Notes |
| :--- | :--- | :--- |
| **Windows (x64)** | `sync-windows-setup.exe` | NSIS installer (`sync-app`, `sync-indicator`, `syncd`, `sync-cli`, `sync-sms`, `sync-handler`). Configures Firewall rules (`TCP/UDP 1714-1764`), **Send via Sync**, Bluetooth power settings, and tray autostart. |
| **Android** | `sync-android.apk` | Package ID: `com.svishops.sync.debug` (debug-signed CI build; release ID is `com.svishops.sync`). |
| **Linux (x64)** | `sync-linux-x86_64.tar.gz` | Prebuilt binaries and desktop integration (Qt 6 / KF 6). |

---

## Quick Start

1. **Install** `sync-windows-setup.exe` (Windows) or extract `sync-linux-x86_64.tar.gz` (Linux) on your PC, and install `sync-android.apk` on your Android phone.
2. **Connect** both devices to the same Wi-Fi network (or enable **Bluetooth** on both). For WireGuard / multi-NIC setups, see [CONNECTIVITY.md](docs/CONNECTIVITY.md).
3. **Pair** by tapping **Pair QR** in the bottom pill bar to scan the desktop QR code — or tap the device directly when it appears on the **Sync Beam** radar.
4. **Built-in Readiness Checks:**
   - **Windows:** If Firewall rules (`TCP/UDP 1714-1764`) are missing, a **`Fix Windows Access (Firewall + Bluetooth Power)`** button appears below the QR code (and hides itself once configured). The installer also applies these rules automatically.
   - **Android:** The bottom pill flags **`Fix Battery`** (tap to whitelist from Doze) or **`BT Off`** when needed. On **Realme / Oppo / Xiaomi** phones, also enable **Battery usage → Allow background activity** so vendor freezers don't pause background sync.

---

## How It Works

Sync is built on [KDE Connect](https://kdeconnect.kde.org/) using **Protocol v8**:

- **Discovery & transport:** Devices discover each other over compact UDP packets on port `1716` (or mDNS / manual IP / Bluetooth RFCOMM), then connect over TCP `1716-1764` and upgrade to TLS with pinned self-signed certificates.
- **Desktop architecture:** A shared core library and background daemon (`syncd`) communicate over session D-Bus with `sync-app` (QML UI), `sync-indicator` (system tray flyout), `sync-cli`, `sync-sms`, and `sync-handler`.
- **Android architecture:** `BackgroundService` hosts the link providers and 25 plugins; the UI combines Jetpack Compose (`PairingScreen` Sync Beam radar, `SyncDrawerContent`, `PluginsScreen`) with existing XML Fragments.
- **Plugins:** Features communicate via JSON `NetworkPacket` messages and optional binary payloads, matched dynamically after pairing.

See the full breakdown and diagram in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Repository Structure

```text
Sync/
├── android/                  # Android app (Kotlin/Java, Jetpack Compose + ViewBinding, Gradle)
├── desktop/                  # Windows & Linux desktop app, daemon, tray, CLI, SMS & plugins (Qt 6 / KF 6 / C++20)
├── docs/                     # ARCHITECTURE.md, CONNECTIVITY.md, icon.png & GitHub Pages site
├── scripts/                  # Release helper (push-release.ps1)
├── .github/workflows/        # Automated CI builds & releases (build.yml)
├── dist/                     # Local build/staging output
├── CHANGELOG.md              # Release history (v1.0.0 - v1.0.15)
└── LICENSE                   # GNU GPL license
```

---

## Building & Releasing

- **Android (debug APK):**
  ```bash
  cd android && ./gradlew assembleDebug
  ```
- **Desktop (Linux, Qt 6.9+ & KF 6.3+):**
  ```bash
  cmake -B build -S desktop -G Ninja -DBUILD_TESTING=ON -DWITH_PULSEAUDIO=OFF
  cmake --build build --parallel
  dbus-run-session -- env QT_QPA_PLATFORM=offscreen ctest --test-dir build --output-on-failure
  ```
- **Desktop (Windows):** Built with KDE Craft (`windows-cl-msvc2022-x86_64`) and packaged with NSIS via [build.yml](.github/workflows/build.yml) and `desktop/scripts/sync-installer.nsi`.
- **Cutting a release:** Run [scripts/push-release.ps1](scripts/push-release.ps1) to push `main` and a `v*` tag; GitHub Actions builds all three platforms and publishes the release.

---

## Documentation

| Document | Contents |
| :--- | :--- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | System diagram, binaries, D-Bus IPC, Android/Desktop layers, plugins, screen mirroring, CI/release pipeline |
| [docs/CONNECTIVITY.md](docs/CONNECTIVITY.md) | Protocol v8 handshake, firewall/Portmaster, WireGuard MTU fixes, Bluetooth notes, D-Bus recovery & verification commands |
| [android/README.md](android/README.md) | Android module overview, package IDs, SDK targets & build notes |
| [desktop/README.md](desktop/README.md) | Desktop binaries, Windows installer integration, Linux build & tests |
| [CHANGELOG.md](CHANGELOG.md) | Release notes from `v1.0.0` to `v1.0.15` |

---

## License

- Licensed under the **GNU General Public License** (`GPL-2.0-or-later` / `GPL-3.0-or-later`). See [LICENSE](LICENSE).
- Built on [KDE Connect](https://kdeconnect.kde.org/).
- App icon based on Sync icon by [Icons8](https://icons8.com).
