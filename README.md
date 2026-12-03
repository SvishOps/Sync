<p align="center">
  <img src="desktop/icons/windows/256-apps-kdeconnect.png" width="110" alt="Sync Icon" />
</p>

<h1 align="center">Sync</h1>

<p align="center">
  Seamless wireless sync between your Android phone and Windows / Linux PC.<br/>
  Built on KDE Connect with a clean, modern interface and native screen mirroring.
</p>

<p align="center">
  <a href="https://svishops.github.io/Sync/">Website</a> •
  <a href="https://github.com/SvishOps/Sync/releases/latest">Download</a> •
  <a href="https://github.com/SvishOps/Sync/actions">Builds</a>
</p>

---

### Features

- **Unified Design:** Matching mint-teal & cream Sync icon and modern translucent UI across Android and Desktop.
- **Native Screen Mirroring:** Mirror your Android screen straight to your PC with zero Developer Options or USB debugging required (plus optional `scrcpy` Pro Control when available).
- **Instant Clipboard & File Sharing:** Copy on one device, paste on the other, and share files over local Wi-Fi.
- **Notifications & Media Control:** Read/reply to notifications, check battery status, and control PC media playback from your phone.

### Downloads

Grab the latest installers from the [Releases page](https://github.com/SvishOps/Sync/releases/latest) or visit [svishops.github.io/Sync](https://svishops.github.io/Sync/):

| Platform | Package |
| :--- | :--- |
| **Android** | `sync-android.apk` (`com.svishops.sync`) |
| **Windows (x64)** | `sync-windows-setup.exe` |
| **Linux (x64)** | `sync-linux-x86_64.tar.gz` |
| **Checksums** | `SHA256SUMS.txt` |

#### Verify Downloads
```bash
# Linux / macOS
sha256sum -c SHA256SUMS.txt

# Windows (PowerShell)
Get-FileHash sync-windows-setup.exe -Algorithm SHA256
```

### Project Structure

- `android/` — Android app (`com.svishops.sync`)
- `desktop/` — Windows & Linux desktop app, tray indicator, and plugins
- `.github/workflows/build.yml` — Automated CI builds and `SHA256SUMS.txt` release verification

---

### License & Credits

- Licensed under the **GNU General Public License v2.0 or later** (GPL-2.0-or-later / GPL-3.0-or-later). See [LICENSE](LICENSE).
- Built on [KDE Connect](https://kdeconnect.kde.org/)
- App icon based on Sync icon by [Icons8](https://icons8.com)
