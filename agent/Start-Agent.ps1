$ErrorActionPreference = 'Stop'
if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    throw 'Node.js 24.11 or newer is required.'
}
Write-Host 'Starting the existing Paperclip instance. Leave this window open.' -ForegroundColor Cyan
npx paperclipai run
