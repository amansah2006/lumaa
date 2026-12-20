package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "AiCaptionRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiCaptionRepository {
    private val captionSchema = Schema.obj(
        properties = mapOf(
            "captions" to Schema.array(
                items = Schema.string(),
                description = "Three engaging, natural Instagram-style caption options."
            ),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "Eight relevant lowercase hashtags without the # prefix."
            ),
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = captionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary AI model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary AI model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateCaptions(
        bitmap: Bitmap?,
        mood: String,
        category: String,
        locationHint: String,
    ): Result<AiCaptionResult> {
        return try {
            val instruction = buildString {
                append("Write 3 distinct, natural, tasteful social photo captions matching a ")
                append(mood)
                append(" tone for a post in the ")
                append(category)
                append(" category")
                if (locationHint.isNotBlank()) {
                    append(" taken at or inspired by ")
                    append(locationHint)
                }
                append(". Keep each caption crisp (1-2 sentences max, avoid cringe buzzwords or spammy emojis). ")
                append("Also provide 8 concise lowercase discovery hashtags without the '#' symbol.")
            }

            val prompt = content {
                if (bitmap != null) {
                    image(bitmap)
                }
                text(instruction)
            }

            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty response."))
            }

            val json = JSONObject(jsonText)
            val captionsArr = json.optJSONArray("captions")
            val tagsArr = json.optJSONArray("hashtags")
            val captions = buildList {
                if (captionsArr != null) {
                    for (i in 0 until captionsArr.length()) {
                        captionsArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
                    }
                }
            }
            val hashtags = buildList {
                if (tagsArr != null) {
                    for (i in 0 until tagsArr.length()) {
                        tagsArr.optString(i).trim().removePrefix("#").lowercase()
                            .replace(" ", "")
                            .takeIf { it.isNotEmpty() }
                            ?.let(::add)
                    }
                }
            }.distinct().take(10)

            if (captions.isEmpty()) {
                return Result.failure(IllegalStateException("No captions were returned. Please try again."))
            }
            Result.success(AiCaptionResult(captions = captions, hashtags = hashtags))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "AI caption generation timed out", e)
            Result.failure(Exception("Caption generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "AI caption generation failed", e)
            Result.failure(e)
        }
    }
}
