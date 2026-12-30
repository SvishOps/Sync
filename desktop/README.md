# Sync — Desktop Suite (Windows & Linux)

Windows and Linux desktop suite for **Sync**, built on KDE Connect (C++20, Qt 6.9+, KDE Frameworks 6.3+) with a custom QML UI, system tray flyout, dual Wi-Fi/Bluetooth QR pairing, and native Android screen mirroring.

## Executables

All desktop executables are renamed to `sync-*` via CMake `OUTPUT_NAME`:

| Binary | CMake Target | Directory | Role |
| :--- | :--- | :--- | :--- |
| `sync-app` | `kdeconnect-app` | `app/` | Main Qt Quick/QML desktop window (`WelcomePage`, `DevicePage`, `Settings`, remote tools) |
| `sync-indicator` | `kdeconnect-indicator` | `indicator/` | System tray icon & `TrayFlyout` popup with 1-tap Wi-Fi/LAN and Bluetooth toggles |
| `syncd` | `kdeconnectd` | `daemon/` | Background daemon exposing devices & plugins over session D-Bus |
| `sync-cli` | `kdeconnect-cli` | `cli/` | Command-line interface (`--list-backends`, `--list-devices`, `--refresh`, sharing) |
| `sync-sms` | `kdeconnect-sms` | `smsapp/` | Desktop SMS viewer and sender |
| `sync-handler` | `kdeconnect-handler` | `urlhandler/` | Handles `tel:`/`sms:` URLs and Windows Explorer **Send via Sync** |

## Windows Integration

Packaged by `scripts/sync-installer.nsi` into `sync-windows-setup.exe` (`C:\Program Files\Sync`):
- Stops running `sync-*` / `kdeconnect-*` / `dbus-daemon.exe` processes before upgrading.
- Adds inbound Windows Firewall rules for **TCP/UDP `1714-1764`** across all profiles (also available standalone in `scripts/configure-windows-firewall.ps1`).
- Registers **Send via Sync** in Windows Explorer, `Sync` notification identity in Action Center, and `SyncIndicator` autostart at sign-in.
- Disables Bluetooth adapter power saving via WMI so Windows doesn't drop Bluetooth links.

## Building & Testing

- **Linux (Qt 6.9+ & KF 6.3+):**
  ```bash
  cmake -B build -S desktop -G Ninja -DBUILD_TESTING=ON -DWITH_PULSEAUDIO=OFF
  cmake --build build --parallel
  dbus-run-session -- env QT_QPA_PLATFORM=offscreen ctest --test-dir build --output-on-failure
  ```
- **Windows (MSVC 2022 + KDE Craft + NSIS):**
  Built automatically in CI via [.github/workflows/build.yml](../.github/workflows/build.yml) using `windows-cl-msvc2022-x86_64`, PE-import DLL pruning, generated `bin\qt.conf`, and `scripts/sync-installer.nsi`.

## Documentation & Links

- **Root README:** [../README.md](../README.md)
- **Architecture:** [../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md)
- **Connectivity & Troubleshooting:** [../docs/CONNECTIVITY.md](../docs/CONNECTIVITY.md)
- **Android Companion:** [../android/README.md](../android/README.md)
- **Releases:** [github.com/SvishOps/Sync/releases/latest](https://github.com/SvishOps/Sync/releases/latest)
- **Website:** [svishops.github.io/Sync](https://svishops.github.io/Sync/)

> **Note:** [AGENTS.md](AGENTS.md) and [CONTRIBUTING.md](CONTRIBUTING.md) in this directory are retained from upstream KDE Connect.

## License

Licensed under the GNU General Public License (`GPL-2.0-or-later` / `GPL-3.0-or-later`). See [../LICENSE](../LICENSE). Built on [KDE Connect](https://kdeconnect.kde.org/).
