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
    <a href="https://github.com/SvishOps/Sync/actions/workflows/build.yml">CI Builds</a> &middot;
    <a href="cloud-server/README.md">Self-Hosted Relay</a>
  </p>
</div>

---

## Overview

Sync connects your Android phone with Windows and Linux over **TLS-encrypted local Wi-Fi**—no cloud accounts, no file-size limits, and no USB cables.

| Capability | What it does |
| :--- | :--- |
| **Zero-Setup Screen Mirroring** | Cast your phone screen to your desktop over Wi-Fi via Android `MediaProjection`—no Developer Options or USB debugging required (plus optional `scrcpy` Pro Control). |
| **Universal Clipboard** | Copy text, links, or 2FA codes on one device and paste immediately on the other. |
| **LAN-Speed File Drop** | Right-click any file in Windows Explorer (**Send via Sync**), drag and drop onto the Sync window, or tap your desktop in Android's Share Sheet. |
| **Actionable Notifications** | Read phone notifications on your PC and reply or dismiss them without picking up your phone. |
| **Remote Input & Media** | Use your phone as a wireless touchpad/keyboard and control desktop media playback. |
| **Optional Cloud Relay** | Bridge devices across separate networks using the included Docker `cloud-server`. |

---

## Downloads

Installers and packages are published on the [Releases page](https://github.com/SvishOps/Sync/releases/latest) and [svishops.github.io/Sync](https://svishops.github.io/Sync/):

| Platform | Artifact | Notes |
| :--- | :--- | :--- |
| **Windows (x64)** | `sync-windows-setup.exe` | NSIS installer (`sync-app`, `sync-indicator`, `sync-cli`, `syncd`, `sync-sms`) |
| **Android** | `sync-android.apk` | Package ID: `com.svishops.sync` |
| **Linux (x64)** | `sync-linux-x86_64.tar.gz` | Prebuilt binaries and desktop integration |
| **Checksums** | `SHA256SUMS.txt` | SHA-256 verification manifest |

### Verify Checksums

```bash
# Linux / macOS
sha256sum -c SHA256SUMS.txt
```

```powershell
# Windows (PowerShell)
Get-FileHash sync-windows-setup.exe -Algorithm SHA256
```

---

## Quick Start

1. **Install** `sync-windows-setup.exe` (Windows) or extract `sync-linux-x86_64.tar.gz` (Linux) on your PC, and install `sync-android.apk` on your Android phone.
2. **Connect** both devices to the same Wi-Fi network.
3. **Pair** with one tap—your PC appears automatically in the Android app.

For cross-network sync outside your LAN, see [cloud-server/README.md](cloud-server/README.md).

---

## Repository Structure

```text
Sync/
├── android/                  # Android app (Kotlin / Java, Gradle)
├── desktop/                  # Windows & Linux desktop app, daemon, tray, and plugins (Qt6 / KF6 / C++)
├── cloud-server/             # Optional Docker relay server for cross-network sync
├── docs/                     # GitHub Pages product site (https://svishops.github.io/Sync/)
└── .github/workflows/        # Automated CI builds for Android, Linux, and Windows
```

## Building from Source

- **Android:**
  ```bash
  cd android && ./gradlew assembleDebug
  ```
- **Desktop (Linux with Qt6 & KF6 installed):**
  ```bash
  cmake -B build -S desktop -G Ninja -DBUILD_TESTING=ON -DWITH_PULSEAUDIO=OFF
  cmake --build build --parallel
  dbus-run-session -- env QT_QPA_PLATFORM=offscreen ctest --test-dir build --output-on-failure
  ```

---

## License

- Licensed under the **GNU General Public License** (`GPL-2.0-or-later` / `GPL-3.0-or-later`). See [LICENSE](LICENSE).
- Built on [KDE Connect](https://kdeconnect.kde.org/).
- App icon based on Sync icon by [Icons8](https://icons8.com).
