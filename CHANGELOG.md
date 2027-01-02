# Changelog

All notable changes to **Sync** are documented in this file.

## [1.0.17] - 2027-01-02
### Fixed
- **Desktop Tray Flyout Topbar Positioning (`trayflyout.cpp`):** Ignored stale bottom-taskbar `QSystemTrayIcon::geometry()` rects when the cursor is far away (e.g. clicking a MyDockFinder or Linux top panel), so the flyout reliably drops down from the top bar.
- **Notification Title & Click Actions (`notification.cpp`, `NotificationsPlugin.kt`):** Set mirrored notification titles to the source device name (with app/title/body in the text), added a default click action (`Reply` / first action / `Dismiss`), and passed `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` on Android 14+ so desktop notification clicks execute on mobile.
- **Telephony Reliability (`TelephonyPlugin.kt`, `telephonyplugin.cpp`):** Fixed Android 9+ broadcasts without `EXTRA_INCOMING_NUMBER` being dropped (preserving `lastPhoneNumber` across call states), sent boolean `isCancel`, and recreated desktop call notifications per event so missed calls don't keep stale `Mute Call` actions.

### Changed
- **Desktop Settings & Plugin Settings (`Settings.qml`, `PluginSettings.qml`):** Added Static IP Devices (LAN / WireGuard) management inside Settings, saved device name on `editingFinished`, made Update check non-intrusive on first click, and matched `PluginSettings.qml` to Sync's warm-cream/charcoal + emerald palette.

## [1.0.16] - 2027-01-02
### Fixed
- **Android Auto-Wake on Bluetooth (No Need to Open App):** Registered `BluetoothAdapter.ACTION_STATE_CHANGED` and `BluetoothDevice.ACTION_ACL_CONNECTED` in `AndroidManifest.xml` and `KdeConnectBroadcastReceiver.kt` so turning Bluetooth on or connecting a paired device wakes `BackgroundService` automatically.
- **Keep Sync Alive After Swiping Away:** Overrode `BackgroundService.onTaskRemoved()` to restart the service with a connection refresh instead of staying dead until the app is opened again.
- **Battery Whitelist Permission:** Added `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` to `AndroidManifest.xml` so Android's direct whitelist dialog from **Fix Battery** works properly.

## [1.0.15] - 2027-01-02
### Added
- **Direct TCP Reconnect Fallback (Desktop & Android):** Offline paired devices now also attempt direct TCP connections to remembered `lastIpAddress` / `lastTcpPort` (and Desktop `customDevices`) with a fast `2.5–3s` timeout, so devices reconnect over LAN even when UDP `1716` is dropped or blocked.
- **Desktop `lastTcpPort` Persistence:** Saves the peer's listening `tcpPort` from UDP discovery for direct TCP reconnection.

### Fixed
- **Android Stuck-on-Bluetooth Fix:** `LanLinkProvider`'s reconnect loop now probes LAN whenever a paired device lacks a LAN link (even while connected via Bluetooth), so Sync automatically upgrades back to fast Wi-Fi/LAN.
- **Multi-IP Rate-Limit Lockout Fix:** Cleared the per-`deviceId` rate-limit entry when a TCP connect attempt fails on both Desktop and Android, so a dead/stale interface (e.g. offline WireGuard or VPN IP) no longer blocks a working LAN IP arriving immediately after.
- **Desktop Connect Timeouts & Link-Local Filter:** Added a `3s` TCP connect timeout in `deviceDiscovered()`, bounded `waitForBytesWritten(3000)` in `tcpSocketConnected()`, and skipped link-local (`169.254.x.x`) source addresses during UDP discovery bursts.
- **Android Protocol v8 Field Type:** Sent `targetProtocolVersion` as an integer in `udpPacketReceived()`.

## [1.0.14] - 2026-12-30
### Added
- **Remembered Endpoint Auto-Reconnect (Android & Desktop):** Paired devices now persist their last known LAN IP/port and Bluetooth MAC address and automatically reconnect whenever Wi-Fi/LAN or Bluetooth is turned on on both devices.
- **Backoff Reconnect Loops:** Added lightweight `5s → 15s → 30s → 60s` retry timers on Android and Desktop LAN/Bluetooth that run only while paired devices are offline and reset immediately on network or radio changes.
- **Android Bluetooth State Listeners:** `BackgroundService` now listens for `BluetoothAdapter.ACTION_STATE_CHANGED` and `BluetoothDevice.ACTION_ACL_CONNECTED` to start/stop and reconnect automatically.
- **Desktop Bluetooth Power-State Handling:** `BluetoothLinkProviderImpl` now keeps a persistent `QBluetoothLocalDevice`, listens for `hostModeStateChanged` and `deviceConnected`, avoids listening while powered off, and dials remembered offline trusted devices directly.

