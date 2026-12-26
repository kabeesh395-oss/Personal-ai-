$ErrorActionPreference = 'Stop'

$companyId = Read-Host 'Enter the Paperclip company ID'
if ([string]::IsNullOrWhiteSpace($companyId)) { throw 'A Paperclip company ID is required.' }

# Import the agent's own policy and every requested repo that publishes SKILL.md files.
# Paperclip copies skills and supporting files; it does not execute repo setup scripts.
$sources = @(
    @{ Name = 'Kabeesh Personal Intelligence core'; Source = $PSScriptRoot },
    @{ Name = 'Ponytail'; Source = 'https://github.com/DietrichGebert/ponytail' },
    @{ Name = 'Taste Skill'; Source = 'https://github.com/Leonxlnx/taste-skill' },
    @{ Name = 'Impeccable'; Source = 'https://github.com/pbakaus/impeccable' },
    @{ Name = 'Archify'; Source = 'https://github.com/tt-a1i/archify' },
    @{ Name = 'HyperFrames'; Source = 'https://github.com/heygen-com/hyperframes' },
    @{ Name = 'Open Design'; Source = 'https://github.com/nexu-io/open-design' },
    @{ Name = 'Career Ops'; Source = 'https://github.com/career-ops-hq/career-ops' },
    @{ Name = 'Humanizer'; Source = 'https://github.com/blader/humanizer' },
    @{ Name = 'Last 30 Days'; Source = 'https://github.com/mvanhorn/last30days-skill' },
    @{ Name = 'UI UX Pro Max'; Source = 'https://github.com/nextlevelbuilder/ui-ux-pro-max-skill' },
    @{ Name = 'REA'; Source = 'https://github.com/morluto/rea' },
    @{ Name = 'Reverse API Engineer'; Source = 'https://github.com/kalil0321/reverse-api-engineer' }
)

$failed = [System.Collections.Generic.List[string]]::new()
foreach ($item in $sources) {
    Write-Host "Importing $($item.Name)..."
    & npx paperclipai@latest skills import $item.Source --company-id $companyId
    if ($LASTEXITCODE -ne 0) {
        $failed.Add($item.Name)
        Write-Warning "Import failed for $($item.Name); continuing with the other sources."
    }
}

Write-Host ''
Write-Host 'Paperclip > Kabeesh Personal Intelligence > Skills: enable every imported skill on this ONE agent.' -ForegroundColor Cyan
Write-Host 'Paperclip loads the relevant skill for each task; do not create extra agents for these capabilities.'
Write-Host 'Audit the imported skill files before first use. Imported scripts have not been executed.'

if ($failed.Count -gt 0) {
    Write-Host "Sources needing retry: $($failed -join ', ')" -ForegroundColor Yellow
    exit 1
}
Write-Host 'All source imports completed. Full app/MCP dependencies still require their own on-demand setup.' -ForegroundColor Green
