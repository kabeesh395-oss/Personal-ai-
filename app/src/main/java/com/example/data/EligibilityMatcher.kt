package com.example.data

import com.example.local.LocalEligibilityProfileEntity
import com.example.local.LocalSavedOpportunityEntity
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

val OPPORTUNITY_CATEGORIES = listOf(
    "Free AI Tools",
    "Student Premium Offers",
    "AI Competitions",
    "Hackathons",
    "Internships",
    "Scholarships",
    "Developer Programmes",
    "Open-source Opportunities",
    "AI Courses & Certifications",
)

val TRACKER_STATUSES = listOf(
    "SAVED",
    "INTERESTED",
    "APPLIED",
    "SHORTLISTED",
    "REJECTED",
    "ARCHIVED",
)

data class EligibilityEvaluation(
    val status: String, // ELIGIBLE | PARTIAL_MATCH | CHECK_REQUIRED | EXPIRED
    val score: Int,
    val matchReasons: List<String>,
    val missingRequirements: List<String>,
    val daysUntilDeadline: Int?,
)

data class OfficialDiscoveryEntry(
    val id: String,
    val category: String,
    val platform: String,
    val title: String,
    val organizer: String,
    val url: String,
    val costTerms: String,
    val eligibilitySummary: String,
    val requiredDocs: String,
    val applicationProcess: String,
    val durationNote: String,
    val renewalNote: String,
    val requiresStudentEmail: Boolean = false,
    val requiresGitHub: Boolean = false,
    val targetKeywords: List<String> = emptyList(),
)

/**
 * Curated official starting points ONLY — no fabricated deadlines, prize pools, or fake promo codes.
 * Dynamic eligibility, quotas, and dates are always marked "Verify on official page".
 */
