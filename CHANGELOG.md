# Changelog

All notable changes to **Sync** are documented in this file.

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
