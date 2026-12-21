package com.example.data

import com.example.local.LocalAgentActivityEntity
import com.example.local.LocalMonitoredRepoEntity
import com.example.local.LocalPersonalMemoryEntity
import com.example.local.LocalSavedOpportunityEntity
import com.example.study.PersonalizedStudyPlan

data class DailyBriefItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val section: NavSection,
    val badge: String,
)

data class DailyAssistantBrief(
    val todayTasks: List<DailyBriefItem>,
    val pendingDeadlines: List<DailyBriefItem>,
    val studyRecommendations: List<DailyBriefItem>,
    val savedOpportunities: List<DailyBriefItem>,
    val projectUpdates: List<DailyBriefItem>,
    val importantReminders: List<DailyBriefItem>,
) {
    val totalActionableCount: Int
        get() = todayTasks.size + pendingDeadlines.size + studyRecommendations.size + importantReminders.size
}

/**
 * Pure, deduplicated daily overview builder for Phase 6.
 * Aggregates only REAL local/cloud records — never fabricates tasks, deadlines, or updates.
 */
object DailyAssistantEngine {

    fun buildDailyBrief(
        tasks: List<WorkspaceTask>,
        opportunities: List<LocalSavedOpportunityEntity>,
        studyPlan: PersonalizedStudyPlan,
        monitoredRepos: List<LocalMonitoredRepoEntity>,
        activityLog: List<LocalAgentActivityEntity>,
        memories: List<LocalPersonalMemoryEntity>,
        todayDate: String = currentDateKey(),
    ): DailyAssistantBrief {
        val seenKeys = mutableSetOf<String>()
        fun acceptUnique(key: String): Boolean = seenKeys.add(key.trim().lowercase())

        // 1. Today's tasks (permanent pending first, then high-priority monthly pending)
        val todayTasks = mutableListOf<DailyBriefItem>()
        tasks.filter { !it.archived && !it.paused && !it.completed }
            .sortedWith(
                compareBy<WorkspaceTask> { if (it.categoryEnum == TaskCategory.PERMANENT) 0 else 1 }
                    .thenBy { it.priorityEnum.sortOrder }
            )
            .forEach { task ->
                if (todayTasks.size < 4 && acceptUnique(task.title)) {
                    todayTasks.add(
                        DailyBriefItem(
                            id = "task_${task.id}",
                            title = task.title,
                            subtitle = if (task.categoryEnum == TaskCategory.PERMANENT) {
                                "${task.recurrenceEnum.label} habit · Streak ${task.streakCount}"
                            } else {
                                "${task.priorityEnum.label} monthly goal"
                            },
                            section = NavSection.TASKS,
                            badge = task.priorityEnum.label.uppercase(),
                        )
                    )
                }
            }

        // 2. Pending deadlines (due within 14 days from tasks or saved opportunities)
        val pendingDeadlines = mutableListOf<DailyBriefItem>()
        opportunities
            .filter { it.trackerStatus != "ARCHIVED" && it.trackerStatus != "REJECTED" }
            .mapNotNull { opp ->
                val days = EligibilityMatcher.daysUntilDeadline(opp.deadline, todayDate)
                if (days != null && days in 0..14) opp to days else null
            }
            .sortedBy { it.second }
            .forEach { (opp, days) ->
                if (pendingDeadlines.size < 3 && acceptUnique("dl_${opp.title}")) {
                    pendingDeadlines.add(
                        DailyBriefItem(
                            id = "opp_dl_${opp.id}",
                            title = opp.title,
                            subtitle = "${opp.category} · Due ${opp.deadline}",
                            section = NavSection.INTEGRATIONS,
                            badge = when (days) {
                                0 -> "TODAY"
                                1 -> "1 DAY"
                                else -> "${days}D"
                            },
                        )
                    )
                }
            }
        tasks.filter { !it.archived && !it.completed && !it.deadline.isNullOrBlank() }
            .mapNotNull { t ->
                val dl = t.deadline.orEmpty()
                val days = EligibilityMatcher.daysUntilDeadline(dl, todayDate)
                if (days != null && days in 0..14) t to days else null
            }
            .sortedBy { it.second }
            .forEach { (t, days) ->
                if (pendingDeadlines.size < 4 && acceptUnique("dl_${t.title}")) {
                    pendingDeadlines.add(
                        DailyBriefItem(
                            id = "task_dl_${t.id}",
                            title = t.title,
                            subtitle = "Task deadline · ${t.deadline}",
                            section = NavSection.TASKS,
                            badge = if (days == 0) "TODAY" else "${days}D",
                        )
                    )
                }
            }

        // 3. Study recommendations (deduplicated)
        val studyRecs = mutableListOf<DailyBriefItem>()
        studyPlan.nextRecommendation?.let { rec ->
            if (acceptUnique("study_${rec.lesson.id}")) {
                studyRecs.add(
                    DailyBriefItem(
                        id = "study_${rec.lesson.id}",
                        title = rec.lesson.title,
                        subtitle = "${rec.course.track.shortLabel} · ${rec.reason}",
                        section = NavSection.STUDY,
                        badge = if (studyPlan.weakTopics.isNotEmpty()) "REVIEW" else "NEXT",
                    )
                )
            }
        }
        studyPlan.weakTopics.take(2).forEach { mk ->
            if (acceptUnique("study_${mk.lessonId}")) {
                studyRecs.add(
                    DailyBriefItem(
                        id = "weak_${mk.id}",
                        title = mk.stepTitle,
                        subtitle = "${mk.trackName} · Missed ${mk.mistakeCount}x",
                        section = NavSection.MEMORY,
                        badge = "WEAK TOPIC",
                    )
                )
            }
        }

        // 4. Saved opportunities (not already listed in deadlines above)
        val savedOpps = opportunities
            .filter { it.trackerStatus in setOf("SAVED", "INTERESTED") }
            .filter { acceptUnique("dl_${it.title}") }
            .take(3)
            .map { opp ->
                DailyBriefItem(
                    id = "saved_opp_${opp.id}",
                    title = opp.title,
                    subtitle = "${opp.platform} · ${opp.category} (${opp.trackerStatus})",
                    section = NavSection.INTEGRATIONS,
                    badge = opp.trackerStatus,
                )
            }

        // 5. Project updates (real monitored GitHub repos)
        val projectUpdates = monitoredRepos.take(3).map { repo ->
            val msg = repo.lastCommitMessage.ifBlank { "Open to inspect latest commits & PRs" }
            DailyBriefItem(
                id = "repo_${repo.repoFullName}",
                title = repo.repoFullName,
                subtitle = "$msg · ${repo.openIssuesCount} issues, ${repo.openPrsCount} PRs",
                section = NavSection.GITHUB,
                badge = repo.language.ifBlank { "REPO" }.uppercase(),
            )
        }

        // 6. Important reminders (pending approvals + pinned confirmed memories)
        val reminders = mutableListOf<DailyBriefItem>()
        val pendingApprovals = activityLog.count { it.approvalStatus == "PENDING_APPROVAL" }
        if (pendingApprovals > 0) {
            reminders.add(
                DailyBriefItem(
                    id = "rem_approvals",
                    title = "$pendingApprovals pending agent approval(s)",
                    subtitle = "Review external action drafts before proceeding",
                    section = NavSection.AGENTS,
                    badge = "APPROVAL",
                )
            )
        }
        memories.filter { it.pinned }.take(2).forEach { mem ->
            if (acceptUnique("mem_${mem.title}")) {
                reminders.add(
                    DailyBriefItem(
                        id = "rem_mem_${mem.id}",
                        title = mem.title,
                        subtitle = mem.content.take(90),
                        section = NavSection.MEMORY,
                        badge = "PINNED",
                    )
                )
            }
        }

        return DailyAssistantBrief(
            todayTasks = todayTasks,
            pendingDeadlines = pendingDeadlines,
            studyRecommendations = studyRecs,
            savedOpportunities = savedOpps,
            projectUpdates = projectUpdates,
            importantReminders = reminders,
        )
    }
}
