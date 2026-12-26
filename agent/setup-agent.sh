#!/usr/bin/env bash
set -euo pipefail

if ! command -v node >/dev/null 2>&1; then
  echo "Node.js 24.11+ is required." >&2
  exit 1
fi
node -e 'const [major, minor] = process.versions.node.split(".").map(Number); if (major < 24 || (major === 24 && minor < 11)) { console.error("Paperclip requires Node.js 24.11+."); process.exit(1); }'

if ! command -v tailscale >/dev/null 2>&1; then
  echo "Tailscale must be installed and connected on this host before private phone access." >&2
  exit 1
fi

echo "Starting Paperclip in authenticated tailnet mode."
echo "Claim the board in the browser if Paperclip asks. Keep this session open."
npx paperclipai@latest onboard --yes --bind tailnet
