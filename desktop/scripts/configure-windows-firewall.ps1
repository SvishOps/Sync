# Configure Windows Defender Firewall for Sync (KDE Connect protocol ports 1714-1764)
# Run as Administrator if not elevated.

$ErrorActionPreference = 'Continue'

netsh advfirewall firewall delete rule name="Sync (TCP 1714-1764)" 2>&1 | Out-Null
netsh advfirewall firewall delete rule name="Sync (UDP 1714-1764)" 2>&1 | Out-Null

netsh advfirewall firewall add rule name="Sync (TCP 1714-1764)" dir=in action=allow protocol=TCP localport=1714-1764 profile=private,domain enable=yes
if ($LASTEXITCODE -ne 0) {
    Write-Error "Failed to add TCP firewall rule (exit code $LASTEXITCODE). Run as Administrator."
    exit $LASTEXITCODE
}

netsh advfirewall firewall add rule name="Sync (UDP 1714-1764)" dir=in action=allow protocol=UDP localport=1714-1764 profile=private,domain enable=yes
if ($LASTEXITCODE -ne 0) {
    Write-Error "Failed to add UDP firewall rule (exit code $LASTEXITCODE). Run as Administrator."
    exit $LASTEXITCODE
}

Write-Host "Windows Firewall rules added for Sync (TCP/UDP 1714-1764 on Private/Domain profiles)."