### Fixed
- **Compact UDP Discovery on Android (`DeviceInfo.kt`, `LanLinkProvider.kt`):** Sent compact `toUdpDiscoveryPacket()` payloads (~140 B) instead of full identity packets to prevent MTU fragmentation/drops on LAN and WireGuard.
- **Android LAN Stuck-Stopped Fix:** Re-enabling LAN via `handleNetworkChange()` now restarts `LanLinkProvider` instead of returning early when `isStopped`.
- **Android Bluetooth Lifecycle Fix:** Kept the RFCOMM server alive across Wi-Fi/screen changes and properly reset `ClientRunnable`/`ServerRunnable` state so retries don't get blocked.
- **Desktop Bluetooth Stability Fixes (`bluetoothlinkproviderimpl.cpp`):** Fixed a `QBluetoothServiceInfo` heap leak, guarded overlapping SDP discovery, cleared stale `mBluetoothServer` state on stop, guarded null `mSockets.take(peer)`, and reparented `QBluetoothSocket` to `ConnectionMultiplexer` to prevent use-after-free on teardown.

### Docs
- Added `docs/ARCHITECTURE.md` and `docs/CONNECTIVITY.md`, and refreshed `README.md`, `android/README.md`, `desktop/README.md`, and `CHANGELOG.md`.

## [1.0.13] - 2026-12-28
### Fixed
- Fixed a Windows MPRIS deadlock.
- Persisted Windows notifications under the **Sync** app identity in Action Center.
- Automated Bluetooth adapter power-saving setup in the Windows NSIS installer (`desktop/scripts/sync-installer.nsi`).

## [1.0.12] - 2026-12-28
### Fixed
- Added missing `SettingsFragment` import in Android `LanLinkProvider.kt`.

## [1.0.11] - 2026-12-28
### Changed
- Replaced the homepage bottom pill with a protocol switcher popup and direct Plugin Settings access.

## [1.0.10] - 2026-12-28
### Fixed
- Removed the duplicate Pair QR bubble inside the Sync Beam radar.
- Added live readiness detection: **`Fix Windows Access (Firewall + Bluetooth Power)`** on Windows and **`Fix Battery`** / **`BT Off`** flags on Android.
- Made the bottom pill status bar live and updated root README documentation.

## [1.0.9] - 2026-12-27
### Changed
- **Unified Bottom Pill & Pair QR Hub:** Elevated the central **Pair QR** button as a circular hub attached to the bottom pill bar on Android and Desktop.
- **Desktop Tray Flyout & Settings:** Overhauled the tray flyout (removed grainy drop-shadow bitmap, crisp fonts, symmetric 2+3 grid, 1-tap Wi-Fi/LAN & Bluetooth toggles, smart positioning above bottom taskbars / below top docks) and redesigned the Settings dialog with padded warm cards.
- **Android UI Overhaul:** Added floating Material 3 capsule header pill, device shortcut pill (`Files`/`Clipboard`/`Mirror`/`Ping`), balanced plugin grid, back navigation from device page to Sync Beam, and crisp monochrome tray indicator SVGs.
- **Branding & Cloud Removal:** Renamed notification/indicator display names to **Sync**, removed Cloud/OCI UI and unused helper functions from Android settings.

### Fixed
- Fixed `sync-app.exe` launch by using `font.letterSpacing` in `DevicePage.qml`.
- Fixed Compose crash by rendering adaptive launcher mipmap via `Bitmap` in `SyncDrawerContent`.
- Fixed `PingPlugin` UI menu entry `onClick` to pass `requireActivity()`.

## [1.0.8] - 2026-12-26
### Changed
- Replaced the stock Android left drawer with Compose `SyncDrawerContent` and fixed filter/scan pill states.
- Refined the **Sync Beam** radar into a compact top-1/3 layout with dynamic beams and smaller pop-in device bubbles.
- Polished Desktop left/right drawers, emerald section headers, hover/pressed pills, and Settings icon.
- Redesigned the Screen Mirror window UI, titlebar/dock icon, and switched to a high-priority prompt notification.

## [1.0.7] - 2026-12-26
### Changed
- Enlarged the **Sync Beam** radar with 5 concentric beams and 4 pulse waves and raised the dome arc to prevent bubble overlap.
- Overhauled Android & Desktop M3 pill bars, notifications, and tray flyout; shrank the Windows installer package.
- Unwrapped `QDBusPendingReply` in `TrayFlyout` and removed duplicate `Sync` title in the persistent Android notification.
- Updated GitHub Actions workflow steps to latest releases.

## [1.0.6] - 2026-12-26
### Changed
- Expanded GitHub Pages product site (`docs/index.html`) with device topology visual, animated orbital loop, and emerald/aqua water-wave download highlight.
- Renamed desktop binaries to `sync-*` (`sync-app`, `syncd`, `sync-indicator`, `sync-cli`, `sync-sms`, `sync-handler`), added **Send via Sync** Windows Explorer context menu, Windows Firewall rules, Check for Updates, and `scripts/push-release.ps1`.
- Refined Windows Craft CI packaging with KDE GitHub mirrors, PE-import DLL pruning, and `bin/qt.conf` generation.
- Removed `SHA256SUMS.txt` from published GitHub Releases.

