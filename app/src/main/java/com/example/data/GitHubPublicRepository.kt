package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GitHubPublicProfile(
    val login: String,
    val name: String,
    val bio: String,
    val publicRepos: Int,
    val followers: Int,
    val following: Int,
    val htmlUrl: String,
)

data class GitHubPublicRepo(
    val id: Long,
    val name: String,
    val description: String,
    val language: String,
    val stars: Int,
    val forks: Int,
    val openIssues: Int,
    val updatedAt: String,
    val htmlUrl: String,
    val isFork: Boolean,
)

data class GitHubFetchSnapshot(
    val profile: GitHubPublicProfile,
    val repos: List<GitHubPublicRepo>,
)

data class GitHubCommitItem(
    val sha: String,
    val message: String,
    val author: String,
    val date: String,
    val url: String,
)

data class GitHubIssueItem(
    val number: Int,
    val title: String,
    val author: String,
    val isPullRequest: Boolean,
    val updatedAt: String,
    val url: String,
)

data class GitHubRepoDetailsSnapshot(
    val owner: String,
    val repoName: String,
    val fullName: String,
    val defaultBranch: String,
    val branches: List<String>,
    val commits: List<GitHubCommitItem>,
    val issues: List<GitHubIssueItem>,
    val pullRequests: List<GitHubIssueItem>,
    val fetchedAtMs: Long,
)

/**
 * Fetches strictly PUBLIC data from GitHub's free unauthenticated REST API.
 * Never requests or stores private tokens/secrets, and never fabricates data.
 * Private repos, creating issues, file edits, and pushes require an official backend OAuth/GitHub App flow.
 */
class GitHubPublicRepository {

    suspend fun fetchPublicSnapshot(rawUsername: String): Result<GitHubFetchSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val username = rawUsername.trim().removePrefix("@")
                require(username.isNotEmpty()) { "Enter a public GitHub username first." }
                require(Regex("^[a-zA-Z0-9-]{1,39}$").matches(username)) {
                    "GitHub username may only contain letters, numbers, or hyphens."
                }
                val encoded = URLEncoder.encode(username, "UTF-8")
                val profileJson = JSONObject(getJson("https://api.github.com/users/$encoded"))
                val profile = GitHubPublicProfile(
                    login = profileJson.optString("login", username),
                    name = profileJson.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: username,
                    bio = profileJson.optString("bio").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                    publicRepos = profileJson.optInt("public_repos", 0),
                    followers = profileJson.optInt("followers", 0),
                    following = profileJson.optInt("following", 0),
                    htmlUrl = profileJson.optString("html_url", "https://github.com/$encoded"),
                )

                val reposArray = JSONArray(
                    getJson("https://api.github.com/users/$encoded/repos?sort=updated&per_page=15")
                )
                val repos = (0 until reposArray.length()).map { idx ->
                    val r = reposArray.getJSONObject(idx)
                    GitHubPublicRepo(
                        id = r.optLong("id", idx.toLong()),
                        name = r.optString("name", "unnamed"),
                        description = r.optString("description").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                        language = r.optString("language").takeIf { it.isNotBlank() && it != "null" } ?: "N/A",
                        stars = r.optInt("stargazers_count", 0),
                        forks = r.optInt("forks_count", 0),
                        openIssues = r.optInt("open_issues_count", 0),
                        updatedAt = r.optString("updated_at", "").take(10),
                        htmlUrl = r.optString("html_url", ""),
                        isFork = r.optBoolean("fork", false),
                    )
                }

                GitHubFetchSnapshot(profile = profile, repos = repos)
            }
        }

    suspend fun fetchRepoDetails(
        rawOwner: String,
        rawRepo: String,
    ): Result<GitHubRepoDetailsSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val owner = rawOwner.trim().removePrefix("@")
            val repo = rawRepo.trim()
            require(Regex("^[a-zA-Z0-9-]{1,39}$").matches(owner)) { "Invalid GitHub owner name." }
            require(Regex("^[a-zA-Z0-9._-]{1,100}$").matches(repo)) { "Invalid GitHub repository name." }

            val encOwner = URLEncoder.encode(owner, "UTF-8")
            val encRepo = URLEncoder.encode(repo, "UTF-8")
            val base = "https://api.github.com/repos/$encOwner/$encRepo"

            val metaObj = JSONObject(getJson(base))
            val defaultBranch = metaObj.optString("default_branch", "main")

            val branchesArr = runCatching { JSONArray(getJson("$base/branches?per_page=12")) }.getOrNull() ?: JSONArray()
            val branches = (0 until branchesArr.length()).mapNotNull { idx ->
                branchesArr.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() }
            }

            val commitsArr = runCatching { JSONArray(getJson("$base/commits?per_page=10")) }.getOrNull() ?: JSONArray()
            val commits = (0 until commitsArr.length()).mapNotNull { idx ->
                val item = commitsArr.optJSONObject(idx) ?: return@mapNotNull null
                val commitObj = item.optJSONObject("commit") ?: return@mapNotNull null
                val authorObj = commitObj.optJSONObject("author")
                GitHubCommitItem(
                    sha = item.optString("sha", "").take(7),
                    message = commitObj.optString("message", "").lineSequence().firstOrNull().orEmpty(),
                    author = authorObj?.optString("name")?.takeIf { it.isNotBlank() } ?: owner,
                    date = authorObj?.optString("date", "")?.take(10).orEmpty(),
                    url = item.optString("html_url", ""),
                )
            }

            val rawIssuesArr = runCatching { JSONArray(getJson("$base/issues?state=open&per_page=15")) }.getOrNull() ?: JSONArray()
            val issues = mutableListOf<GitHubIssueItem>()
            for (idx in 0 until rawIssuesArr.length()) {
                val item = rawIssuesArr.optJSONObject(idx) ?: continue
                if (item.has("pull_request")) continue
                val userObj = item.optJSONObject("user")
                issues.add(
                    GitHubIssueItem(
                        number = item.optInt("number", 0),
                        title = item.optString("title", ""),
                        author = userObj?.optString("login", "").orEmpty(),
                        isPullRequest = false,
                        updatedAt = item.optString("updated_at", "").take(10),
                        url = item.optString("html_url", ""),
                    )
                )
            }

            val rawPrsArr = runCatching { JSONArray(getJson("$base/pulls?state=open&per_page=10")) }.getOrNull() ?: JSONArray()
            val prs = (0 until rawPrsArr.length()).mapNotNull { idx ->
                val item = rawPrsArr.optJSONObject(idx) ?: return@mapNotNull null
                val userObj = item.optJSONObject("user")
                GitHubIssueItem(
                    number = item.optInt("number", 0),
                    title = item.optString("title", ""),
                    author = userObj?.optString("login", "").orEmpty(),
                    isPullRequest = true,
                    updatedAt = item.optString("updated_at", "").take(10),
                    url = item.optString("html_url", ""),
                )
            }

            GitHubRepoDetailsSnapshot(
                owner = owner,
                repoName = repo,
                fullName = "$owner/$repo",
                defaultBranch = defaultBranch,
                branches = branches,
                commits = commits,
                issues = issues,
                pullRequests = prs,
                fetchedAtMs = System.currentTimeMillis(),
            )
        }
    }

    private fun getJson(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "KabeeshAI-Android")
        }
        return try {
            val code = conn.responseCode
            if (code == 404) {
                throw IllegalStateException("GitHub resource not found (HTTP 404).")
            }
            if (code == 403) {
                throw IllegalStateException("GitHub public API rate limit reached (HTTP 403). Try again later.")
            }
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API returned HTTP $code.")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
