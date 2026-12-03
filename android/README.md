# Sync — Android App (`com.svishops.sync`)

Sync is a wireless companion app for Android, Windows, and Linux, built on KDE Connect with TLS-pinned QR pairing (Wi-Fi + Bluetooth fallback) and native MediaProjection screen mirroring.

## Features
- **Scan QR to Pair**: Instant direct Wi-Fi TCP pairing with automatic Bluetooth RFCOMM fallback and TLS SHA-256 certificate verification.
- **Native Screen Mirroring**: Share your Android screen to Sync Desktop with zero USB debugging required.
- **Shared Clipboard & File Sharing**: Copy/paste and transfer files wirelessly over local Wi-Fi.
- **Notification Sync & Media Control**: Read/reply to notifications and control desktop playback.

## Downloads & Companion App
- **Website:** [svishops.github.io/Sync](https://svishops.github.io/Sync/)
- **Releases (`sync-android.apk`):** [github.com/SvishOps/Sync/releases](https://github.com/SvishOps/Sync/releases/latest)
- **Desktop Companion:** [desktop/README.md](../desktop/README.md)

## Building from Source
```bash
./gradlew assembleDebug
```

## Issues & Contributing
Report bugs or open pull requests on [GitHub Issues](https://github.com/SvishOps/Sync/issues).

## License
Licensed under [GNU GPL v2.0 or later](../LICENSE) (built on [KDE Connect](https://kdeconnect.kde.org/)).
