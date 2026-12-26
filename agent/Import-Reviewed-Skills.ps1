$ErrorActionPreference = 'Stop'

$companyId = Read-Host 'Enter the Paperclip company ID'
if ([string]::IsNullOrWhiteSpace($companyId)) { throw 'A Paperclip company ID is required.' }

$skills = @(
    @{ Name = 'Ponytail'; Repo = 'https://github.com/DietrichGebert/ponytail'; Note = 'Review current repository contents and scripts first.' },
    @{ Name = 'Taste Skill'; Repo = 'https://github.com/Leonxlnx/taste-skill'; Note = 'Design/frontend skill.' },
    @{ Name = 'Impeccable'; Repo = 'https://github.com/pbakaus/impeccable'; Note = 'Skills import; optional CLI is separate.' },
    @{ Name = 'Archify'; Repo = 'https://github.com/tt-a1i/archify'; Note = 'Review scripts and dependencies first.' },
    @{ Name = 'Humanizer'; Repo = 'https://github.com/blader/humanizer'; Note = 'Writing only; respect disclosure rules.' },
    @{ Name = 'Last 30 Days'; Repo = 'https://github.com/mvanhorn/last30days-skill'; Note = 'Review optional API keys and data sources.' },
    @{ Name = 'UI UX Pro Max'; Repo = 'https://github.com/nextlevelbuilder/ui-ux-pro-max-skill'; Note = 'Design skill.' },
    @{ Name = 'Reverse API Engineer'; Repo = 'https://github.com/kalil0321/reverse-api-engineer'; Note = 'Only for authorized targets; review scripts first.' }
)
for ($i = 0; $i -lt $skills.Count; $i++) { Write-Host "[$($i + 1)] $($skills[$i].Name) — $($skills[$i].Note)" }
Write-Host '[A] Import all listed skill repos after reviewing them'
Write-Host '[Q] Quit'
$choice = Read-Host 'Choose a number, A, or Q'
if ($choice -eq 'Q') { exit 0 }
if ($choice -eq 'A') { $selected = $skills }
else {
    $selection = 0
    if (-not [int]::TryParse($choice, [ref]$selection) -or $selection -lt 1 -or $selection -gt $skills.Count) { throw 'Choose a listed number, A, or Q.' }
    $selected = @($skills[$selection - 1])
}
Write-Host 'Imports are added to the company library only. Nothing is attached or executed.' -ForegroundColor Cyan
foreach ($skill in $selected) {
    & npx paperclipai@latest skills import $skill.Repo --company-id $companyId
    if ($LASTEXITCODE -ne 0) { throw "Import failed for $($skill.Name). No agent attachment was made." }
}
Write-Host 'Review the imported skill files in Paperclip before attaching them to an agent.' -ForegroundColor Green
