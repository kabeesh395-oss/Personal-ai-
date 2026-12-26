# Kabeesh Personal Intelligence

One Paperclip agent with all the requested skills and tool references attached. The existing Android Personal AI app stays separate and is not replaced.

## One agent, many capabilities

Paperclip is the control plane. The agent's `SKILL.md` routes requests to design, architecture, coding, career, research, writing, video, mobile development, and authorized reverse-engineering capabilities. Import all skill-containing repos with `Import-Reviewed-Skills.ps1`, then open **Kabeesh Personal Intelligence → Skills** and enable every imported skill on this one agent. Paperclip reads skill descriptions and loads task-relevant skills as needed, so the agent does not need to paste every full skill into every prompt.

Some links are full tools/frameworks rather than skills:

- **REA** is the official reverse-engineering MCP/CLI repository. `rea.tools` maps to `morluto/rea`.
- **HyperFrames**, **Open Design**, and **Career Ops** are applications/toolchains that also publish skills. Their skills are imported, but their app or MCP may need separate setup before the agent can use the full runtime.
- **React Native** is a framework and documentation source, not an installable agent skill.
- **Addy Osmani** is a GitHub profile; use a specific public repository as a reference when relevant.
- Paperclip imports instructions/support files. It does not run the repositories' setup scripts or install all app dependencies.

## Cost and uptime

Paperclip software and local Ollama inference can cost $0. A host still needs power and internet. A local model avoids token billing but uses host memory, disk, and compute. Hosted APIs, HeyGen credits, and optional research sources can cost money or have quotas; the agent must ask before using paid credits and never silently switch providers.

The Instabox VM described for this project is capped at 2 hours per run (up to 8 hours with use), so it cannot guarantee 24/7 availability. Android WorkManager can run periodic jobs but is not an always-running server.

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

Connect Tailscale on the host and phone before opening Paperclip. Claim the board in the browser if asked. Keep the shell session open; the VM runtime limit still applies.

On a second shell, configure a local OpenCode model through Ollama:

```bash
ollama launch opencode
```

In Paperclip, create exactly one agent named **Kabeesh Personal Intelligence**, select the OpenCode local adapter, and paste the instructions from `SKILL.md`. Choose a local model that fits the host memory. Paperclip must be able to reach the same local OpenCode installation.

Then import the full skill set:

```powershell
.\agent\Import-Reviewed-Skills.ps1
```

The script imports every supplied repository that contains skills. It does not execute any imported scripts or install full applications. Review Paperclip's audit results, then enable all imported skills on the one agent. Use the agent's private tailnet URL on your phone and add it to the home screen.

Install or configure REA/Open Design MCP, HyperFrames CLI, and Career Ops only when a task needs that capability. For any missing dependency, the agent should say exactly what is unavailable and continue with the supported capabilities.

## Mobile operation

Use Paperclip on the phone to submit tasks, view plans and logs, and approve or reject work. For recurring work, use low-frequency routines/heartbeats. Keep public actions, submissions, messages, purchases, account/security changes, deletions, and public deployments behind explicit approval.

No private keys or account tokens belong in this folder.
