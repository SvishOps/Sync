# Configure Windows Defender Firewall for Sync (KDE Connect protocol ports 1714-1764)
# Run as Administrator if not elevated.

$ErrorActionPreference = 'Stop'

netsh advfirewall firewall delete rule name="Sync (TCP 1714-1764)" 2>$null | Out-Null
netsh advfirewall firewall delete rule name="Sync (UDP 1714-1764)" 2>$null | Out-Null

netsh advfirewall firewall add rule name="Sync (TCP 1714-1764)" dir=in action=allow protocol=TCP localport=1714-1764 profile=private enable=yes
netsh advfirewall firewall add rule name="Sync (UDP 1714-1764)" dir=in action=allow protocol=UDP localport=1714-1764 profile=private enable=yes

Write-Host "Windows Firewall rules added for Sync (TCP/UDP 1714-1764 on Private profile)."
