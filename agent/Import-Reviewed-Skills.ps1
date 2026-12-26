$ErrorActionPreference = 'Stop'

$companyId = Read-Host 'Enter the Paperclip company ID'
if ([string]::IsNullOrWhiteSpace($companyId)) { throw 'A Paperclip company ID is required.' }

# User asked for one agent with all supplied capabilities. Paperclip finds every SKILL.md
# in these repositories and imports it into the company library; it does not run source scripts.
$skillSources = @(
    @{ Name = 'Ponytail'; Repo = 'https://github.com/DietrichGebert/ponytail' },
    @{ Name = 'Taste Skill'; Repo = 'https://github.com/Leonxlnx/taste-skill' },
    @{ Name = 'Impeccable'; Repo = 'https://github.com/pbakaus/impeccable' },
    @{ Name = 'Archify'; Repo = 'https://github.com/tt-a1i/archify' },
    @{ Name = 'HyperFrames'; Repo = 'https://github.com/heygen-com/hyperframes' },
    @{ Name = 'Open Design'; Repo = 'https://github.com/nexu-io/open-design' },
    @{ Name = 'Career Ops'; Repo = 'https://github.com/career-ops-hq/career-ops' },
    @{ Name = 'Humanizer'; Repo = 'https://github.com/blader/humanizer' },
    @{ Name = 'Last 30 Days'; Repo = 'https://github.com/mvanhorn/last30days-skill' },
    @{ Name = 'UI UX Pro Max'; Repo = 'https://github.com/nextlevelbuilder/ui-ux-pro-max-skill' },
    @{ Name = 'REA'; Repo = 'https://github.com/morluto/rea' },
    @{ Name = 'Reverse API Engineer'; Repo = 'https://github.com/kalil0321/reverse-api-engineer' }
)

Write-Host 'Importing all skill-containing repos into the Paperclip company library.' -ForegroundColor Cyan
Write-Host 'This does not run external scripts, install app dependencies, or attach skills to an agent.'
foreach ($source in $skillSources) {
    Write-Host "Importing $($source.Name)..."
    & npx paperclipai@latest skills import $source.Repo --company-id $companyId
    if ($LASTEXITCODE -ne 0) {
        throw "Import failed for $($source.Name). Fix that source and rerun; no external setup script was executed."
    }
}

Write-Host ''
Write-Host 'Next, in Paperclip, open Kabeesh Personal Intelligence > Skills and enable all imported skills for this one agent.' -ForegroundColor Green
Write-Host 'Paperclip loads task-relevant skills as needed. Do not create a second agent for these capabilities.'
Write-Host 'Also review each skill audit and install tool dependencies only when a matching task needs them.'
