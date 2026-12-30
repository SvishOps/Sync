# Sync — Android App

Android companion app for **Sync**, built on KDE Connect with Jetpack Compose UI, TLS-pinned QR pairing (Wi-Fi + Bluetooth fallback), and native `MediaProjection` screen mirroring.

## App Details

| Setting | Value |
| :--- | :--- |
| **Namespace** | `org.kde.kdeconnect_tp` |
| **Application ID** | `com.svishops.sync` (release) / `com.svishops.sync.debug` (debug & CI APK) |
| **SDK Targets** | `minSdk = 23`, `compileSdk = 37`, `targetSdk = 37` |
| **Toolchain** | Kotlin / Java (`JVM 11`), Jetpack Compose + ViewBinding, Gradle |

## Key Features

- **Sync Beam & Pair QR:** Discover nearby desktops on the Sync Beam radar, or tap **Pair QR** to connect directly over Wi-Fi TCP (with Bluetooth RFCOMM fallback) and TLS certificate pinning.
- **Native Screen Mirroring:** Cast your screen to Sync Desktop via Android `MediaProjection` — no USB debugging or Developer Options required.
- **Shared Clipboard, Files & Notifications:** Copy/paste across devices, share files via Android's Share Sheet, and mirror/reply to notifications.
- **Remote Input, Media & SMS:** Touchpad/keyboard, media remote, battery/connectivity status, ping, find my phone, run commands, and SMS/contacts sync.
- **Built-in Readiness Checks:** Bottom pill surfaces **`Fix Battery`** (Doze whitelist) or **`BT Off`** when needed.

## Code Layout

- `src/main/java/org/kde/kdeconnect/` — Core service (`BackgroundService.kt`, `KdeConnect.kt`), `Device.kt`, `DeviceInfo.kt`, `NetworkPacket.kt`, `PairingHandler.kt`.
- `backends/` — `lan/` (primary UDP/TCP+TLS v8), `bluetooth/` (RFCOMM fallback), `cloud/` (legacy, UI removed), `loopback/`.
- `plugins/` — 25 feature plugins including `screenmirror/`, `clipboard/`, `share/`, `notifications/`, `sms/`, `mpris/`, `mousepad/`.
- `ui/` & `ui/compose/` — Compose screens (`PairingScreen.kt`, `SyncDrawerContent.kt`, `PluginsScreen.kt`, etc.) hosted alongside existing XML Fragments.

For the full cross-platform architecture, see [docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md).

## Building from Source

```bash
cd android
./gradlew assembleDebug
```

Debug builds are signed with `android/debug.keystore` and output to `android/build/outputs/apk/debug/` with package ID `com.svishops.sync.debug`.

## Documentation & Links

- **Root README:** [../README.md](../README.md)
- **Architecture:** [../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md)
- **Connectivity & Troubleshooting:** [../docs/CONNECTIVITY.md](../docs/CONNECTIVITY.md)
- **Desktop Companion:** [../desktop/README.md](../desktop/README.md)
- **Releases (`sync-android.apk`):** [github.com/SvishOps/Sync/releases/latest](https://github.com/SvishOps/Sync/releases/latest)
- **Website:** [svishops.github.io/Sync](https://svishops.github.io/Sync/)

## License

Licensed under the GNU General Public License (`GPL-2.0-or-later` / `GPL-3.0-or-later`). See [../LICENSE](../LICENSE). Built on [KDE Connect](https://kdeconnect.kde.org/).
