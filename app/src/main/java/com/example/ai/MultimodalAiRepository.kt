package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val MM_TAG = "MultimodalAI"
private const val MM_PRIMARY_TIMEOUT_MS = 25_000L
private const val MM_FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_PDF_BYTES = 18 * 1024 * 1024 // keep safely under 20MB inline limit
private const val MAX_CODE_CHARS = 24_000
private const val MAX_IMAGE_DIMENSION = 1280

data class ModelCapabilityInfo(
    val capability: String,
    val primaryModel: String,
    val fallbackModel: String,
    val note: String,
)

object MultimodalCapabilityCatalog {
    val capabilities: List<ModelCapabilityInfo> = listOf(
        ModelCapabilityInfo(
            capability = "Images & Screenshots",
            primaryModel = "gemini-4-hydrogen (LOW)",
            fallbackModel = "gemini-3.5-flash-lite (MINIMAL)",
            note = "Selected via zero-permission Android Photo Picker; resized under 20MB.",
        ),
        ModelCapabilityInfo(
            capability = "PDF & Documents",
            primaryModel = "gemini-4-hydrogen (LOW)",
            fallbackModel = "gemini-3.5-flash-lite (MINIMAL)",
            note = "Opened via Android Storage Access Framework (max 18MB inline PDF).",
        ),
        ModelCapabilityInfo(
            capability = "Code & Text Files",
            primaryModel = "gemini-4-hydrogen (LOW)",
            fallbackModel = "gemini-3.5-flash-lite (MINIMAL)",
            note = "Reads up to 24,000 characters for review, debugging, and explanation.",
        ),
        ModelCapabilityInfo(
            capability = "Voice (STT / TTS)",
            primaryModel = "Android SpeechRecognizer / TTS",
            fallbackModel = "Text input fallback",
            note = "Built-in free device speech engines supporting English and Tamil (if voice pack installed).",
        ),
    )
}

data class MultimodalAnalysisResult(
    val fileName: String,
    val mimeType: String,
    val modelUsed: String,
    val responseText: String,
)

/**
 * Real multimodal inference via Firebase AI Logic (`Firebase.ai`).
 * Uses zero-permission Photo Picker / SAF URIs — never broad storage permissions.
 * Surfaces real errors honestly without mock placeholder output.
 */
class MultimodalAiRepository {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You are Personal AI Multimodal Assistant. Analyze attached images, screenshots, PDFs, or source code clearly and honestly. " +
                        "Never fabricate unreadable details. Never repeat secrets or API keys if present; warn the user instead. " +
                        "Use crisp headings and bullet points."
                )
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
                maxOutputTokens = 4096
            },
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "quota", "rate limit", "resource_exhausted").any { it in msg }
        }
        return false
    }

    private suspend fun runWithFallback(
        block: suspend (GenerativeModel) -> String,
    ): Pair<String, String> {
        try {
            val text = withTimeout(MM_PRIMARY_TIMEOUT_MS) { block(primaryModel) }
            return "gemini-4-hydrogen" to text
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(MM_TAG, "Primary multimodal model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(MM_TAG, "Primary multimodal model transient failure; failing over", e)
        }
        val fallbackText = withTimeout(MM_FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
        return "gemini-3.5-flash-lite" to fallbackText
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        val cursor = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        }.getOrNull()
        return cursor?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: (uri.lastPathSegment ?: "attachment")
    }

    suspend fun analyzeImageUri(
        context: Context,
        uri: Uri,
        userPrompt: String,
    ): Result<MultimodalAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val name = resolveDisplayName(context, uri)
            val bitmap = decodeScaledBitmap(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Could not decode the selected image."))
            val cleanPrompt = userPrompt.trim().ifBlank {
                "Explain this image or screenshot clearly. Highlight any UI issues, errors, code, or key takeaways."
            }
            val payload = content {
                image(bitmap)
                text(cleanPrompt)
            }
            val (modelUsed, text) = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(payload).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }
            bitmap.recycle()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty analysis."))
            } else {
                Result.success(
                    MultimodalAnalysisResult(
                        fileName = name,
                        mimeType = context.contentResolver.getType(uri) ?: "image/*",
                        modelUsed = modelUsed,
                        responseText = text,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(MM_TAG, "Image analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeDocumentOrCodeUri(
        context: Context,
        uri: Uri,
        userPrompt: String,
    ): Result<MultimodalAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val name = resolveDisplayName(context, uri)
            val mime = context.contentResolver.getType(uri) ?: inferMimeType(name)
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_PDF_BYTES) {
                        throw IllegalArgumentException("File exceeds the 18MB inline limit. Please select a smaller PDF or code file.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read the selected file."))

            val isPdf = mime.equals("application/pdf", ignoreCase = true) || name.endsWith(".pdf", ignoreCase = true)
            val cleanPrompt = userPrompt.trim().ifBlank {
                if (isPdf) "Summarize this PDF clearly with key points, dates, and action items."
                else "Review this code/document file. Explain what it does, spot bugs or security risks, and suggest concrete improvements."
            }

            val payload = if (isPdf) {
                content {
                    inlineData(bytes, "application/pdf")
                    text(cleanPrompt)
                }
            } else {
                val textBody = bytes.toString(Charsets.UTF_8).take(MAX_CODE_CHARS)
                content {
                    text("FILE: $name ($mime)\n\n$cleanPrompt\n\n---\n$textBody")
                }
            }

            val (modelUsed, reply) = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(payload).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }

            if (reply.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty document analysis."))
            } else {
                Result.success(
                    MultimodalAnalysisResult(
                        fileName = name,
                        mimeType = mime,
                        modelUsed = modelUsed,
                        responseText = reply,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(MM_TAG, "Document/code analysis failed", e)
            Result.failure(e)
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        } ?: return null
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sample = 1
        while (maxDim / sample > MAX_IMAGE_DIMENSION) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    private fun inferMimeType(name: String): String = when {
        name.endsWith(".pdf", true) -> "application/pdf"
        name.endsWith(".kt", true) || name.endsWith(".java", true) || name.endsWith(".py", true) ||
            name.endsWith(".js", true) || name.endsWith(".ts", true) || name.endsWith(".json", true) ||
            name.endsWith(".md", true) || name.endsWith(".txt", true) -> "text/plain"
        else -> "text/plain"
    }
}
