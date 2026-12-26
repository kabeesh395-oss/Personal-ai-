package com.example.data

data class OfficialIntegrationSpec(
    val platform: PlatformId,
    val currentStatus: String,
    val officialAuthMethod: String,
    val allowedCapabilities: String,
    val restrictionNote: String,
)

/**
 * Honest official-API capability reference shown in Settings & Integrations.
 * Never bypasses OAuth or scrapes restricted private feeds.
 */
object OfficialIntegrationsCatalog {
    val specs: List<OfficialIntegrationSpec> = listOf(
        OfficialIntegrationSpec(
            platform = PlatformId.GITHUB,
            currentStatus = "Public REST API active",
            officialAuthMethod = "GitHub App or OAuth 2.0 (PKCE) for private repos / writes",
            allowedCapabilities = "Public profile, repos, branches, open issues & PRs work now without keys. Private access requires registering a GitHub OAuth App + secure backend callback.",
            restrictionNote = "Never paste personal access tokens into AI chat or memory.",
        ),
        OfficialIntegrationSpec(
            platform = PlatformId.DEV_TO,
            currentStatus = "Public feed active",
            officialAuthMethod = "Forem/Dev.to API key (Settings → Extensions) for draft/publish",
            allowedCapabilities = "Public article discovery works now with zero credentials. Publishing drafts requires an authorized API key stored strictly outside AI memory (e.g., encrypted/secrets storage) and manual approval.",
            restrictionNote = "Auto-publishing without review is disabled by design.",
        ),
        OfficialIntegrationSpec(
            platform = PlatformId.LINKEDIN,
            currentStatus = "Manual draft & share only",
            officialAuthMethod = "Official LinkedIn OAuth 2.0 (`w_member_social` / `openid`)",
            allowedCapabilities = "Prepare post drafts and profile checklists safely inside Personal AI, then share manually via LinkedIn.",
            restrictionNote = "No scraping or unofficial automation. Official posting requires LinkedIn Developer App review.",
        ),
        OfficialIntegrationSpec(
            platform = PlatformId.UNSTOP,
            currentStatus = "Manual link & tracker",
            officialAuthMethod = "No public consumer write API",
            allowedCapabilities = "Save competitions, check deadlines, track eligibility, and build preparation checklists locally.",
            restrictionNote = "Zero scraping or automated form submission.",
        ),
        OfficialIntegrationSpec(
            platform = PlatformId.DEVPOST,
            currentStatus = "Manual link & tracker",
            officialAuthMethod = "No public write/OAuth API for submissions",
            allowedCapabilities = "Track hackathon deadlines, draft pitches, and organize team checklists locally.",
            restrictionNote = "Submit entries manually on the official Devpost page.",
        ),
    )
}