object OfficialStudentPrograms {
    val catalog: List<OfficialDiscoveryEntry> = listOf(
        OfficialDiscoveryEntry(
            id = "official_gh_student_pack",
            category = "Student Premium Offers",
            platform = "OFFICIAL",
            title = "GitHub Student Developer Pack",
            organizer = "GitHub Education",
            url = "https://education.github.com/pack",
            costTerms = "Free for verified students (partner terms vary — verify each offer)",
            eligibilitySummary = "Enrolled degree/diploma student (13+); verification via school email or enrollment document.",
            requiredDocs = "Student email or dated student ID / enrollment letter",
            applicationProcess = "Sign in to GitHub → Apply on education.github.com/pack → Wait for verification",
            durationNote = "While enrolled (typically re-verified periodically)",
            renewalNote = "Re-verify student status before expiry on GitHub Education",
            requiresStudentEmail = true,
            requiresGitHub = true,
            targetKeywords = listOf("git", "github", "python", "kotlin", "cloud"),
        ),
        OfficialDiscoveryEntry(
            id = "official_huggingface_learn",
            category = "AI Courses & Certifications",
            platform = "OFFICIAL",
            title = "Hugging Face Learn Courses",
            organizer = "Hugging Face",
            url = "https://huggingface.co/learn",
            costTerms = "Open course materials online (verify compute/GPU quotas separately)",
            eligibilitySummary = "Open to learners worldwide; basic Python recommended.",
            requiredDocs = "None (optional free HF account)",
            applicationProcess = "Visit huggingface.co/learn → Select NLP, Deep RL, or Agents course",
            durationNote = "Self-paced",
            renewalNote = "No expiry listed on public materials",
            targetKeywords = listOf("python", "ai", "ml", "nlp"),
        ),
        OfficialDiscoveryEntry(
            id = "official_gsoc",
            category = "Open-source Opportunities",
            platform = "OFFICIAL",
            title = "Google Summer of Code (GSoC)",
            organizer = "Google Open Source",
            url = "https://summerofcode.withgoogle.com/",
            costTerms = "Open-source program (verify annual stipend/timeline on official site)",
            eligibilitySummary = "18+ new/beginner open-source contributors; check annual country & timeline rules.",
            requiredDocs = "Project proposal & public code/open-source contribution history",
            applicationProcess = "Browse participating orgs → Contribute early → Submit proposal during official window",
            durationNote = "Seasonal (verify current year's dates on official site)",
            renewalNote = "Annual cycle",
            requiresGitHub = true,
            targetKeywords = listOf("open source", "git", "python", "kotlin", "java", "c++"),
        ),
        OfficialDiscoveryEntry(
            id = "official_kaggle_comps",
            category = "AI Competitions",
            platform = "OFFICIAL",
            title = "Kaggle AI & ML Competitions",
            organizer = "Kaggle",
            url = "https://www.kaggle.com/competitions",
            costTerms = "Verify competition rules & notebook GPU quotas on Kaggle",
            eligibilitySummary = "Open internationally with age/rule restrictions per competition.",
            requiredDocs = "Verified Kaggle account; competition rule acceptance",
            applicationProcess = "Pick a Getting Started or Featured competition → Join → Submit notebook predictions",
            durationNote = "Varies per competition",
            renewalNote = "Check individual deadline on Kaggle",
            targetKeywords = listOf("python", "ml", "ai", "data"),
        ),
        OfficialDiscoveryEntry(
            id = "official_unstop_hub",
            category = "Hackathons",
            platform = "UNSTOP",
            title = "Unstop Student Hackathons & Challenges",
            organizer = "Unstop",
            url = "https://unstop.com/hackathons",
            costTerms = "Verify entry fee/eligibility per listing on unstop.com",
            eligibilitySummary = "Students & early-career developers (varies by organizer & country).",
            requiredDocs = "Resume / college ID / team details depending on event",
            applicationProcess = "Open official listing → Check eligibility & deadline → Register manually",
            durationNote = "Varies per event",
            renewalNote = "Track deadlines inside Kabeesh Opportunity Tracker",
            targetKeywords = listOf("hackathon", "dsa", "ai", "python", "kotlin"),
        ),
        OfficialDiscoveryEntry(
            id = "official_devpost_hub",
            category = "Hackathons",
            platform = "DEVPOST",
            title = "Devpost Global Hackathons",
            organizer = "Devpost",
            url = "https://devpost.com/hackathons",
            costTerms = "Verify rules & prizes on each hackathon page",
            eligibilitySummary = "Global & regional online hackathons; check age/country exclusions per event.",
            requiredDocs = "Public repo link, demo video, and project description",
            applicationProcess = "Register on Devpost → Build original project → Submit manually before cutoff",
            durationNote = "Varies per hackathon",
            renewalNote = "Track submission deadlines locally",
            requiresGitHub = true,
            targetKeywords = listOf("hackathon", "github", "ai", "web", "android"),
        ),
        OfficialDiscoveryEntry(
            id = "official_msft_student_ambassador",
            category = "Developer Programmes",
            platform = "OFFICIAL",
            title = "Microsoft Learn Student Ambassadors",
            organizer = "Microsoft",
            url = "https://mvp.microsoft.com/studentambassadors",
            costTerms = "No application fee listed (verify current benefits on official site)",
            eligibilitySummary = "Currently enrolled degree students (16+); verify country & cohort status.",
            requiredDocs = "Enrollment proof & community/learning activity",
            applicationProcess = "Review current program guidelines → Register on Microsoft Learn → Apply",
            durationNote = "While actively enrolled & meeting milestones",
            renewalNote = "Annual/quarterly milestones per official terms",
            requiresStudentEmail = true,
            targetKeywords = listOf("azure", "ai", "cloud", "community"),
        ),
        OfficialDiscoveryEntry(
            id = "official_google_cloud_edu",
            category = "Free AI Tools",
            platform = "OFFICIAL",
            title = "Google Cloud Skills Boost & Education",
            organizer = "Google Cloud",
            url = "https://cloud.google.com/edu",
            costTerms = "Check current free tier, credit caps & expiry terms on Google Cloud",
            eligibilitySummary = "Students, educators & developers (verify regional/billing terms).",
            requiredDocs = "Google account (and student/faculty verification if applying for edu credits)",
            applicationProcess = "Open cloud.google.com/edu → Review current credit program terms",
            durationNote = "Credits typically expire — confirm exact duration officially",
            renewalNote = "Verify billing safeguards before activating any cloud credits",
            requiresStudentEmail = true,
            targetKeywords = listOf("cloud", "ai", "ml", "vertex"),
        ),
        OfficialDiscoveryEntry(
            id = "official_github_internships",
            category = "Internships",
            platform = "OFFICIAL",
            title = "Open Tech & AI Internship Boards",
            organizer = "Official Company Careers / Unstop",
            url = "https://unstop.com/internships",
            costTerms = "Verify stipend/compensation on official posting",
            eligibilitySummary = "Check degree, graduation year, and location restrictions per posting.",
            requiredDocs = "Updated resume, GitHub portfolio links, transcripts if requested",
            applicationProcess = "Filter by role/year → Prepare tailored resume → Apply directly on official site",
            durationNote = "Typically 2–6 months",
            renewalNote = "Seasonal hiring windows",
            requiresGitHub = true,
            targetKeywords = listOf("internship", "dsa", "python", "kotlin", "ai"),
        ),
        OfficialDiscoveryEntry(
            id = "official_scholarships_info",
            category = "Scholarships",
            platform = "OFFICIAL",
            title = "Google & IEEE Student Scholarships Hub",
            organizer = "Google Build Your Future",
            url = "https://buildyourfuture.withgoogle.com/scholarships",
            costTerms = "Verify eligibility, cycle dates & terms officially",
            eligibilitySummary = "Degree-seeking CS/tech students (check region & cohort rules).",
            requiredDocs = "Transcripts, essays, resume, and recommendation letters as required",
            applicationProcess = "Visit buildyourfuture.withgoogle.com/scholarships → Check open cycles",
            durationNote = "Annual scholarship cycles",
            renewalNote = "Check upcoming window dates on official page",
            requiresStudentEmail = true,
            targetKeywords = listOf("scholarship", "cs", "ai", "student"),
        ),
    )
}

