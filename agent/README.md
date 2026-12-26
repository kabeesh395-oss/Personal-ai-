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

Requires Node.js 24.11+, Ollama, and Tailscale on the always-on host. On Windows, open PowerShell in the repository and run:

```powershell
.\agent\Setup-Agent.ps1
```

This starts Paperclip in authenticated tailnet mode. Keep the terminal open for the first run. On a second terminal, configure a local OpenCode model through Ollama:

```powershell
ollama launch opencode
```

In Paperclip, create one agent named **Kabeesh Personal Intelligence**, select the OpenCode local adapter, and paste the instructions from `SKILL.md`. Use a local model that fits the host memory. Paperclip must be able to access the same local OpenCode installation.

Run again later with:

```powershell
.\agent\Start-Agent.ps1
```

Open the private tailnet URL from your phone and add it to the home screen. For recurring tasks, use Paperclip's routines/heartbeats with a small frequency and budget. Do not use an idle keepalive to evade the VM's runtime cap.

## Importing skills

Run `Import-Reviewed-Skills.ps1` after Paperclip is set up. It asks for a company ID and a skill selection, imports only into the company library, and does not attach a skill to an agent or execute repository scripts. Inspect imported skill files in Paperclip before enabling them.

- Design: Taste Skill, Impeccable, UI UX Pro Max
- Architecture: Archify
- Writing: Humanizer
- Recent research: Last 30 Days
- Agent efficiency: Ponytail (review repository contents first)
- Reverse engineering: Reverse API Engineer (only for systems you own or may test)

No private keys or account tokens belong in this folder. Some skills have optional external data or API dependencies; the import itself does not provide those services.
