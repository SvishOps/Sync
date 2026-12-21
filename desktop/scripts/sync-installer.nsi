!include "MUI2.nsh"

!ifndef ARCHIVE_DIR
  !error "ARCHIVE_DIR must be defined"
!endif
!ifndef OUT_FILE
  !define OUT_FILE "sync-windows-setup.exe"
!endif

Name "Sync"
OutFile "${OUT_FILE}"
InstallDir "$PROGRAMFILES64\Sync"
InstallDirRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "InstallLocation"
RequestExecutionLevel admin
SetCompressor lzma

!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\bin\sync-app.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Launch Sync"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "English"

Section "Sync" SecMain
  nsExec::ExecToLog 'taskkill /F /IM sync-app.exe'
  nsExec::ExecToLog 'taskkill /F /IM sync-indicator.exe'
  nsExec::ExecToLog 'taskkill /F /IM sync-sms.exe'
  nsExec::ExecToLog 'taskkill /F /IM sync-handler.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-app.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-indicator.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-sms.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-handler.exe'
  nsExec::ExecToLog 'taskkill /F /IM dbus-daemon.exe'

  SetOutPath "$INSTDIR"
  File /r "${ARCHIVE_DIR}\*.*"

  ; Start Menu & Desktop Shortcuts
  CreateDirectory "$SMPROGRAMS\Sync"
  CreateShortcut "$SMPROGRAMS\Sync\Sync.lnk" "$INSTDIR\bin\sync-app.exe" "" "$INSTDIR\bin\sync-app.exe" 0
  CreateShortcut "$SMPROGRAMS\Sync\Sync (System Tray).lnk" "$INSTDIR\bin\sync-indicator.exe" "" "$INSTDIR\bin\sync-indicator.exe" 0
  CreateShortcut "$SMPROGRAMS\Sync\Uninstall Sync.lnk" "$INSTDIR\Uninstall.exe"
  CreateShortcut "$DESKTOP\Sync.lnk" "$INSTDIR\bin\sync-app.exe" "" "$INSTDIR\bin\sync-app.exe" 0

  ; Windows Firewall allow rules for Sync (TCP/UDP 1714-1764)
  nsExec::ExecToLog 'netsh advfirewall firewall delete rule name="Sync (TCP 1714-1764)"'
  nsExec::ExecToLog 'netsh advfirewall firewall delete rule name="Sync (UDP 1714-1764)"'
  nsExec::ExecToLog 'netsh advfirewall firewall add rule name="Sync (TCP 1714-1764)" dir=in action=allow protocol=TCP localport=1714-1764 profile=any enable=yes'
  nsExec::ExecToLog 'netsh advfirewall firewall add rule name="Sync (UDP 1714-1764)" dir=in action=allow protocol=UDP localport=1714-1764 profile=any enable=yes'

  ; Windows Explorer "Send via Sync" right-click context menu
  WriteRegStr HKLM "Software\Classes\*\shell\SendViaSync" "" "Send via Sync"
  WriteRegStr HKLM "Software\Classes\*\shell\SendViaSync" "Icon" "$INSTDIR\bin\sync-app.exe"
  WriteRegStr HKLM "Software\Classes\*\shell\SendViaSync\command" "" "$\"$INSTDIR\bin\sync-handler.exe$\" $\"%1$\""

  ; Auto-start Sync Indicator at Windows sign-in so taskbar flyout & sharing are always ready
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Run" "SyncIndicator" "$\"$INSTDIR\bin\sync-indicator.exe$\""

  ; Uninstaller & Add/Remove Programs registration
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "DisplayName" "Sync"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "UninstallString" "$\"$INSTDIR\Uninstall.exe$\""
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "InstallLocation" "$INSTDIR"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "Publisher" "SvishOps"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "DisplayIcon" "$INSTDIR\bin\sync-app.exe"
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "NoModify" 1
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync" "NoRepair" 1
SectionEnd

Section "Uninstall"
  nsExec::ExecToLog 'taskkill /F /IM sync-app.exe'
  nsExec::ExecToLog 'taskkill /F /IM sync-indicator.exe'
  nsExec::ExecToLog 'taskkill /F /IM sync-sms.exe'
  nsExec::ExecToLog 'taskkill /F /IM sync-handler.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-app.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-indicator.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-sms.exe'
  nsExec::ExecToLog 'taskkill /F /IM kdeconnect-handler.exe'
  nsExec::ExecToLog 'taskkill /F /IM dbus-daemon.exe'
  nsExec::ExecToLog 'netsh advfirewall firewall delete rule name="Sync (TCP 1714-1764)"'
  nsExec::ExecToLog 'netsh advfirewall firewall delete rule name="Sync (UDP 1714-1764)"'

  Delete "$DESKTOP\Sync.lnk"
  RMDir /r "$SMPROGRAMS\Sync"
  RMDir /r "$INSTDIR"
  DeleteRegKey HKLM "Software\Classes\*\shell\SendViaSync"
  DeleteRegValue HKLM "Software\Microsoft\Windows\CurrentVersion\Run" "SyncIndicator"
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\Sync"
SectionEnd
