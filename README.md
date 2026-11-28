<p align="center">
  <img src="desktop/icons/windows/256-apps-kdeconnect.png" width="110" alt="Sync Icon" />
</p>

<h1 align="center">Sync</h1>

<p align="center">
  Seamless wireless sync between your Android phone and Windows / Linux PC.<br/>
  Built on KDE Connect with a clean, modern interface and native screen mirroring.
</p>

<p align="center">
  <a href="https://svishops.github.io/sync/">Website</a> •
  <a href="https://github.com/SvishOps/sync/releases/latest">Download</a> •
  <a href="https://github.com/SvishOps/sync/actions">Builds</a>
</p>

---

### Features

- **Unified Design:** Matching mint-teal & cream Sync icon and modern translucent UI across Android and Desktop.
- **Native Screen Mirroring:** Mirror your Android screen straight to your PC with zero Developer Options or USB debugging required (plus optional `scrcpy` Pro Control when available).
- **Instant Clipboard & File Sharing:** Copy on one device, paste on the other, and share files over local Wi-Fi.
- **Notifications & Media Control:** Read/reply to notifications, check battery status, and control PC media playback from your phone.

### Downloads

Grab the latest installers from the [Releases page](https://github.com/SvishOps/sync/releases/latest) or visit [svishops.github.io/sync](https://svishops.github.io/sync/):

| Platform | Package |
| :--- | :--- |
| **Android** | `sync-android.apk` (`com.svishops.sync`) |
| **Windows (x64)** | `sync-windows-setup.exe` |
| **Linux** | Build from `desktop/` with CMake & KF6 |

### Project Structure

- `android/` — Android app (`com.svishops.sync`)
- `desktop/` — Windows & Linux desktop app, tray indicator, and plugins
- `.github/workflows/build.yml` — Automated CI builds for Android, Linux, and Windows

---

### Credits

- Built on [KDE Connect](https://kdeconnect.kde.org/)
- App icon based on Sync icon by [Icons8](https://icons8.com)
