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
    <a href="https://github.com/SvishOps/Sync/actions/workflows/build.yml">CI Builds</a>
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
| **Optional Cloud Relay** | *(Removed from UI in `v1.0.7+` — focused on private LAN & Bluetooth.)* |

---

## Downloads

Installers and packages are published on the [Releases page](https://github.com/SvishOps/Sync/releases/latest) and [svishops.github.io/Sync](https://svishops.github.io/Sync/):

| Platform | Artifact | Notes |
| :--- | :--- | :--- |
| **Windows (x64)** | `sync-windows-setup.exe` | NSIS installer (`sync-app`, `sync-indicator`, `sync-cli`, `syncd`, `sync-sms`) |
| **Android** | `sync-android.apk` | Package ID: `com.svishops.sync.debug` (debug-signed CI build) |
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
2. **Connect** both devices to the same Wi-Fi network (or enable **Bluetooth** on both).
3. **Pair** by tapping **Pair QR** in the bottom pill bar to scan the desktop QR code — or tap the device directly when it pops up on the **Sync Beam** radar.
4. **Built-in Readiness Checks (v1.0.10+):**
   - **Windows:** If Firewall rules (`TCP/UDP 1714–1764`) are missing, a **`Fix Windows Access (Firewall + Bluetooth Power)`** button appears below the QR (and hides itself once configured). It enables both Firewall rules and disables Bluetooth adapter power-saving in one UAC prompt.
   - **Android:** The bottom pill automatically flags **`Fix Battery`** (tap to whitelist from Doze) or **`BT Off`** when needed. On **Realme / Oppo / Xiaomi** phones, also enable **Battery usage → Allow background activity** so vendor freezers don't pause background sync.

---

## Repository Structure

```text
Sync/
├── android/                  # Android app (Kotlin / Java, Gradle)
├── desktop/                  # Windows & Linux desktop app, daemon, tray, and plugins (Qt6 / KF6 / C++)
├── docs/                     # GitHub Pages site & CONNECTIVITY.md troubleshooting guide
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
