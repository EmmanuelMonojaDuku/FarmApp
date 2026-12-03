package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

private const val TAG = "ShambaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiForecastReport(
    val headline: String,
    val projected30DayRevenue: String,
    val projected30DayEggs: String,
    val feedRiskLevel: String,
    val salesTrendSummary: String,
    val recommendations: List<String>
)

class ShambaAiService {

    private val assistantSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are ShambaAI, a practical, friendly poultry farm advisor tailored for small, medium, and commercial poultry farmers in Uganda and East Africa (familiar with ISA Brown, Kuroiler, Sasso, Cobb 500, Rainbow Rooster, Kienyeji breeds, Ugandan/East African feed brands, UGX/KES/TZS currencies, Newcastle/Gumboro/Fowl Pox vaccination schedules, and local tray pricing).
                Always use clear, simple, actionable language. Reference the farmer's live farm metrics provided in context whenever answering.
                For any poultry disease or treatment guidance, remind the farmer that your guidance is informational and does not replace a qualified veterinarian.
                """.trimIndent()
            )
        }
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = assistantSystemInstruction
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val forecastSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "One-sentence executive summary of the farm outlook"),
            "projected30DayRevenue" to Schema.string(description = "Formatted 30-day revenue forecast in the farm currency"),
            "projected30DayEggs" to Schema.string(description = "Projected 30-day egg output or flock output summary"),
            "feedRiskLevel" to Schema.enumeration(
                values = listOf("LOW", "MODERATE", "HIGH"),
                description = "Feed stockout risk based on remaining kg and bird count"
            ),
            "salesTrendSummary" to Schema.string(description = "Concise analysis of sales and expense trends"),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 specific, practical actions for the farmer"
            )
        )
    )

    private fun createForecastConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = forecastSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryForecastModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createForecastConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackForecastModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createForecastConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        history: List<Content>,
        userPromptWithContext: String,
        onStreamingText: (String) -> Unit
    ): String {
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userPromptWithContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamingText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateStructuredForecast(farmSnapshotPrompt: String): AiForecastReport {
        val jsonString = runWithFallback(primaryForecastModel, fallbackForecastModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(farmSnapshotPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI forecast returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val recArray = json.getJSONArray("recommendations")
        val recommendations = (0 until recArray.length()).map { recArray.getString(it) }

        return AiForecastReport(
            headline = json.getString("headline"),
            projected30DayRevenue = json.getString("projected30DayRevenue"),
            projected30DayEggs = json.getString("projected30DayEggs"),
            feedRiskLevel = json.getString("feedRiskLevel"),
            salesTrendSummary = json.getString("salesTrendSummary"),
            recommendations = recommendations
        )
    }
}