## [1.0.5] - 2026-12-08
### Fixed
- Stopped running KDE Connect / Sync processes before overwriting files during Windows installation (`sync-installer.nsi`).

## [1.0.4] - 2026-11-29
### Changed
- **Sandal Squircle Desktop Icon (`sc-apps-kdeconnect.svg`, `desktop/icons/windows/*.png`, `docs/icon.png`):** Replaced the circular halo with a full sandal (`#F9DF9F`) rounded squircle so Windows, Linux, and macOS never wrap the icon in a white square tile.
- **Complete Sync Rebranding (`strings.xml`, `app/main.cpp`, `indicator/main.cpp`):** Replaced all remaining user-visible `"KDE Connect"` strings in Android `strings.xml`, desktop tray tooltips, and About dialogs with `"Sync"`.
- **Android Apple-Style Home & Empty State (`PairingScreen.kt`):** Added a rounded Sync hero status banner, `#F2F2F7`/`#000000` surface backdrop, rounded permission/info cards, and a clean `"No Devices Connected"` empty-state card.

## [1.0.3] - 2026-11-29
### Fixed
- **Android App Name & Adaptive Icon (`src/debug/res/`):** Fixed `src/debug/res/values*/strings.xml` overriding the app name to `"Debug KDE Connect"` and uncommented `<background android:drawable="@drawable/ic_launcher_background"/>` in `src/debug/res/mipmap-anydpi-v26/ic_launcher*.xml` so the cream squircle background renders properly on Android launchers.
- **Android Navigation Drawer Icon (`MainActivity.kt`):** Kept `@mipmap/ic_launcher_round` in the drawer header instead of overwriting it with the legacy grey phone icon.
- **Windows Liquid Glass UI (`WelcomePage.qml`, `Main.qml`):** Added a soft frosted backdrop gradient, elevated glass card styling, Apple-blue pill CTA button, and removed the floating sidebar spacer line above the device footer bar.

## [1.0.2] - 2026-11-28
### Changed
- **Desktop Sidebar & Device Pills (`Main.qml`):** Replaced stock Breeze toolbar/list rows with a translucent Sync header, rounded pill device cards, and green/grey live connection dots.
- **Android Pairing & Control Center UI (`PairingScreen.kt`, `PluginsScreen.kt`, `nav_header.xml`):** Redesigned device discovery cards with circular tinted icon badges + connection status dots, upgraded plugin action tiles to iOS Control Center-style rounded glass cards with circular icon pills, and added the Sync logo to the navigation drawer header.
- **Linux Release Artifact:** Added `cmake --install` + `sync-linux-x86_64.tar.gz` packaging and upload to `build-desktop-linux` in CI.

## [1.0.1] - 2026-11-28
### Fixed
- **Windows Icons & Tray:** Embedded all Sync SVG icons (`kdeconnect.svg`, `kdeconnectindicator.svg`, `kdeconnectindicatordark.svg`) into `custom_icons.qrc` and loaded them directly in `app/main.cpp`, `indicator/main.cpp`, and `indicatorhelper_win.cpp` instead of falling back to Breeze's legacy KDE Connect icon.
- **Windows Launch UI:** Redesigned `WelcomePage.qml` with the Sync icon, translucent Liquid Glass card layout, and Sync branding.
- **Android Material 3 Theme:** Replaced `DynamicColors` in `values/styles.xml` and `values-night/styles.xml` with Sync's `#007AFF` / `#49B694` / `#F2F2F7` / `#000000` palette so all XML Fragments (`MainActivity`, `PairingFragment`, `DeviceFragment`) use the Sync theme.
- **Android Adaptive & Standardized Icons:** Updated `ic_launcher_foreground.xml` (dots inside the `72dp` safe zone), `ic_launcher_monochrome.xml` (standardized circular ring + arrows for Material You / OEM themed icons), and regenerated full-bleed `mipmap-*/ic_launcher.png` assets so OEM launchers don't wrap the icon in a grey squircle.
- **Screen Mirroring Stability:** Registered `MediaProjection.Callback` in `ScreenMirrorService.kt` (required on Android 14+) and added a single-render guard in `screenmirrorplugin.cpp`.

## [1.0.0] - 2026-11-27
### Added
- Initial combined Android (`com.svishops.sync`) and Desktop (Windows/Linux) release.
- Automated GitHub Actions CI for Android `.apk`, Linux CMake/Ninja, and Windows MSVC 2022 + NSIS `.exe` installer.
- Native `MediaProjection` screen mirroring plugin on Android and viewer window (with `scrcpy` Pro Control) on Desktop.
- GitHub Pages landing site (`docs/index.html`) and `README.md`.
