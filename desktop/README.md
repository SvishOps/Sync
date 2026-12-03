# Sync — Desktop App

Sync is a multi-platform wireless sync app for Windows and Linux, built on KDE Connect with a unified Liquid Glass UI, dual Wi-Fi + Bluetooth QR pairing, and native screen mirroring.

## Features
- **Instant QR Pairing**: Pair your Android phone via Wi-Fi or Bluetooth fallback using the built-in QR code card.
- **Native Screen Mirroring**: Mirror your Android screen straight to your PC with zero USB debugging required.
- **Shared Clipboard**: Copy and paste between your phone and your computer.
- **Notification Sync**: Read and reply to Android notifications from the desktop.
- **Share Files & URLs**: Transfer files and links over local Wi-Fi.
- **Multimedia Remote, Virtual Touchpad & Run Commands**: Control playback, cursor, and shell commands wirelessly over TLS.

## Downloads & Repository
- **Website:** [svishops.github.io/Sync](https://svishops.github.io/Sync/)
- **Source & Releases:** [github.com/SvishOps/Sync](https://github.com/SvishOps/Sync/releases/latest)
- **Android Companion:** `sync-android.apk` (`com.svishops.sync`)

## Building from Source
- **Linux (Qt 6 / KF6):** `cmake -B build -S desktop -G Ninja && cmake --build build --parallel`
- **Windows:** Built with KDE Craft (`windows-cl-msvc2022-x86_64`) via [.github/workflows/build.yml](../.github/workflows/build.yml).

## Issues & Contributing
Report bugs or open pull requests on [GitHub Issues](https://github.com/SvishOps/Sync/issues).

## License
Licensed under [GNU GPL v2.0 or later](../LICENSE) (built on [KDE Connect](https://kdeconnect.kde.org/)).