object EligibilityMatcher {

    fun normalizeDedupeKey(title: String, url: String): String {
        val cleanUrl = url.trim().lowercase().removePrefix("https://").removePrefix("http://").trimEnd('/')
        val cleanTitle = title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
        return if (cleanUrl.isNotBlank()) "url:$cleanUrl" else "title:$cleanTitle"
    }

    fun daysUntilDeadline(deadline: String, todayDate: String = currentDateKey()): Int? {
        if (!Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(deadline.trim())) return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val target = fmt.parse(deadline.trim()) ?: return null
            val today = fmt.parse(todayDate) ?: return null
            ((target.time - today.time) / (1000L * 60L * 60L * 24L)).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun evaluate(
        opp: LocalSavedOpportunityEntity,
        profile: LocalEligibilityProfileEntity,
        todayDate: String = currentDateKey(),
    ): EligibilityEvaluation {
        val daysLeft = daysUntilDeadline(opp.deadline, todayDate)
        if (daysLeft != null && daysLeft < 0) {
            return EligibilityEvaluation(
                status = "EXPIRED",
                score = 0,
                matchReasons = emptyList(),
                missingRequirements = listOf("Deadline passed (${opp.deadline})"),
                daysUntilDeadline = daysLeft,
            )
        }

        val haystack = "${opp.title} ${opp.eligibility} ${opp.category} ${opp.notes} ${opp.requiredDocs}".lowercase()
        val skills = profile.skillsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val reasons = mutableListOf<String>()
        val missing = mutableListOf<String>()
        var score = 50

        val skillMatches = skills.filter { it in haystack }
        if (skillMatches.isNotEmpty()) {
            reasons.add("Matches your skills: ${skillMatches.take(3).joinToString(", ")}")
            score += (skillMatches.size * 10).coerceAtMost(25)
        }

        if ("student" in haystack || "undergrad" in haystack || "degree" in haystack) {
            if (profile.educationLevel.isNotBlank()) {
                reasons.add("Education level: ${profile.educationLevel}")
                score += 10
            }
        }
        if ("student email" in haystack || "school email" in haystack || "edu email" in haystack) {
            if (profile.hasStudentEmail) {
                reasons.add("Student email verified available")
                score += 10
            } else {
                missing.add("Requires student/school email verification")
                score -= 15
            }
        }
        if ("github" in haystack || "open-source" in haystack || "open source" in haystack || "repo" in haystack) {
            if (profile.hasGitHubProfile) {
                reasons.add("GitHub profile linked")
                score += 10
            } else {
                missing.add("Add a public GitHub profile to strengthen eligibility")
                score -= 10
            }
        }
        if (profile.country.isNotBlank() && profile.country.lowercase() in haystack) {
            reasons.add("Region note matches ${profile.country}")
            score += 5
        }
        if (opp.verificationStatus == "AI_DISCOVERED_UNVERIFIED") {
            missing.add("Unverified AI note — confirm exact deadline, free terms & eligibility on official website")
        } else if (opp.deadline.isBlank()) {
            missing.add("Check official page for live deadline")
        }

        val finalScore = score.coerceIn(0, 100)
        val status = when {
            missing.any { it.startsWith("Requires ") } -> "PARTIAL_MATCH"
            opp.verificationStatus == "AI_DISCOVERED_UNVERIFIED" -> "CHECK_REQUIRED"
            finalScore >= 70 && missing.none { it.contains("Add a public GitHub") } -> "ELIGIBLE"
            else -> "PARTIAL_MATCH"
        }

        return EligibilityEvaluation(
            status = status,
            score = finalScore,
            matchReasons = reasons.ifEmpty { listOf("Saved to your ${opp.category} tracker") },
            missingRequirements = missing,
            daysUntilDeadline = daysLeft,
        )
    }
}
