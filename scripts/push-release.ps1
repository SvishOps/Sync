param(
    [string]$Tag,
    [string]$Message
)

$ErrorActionPreference = 'Stop'

# Ensure we are in repo root
$repoRoot = git rev-parse --show-toplevel
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Set-Location $repoRoot

# Commit any pending changes if -Message is provided or prompt
$dirty = git status --porcelain
if ($dirty) {
    if (-not $Message) {
        $Message = Read-Host "Uncommitted changes detected. Enter commit message (leave empty to abort)"
        if (-not $Message) { exit 1 }
    }
    git add -A
    git commit -m $Message
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

Write-Host "Pushing main..."
git push origin main
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if (-not $Tag) {
    $latestTag = git describe --tags --abbrev=0 --match "v*" 2>$null
    if ($latestTag -match '^v(\d+)\.(\d+)\.(\d+)$') {
        $nextPatch = [int]$Matches[3] + 1
        $Tag = "v$($Matches[1]).$($Matches[2]).$nextPatch"
    } else {
        $Tag = "v1.0.6"
    }
    Write-Host "Next tag: $Tag"
}

git tag $Tag
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

git push origin $Tag
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Release $Tag pushed! GitHub Actions will build and publish to Releases."
