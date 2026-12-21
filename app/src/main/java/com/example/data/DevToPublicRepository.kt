package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DevToArticle(
    val externalId: String,
    val title: String,
    val description: String,
    val author: String,
    val tags: List<String>,
    val url: String,
    val readingTimeMin: Int,
    val publishedAt: String,
    val positiveReactions: Int,
)

/**
 * Uses Dev.to's official free, unauthenticated public Forem REST API to discover developer articles.
 * Publishing/drafting to a user's Dev.to account requires a server-side API key and is never faked here.
 */
class DevToPublicRepository {

    suspend fun fetchPublicArticles(tag: String = "kotlin"): Result<List<DevToArticle>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanTag = tag.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
                val encodedTag = URLEncoder.encode(cleanTag, "UTF-8")
                val url = if (cleanTag.isNotEmpty()) {
                    "https://dev.to/api/articles?tag=$encodedTag&per_page=12"
                } else {
                    "https://dev.to/api/articles?per_page=12&top=7"
                }
                val raw = getJson(url)
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val user = obj.optJSONObject("user")
                    val tagsArr = obj.optJSONArray("tag_list")
                    val tags = if (tagsArr != null) {
                        (0 until tagsArr.length()).mapNotNull { tIdx ->
                            tagsArr.optString(tIdx).takeIf { it.isNotBlank() }
                        }
                    } else {
                        obj.optString("tags")
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                    }
                    DevToArticle(
                        externalId = obj.optLong("id", idx.toLong()).toString(),
                        title = obj.optString("title", "Untitled").trim(),
                        description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                        author = user?.optString("name")?.takeIf { it.isNotBlank() }
                            ?: user?.optString("username")?.takeIf { it.isNotBlank() }
                            ?: "Community author",
                        tags = tags.take(5),
                        url = obj.optString("url", ""),
                        readingTimeMin = obj.optInt("reading_time_minutes", 1).coerceAtLeast(1),
                        publishedAt = obj.optString("published_at", "").take(10),
                        positiveReactions = obj.optInt("positive_reactions_count", 0),
                    )
                }
            }
        }

    private fun getJson(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KabeeshAI-Android")
        }
        return try {
            val code = conn.responseCode
            if (code == 429) {
                throw IllegalStateException("Dev.to rate limit reached (HTTP 429). Try again shortly.")
            }
            if (code !in 200..299) {
                throw IllegalStateException("Dev.to API returned HTTP $code.")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
