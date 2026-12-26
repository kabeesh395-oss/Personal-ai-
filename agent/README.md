# Kabeesh Personal Intelligence

A Paperclip agent kit for mobile-first operation, built around the existing Personal AI Workspace rather than replacing its Android app.

## What it is

- Paperclip is the self-hosted agent control plane: tasks, schedules, run history, approvals, and skills.
- Ollama + OpenCode can provide local inference without token charges when the model is downloaded and run locally.
- Paperclip's web UI can be opened on a phone. Keep it behind a private network such as Tailscale; do not expose its port publicly.
- `SKILL.md` defines the agent's mission, routing, and approval boundaries.
- `skills-catalog.json` sorts every link from the request into skills, apps, frameworks, or unresolved sources.

## Cost and uptime

The Paperclip software and local model inference can cost $0. Power and internet still cost money. A computer must stay on and online for continuous availability.

The Instabox VM described for this project is capped at 2 hours per run (up to 8 hours with use), so it cannot guarantee 24/7 availability. Android WorkManager is suitable for periodic jobs, not an always-running server. This kit does not pretend either is 24/7.

## Bring-up

Requires Node.js 24.11+, Ollama, and Tailscale on the host.

On Windows, run:

```powershell
.\agent\Setup-Agent.ps1
```

On a Linux cloud VM such as Instabox, run:

```bash
chmod +x agent/setup-agent.sh
./agent/setup-agent.sh
```

The Linux script checks Node and Tailscale, then starts Paperclip in authenticated tailnet mode. First connect Tailscale on the VM and phone. Claim the board in the browser if Paperclip asks. Keep the shell session open; this VM's runtime limit still applies.

On a second shell, configure a local OpenCode model through Ollama:

```bash
ollama launch opencode
```

In Paperclip, create one agent named **Kabeesh Personal Intelligence**, select the OpenCode local adapter, and paste the instructions from `SKILL.md`. Use a local model that fits the host memory. Paperclip must be able to access the same local OpenCode installation.

Later, restart Paperclip with `agent/Start-Agent.ps1` on Windows or `npx paperclipai run` on Linux.

Open the private tailnet URL from your phone and add it to the home screen. For recurring tasks, use Paperclip routines/heartbeats with a low frequency. Do not use an idle keepalive to evade the VM runtime cap.

## Importing skills

Run `agent/Import-Reviewed-Skills.ps1` after Paperclip is set up. It asks for a company ID and a skill selection, imports only into the company library, and does not attach a skill to an agent or execute repository scripts. Inspect imported skill files in Paperclip before enabling them.

- Design: Taste Skill, Impeccable, UI UX Pro Max
- Architecture: Archify
- Writing: Humanizer
- Recent research: Last 30 Days
- Agent efficiency: Ponytail (review repository contents first)
- Reverse engineering: Reverse API Engineer (only for systems you own or may test)

No private keys or account tokens belong in this folder. Some skills have optional external data or API dependencies; importing the skill does not provide those services.
