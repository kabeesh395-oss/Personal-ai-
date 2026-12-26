$ErrorActionPreference = 'Stop'

$nodeCommand = Get-Command node -ErrorAction SilentlyContinue
if (-not $nodeCommand) {
    throw 'Node.js is missing. Install Node.js 24.11 or newer, reopen PowerShell, and run this again.'
}
$nodeVersion = (& node --version).Trim().TrimStart('v')
$parts = $nodeVersion.Split('.')
$nodeMajor = [int]$parts[0]
$nodeMinor = [int]$parts[1]
if ($nodeMajor -lt 24 -or ($nodeMajor -eq 24 -and $nodeMinor -lt 11)) {
    throw "Paperclip needs Node.js 24.11 or newer. Found $nodeVersion."
}

Write-Host 'Starting Paperclip in authenticated tailnet mode.' -ForegroundColor Cyan
Write-Host 'Claim the board in the browser if Paperclip asks.'
Write-Host 'Keep this PowerShell window open while it runs.'
npx paperclipai@latest onboard --yes --bind tailnet
