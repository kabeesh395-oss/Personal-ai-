# Kabeesh Personal Intelligence

One Paperclip agent with all the requested skills and tool references attached. The existing Android Personal AI app stays separate and is not replaced.

## One agent, many capabilities

Paperclip is the control plane. The agent's `SKILL.md` routes requests to design, architecture, coding, career, research, writing, video, mobile development, and authorized reverse-engineering capabilities. Run `Import-Reviewed-Skills.ps1` to import the agent's core instructions plus every requested repository that publishes `SKILL.md` files. Then open **Kabeesh Personal Intelligence → Skills** and enable all imported skills on this one agent. Paperclip reads skill descriptions and loads task-relevant skill content as needed.

The repos provide different kinds of capability:

- **REA** is the official reverse-engineering MCP/CLI repository. The `rea.tools` link maps to `morluto/rea`.
- **HyperFrames**, **Open Design**, and **Career Ops** publish skills and also have tool/app runtimes. Import makes their instructions available; it does not install their full CLIs, MCP servers, or application dependencies.
- **React Native** is a framework and documentation source, not an installable agent skill. The agent uses the official repo/docs when a React Native task comes in.
- **Addy Osmani** is a GitHub profile; use a specific public repository as a reference when relevant.
- Paperclip imports skill instructions and support files. It does not run the repositories' setup scripts.

## Runtime integrations

The agent checks for these before claiming a capability is ready:

- **REA:** official setup `npx rea-agents setup`; requires a compatible local agent/MCP runtime and may need platform-specific analysis tools.
- **Open Design:** `od mcp install opencode` for a local OpenCode adapter; requires the Open Design runtime.
- **HyperFrames:** use its CLI skills for local video work; render needs Node 22.19+ and FFmpeg. Hosted provider features may use credits.
- **Career Ops:** `npx @santifer/career-ops init` creates a job-search workspace; keep CV/profile data private and stop before submission.
- **Last 30 Days:** some data sources need optional API keys or have quotas.
- **React Native:** use official docs and project-local dependencies only for React Native tasks.

Paid providers, hosted credits, CV transmission, and account connections are not silently enabled. The agent asks before paid or consequential actions.

## Cost and uptime

Paperclip software and local Ollama inference can cost $0. A host still needs power and internet. Local models avoid token billing but use host memory, disk, and compute. Hosted APIs, HeyGen credits, and optional research sources may cost money or have quotas; the agent must ask before using paid credits and never silently switch providers.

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

Then import and attach all skill files:

```powershell
.\agent\Import-Reviewed-Skills.ps1
```

The script imports every supplied repo that contains skills. It does not run external scripts or install full apps. Review Paperclip's audit results, then enable all imported skills on the one agent. Use the agent's private tailnet URL on your phone and add it to the home screen.

No private keys or account tokens belong in this folder.
