package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class ConversationIdea(
    val title: String,
    val starter: String,
    val whyItWorks: String
)

data class SmartFollowUpSuggestion(
    val promptQuestion: String,
    val suggestedDaysFromNow: Int,
    val suggestedMessage: String
)

class KinoraAiService {
    companion object {
        private const val TAG = "KinoraAiService"
        private const val DEFAULT_MODEL = "gemini-3.8-flash"
        private const val FAST_MODEL = "gemini-3.5-flash-lite"
        private const val TIMEOUT_MS = 60_000L
        private const val DAILY_ATTEMPT_TIMEOUT_MS = 28_000L
    }

    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private val conversationSchema = Schema.obj(
        properties = mapOf(
            "ideas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short 3-5 word theme title"),
                        "starter" to Schema.string(description = "Natural, warm conversation starter or question"),
                        "whyItWorks" to Schema.string(description = "One brief sentence explaining the thoughtful angle")
                    )
                ),
                description = "3 to 5 thoughtful, non-robotic conversation ideas"
            )
        )
    )

    private val followUpSchema = Schema.obj(
        properties = mapOf(
            "promptQuestion" to Schema.string(description = "Short caring question asking user if they want to schedule a follow-up reminder"),
            "suggestedDaysFromNow" to Schema.integer(description = "Recommended days from today to follow up, between 1 and 21"),
            "suggestedMessage" to Schema.string(description = "Thoughtful, concise follow-up message the user can send later")
        )
    )

    private val conversationModel by lazy {
        aiBackend.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                temperature = 0.85f
                responseMimeType = "application/json"
                responseSchema = conversationSchema
            },
            systemInstruction = content {
                text(
                    "You are KINORA's warm relationship communication coach. " +
                        "Generate natural, heartfelt, culturally respectful, non-robotic conversation ideas " +
                        "that help people stay genuinely close to loved ones. Never be overly formal or generic."
                )
            },
            requestOptions = RequestOptions(timeoutInMillis = 55_000L)
        )
    }

    private val followUpModel by lazy {
        aiBackend.generativeModel(
            modelName = FAST_MODEL,
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
                responseSchema = followUpSchema
            },
            requestOptions = RequestOptions(timeoutInMillis = 55_000L)
        )
    }

    private val dailySuggestionModel by lazy {
        aiBackend.generativeModel(
            modelName = FAST_MODEL,
            generationConfig = generationConfig {
                temperature = 0.8f
                maxOutputTokens = 140
            },
            systemInstruction = content {
                text(
                    "You are KINORA, a warm relationship companion. " +
                        "Respond with ONLY 1-2 short, encouraging sentences reminding the user to stay in touch. " +
                        "Never include quotes, markdown, or bullet points."
                )
            },
            requestOptions = RequestOptions(timeoutInMillis = 25_000L)
        )
    }

    private val messageStreamingModel by lazy {
        aiBackend.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                temperature = 0.85f
            },
            systemInstruction = content {
                text(
                    "You are KINORA's personal message writer. Write authentic, emotionally resonant, " +
                        "human-sounding messages ready to send via SMS or WhatsApp. Output ONLY the message text " +
                        "without quotes, preambles, or explanations."
                )
            },
            requestOptions = RequestOptions(timeoutInMillis = 55_000L)
        )
    }

    suspend fun generateConversationStarters(
        firstName: String?,
        relationship: String,
        category: String,
        optionalContext: String?,
        preferredLanguage: String,
        minimizeContext: Boolean
    ): List<ConversationIdea> = withContext(Dispatchers.IO) {
        val safeName = firstName?.trim()?.substringBefore(" ").orEmpty().ifBlank { "someone special" }
        val contextLine = if (!minimizeContext && !optionalContext.isNullOrBlank()) {
            "Recent personal note to keep in mind: ${optionalContext.take(240)}"
        } else {
            ""
        }
        val prompt = buildString {
            appendLine("Generate 4 thoughtful, natural conversation ideas for talking with $safeName.")
            appendLine("Relationship: $relationship")
            appendLine("Conversation category: $category")
            appendLine("Language: $preferredLanguage")
            if (contextLine.isNotBlank()) appendLine(contextLine)
            appendLine("Avoid cliché or robotic phrasing. Make each idea distinct and easy to say out loud or text.")
        }

        try {
            val response = withTimeout(TIMEOUT_MS) {
                conversationModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
            val root = extractJsonObject(raw)
            val arr = root.optJSONArray("ideas")
                ?: throw IllegalStateException("Unexpected AI response format.")
            val ideas = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val title = obj.optString("title", "").trim()
                val starter = obj.optString("starter", "").trim()
                val whyItWorks = obj.optString("whyItWorks", "").trim()
                if (starter.isBlank()) null
                else ConversationIdea(
                    title = title.ifBlank { "Warm Check-in" },
                    starter = starter,
                    whyItWorks = whyItWorks.ifBlank { "Natural and easy to respond to." }
                )
            }
            if (ideas.isEmpty()) {
                throw IllegalStateException("No conversation ideas returned.")
            }
            ideas
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Conversation starter generation timed out", e)
            throw IllegalStateException("Suggestion request timed out after 60 seconds. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate conversation starters", e)
            throw e
        }
    }

    fun generateMessageStream(
        recipientName: String?,
        relationship: String,
        category: String,
        tone: String,
        length: String,
        extraContext: String?,
        preferredLanguage: String
    ): Flow<String> = flow {
        val safeFirstName = recipientName?.trim()?.substringBefore(" ").orEmpty().ifBlank { "Friend" }
        val prompt = buildString {
            appendLine("Write one $length personal message to $safeFirstName ($relationship).")
            appendLine("Occasion / Message type: $category")
            appendLine("Tone: $tone")
            appendLine("Language: $preferredLanguage")
            if (!extraContext.isNullOrBlank()) {
                appendLine("Personal touch to include naturally: ${extraContext.take(280)}")
            }
            appendLine("Keep it genuine, warm, and ready to send without placeholders like [Name] if a name was given.")
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(TIMEOUT_MS) {
                messageStreamingModel.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            val finalMessage = accumulated.toString().trim()
            if (finalMessage.isEmpty()) {
                throw IllegalStateException("Gemini returned an empty message.")
            }
            if (finalMessage != accumulated.toString()) {
                emit(finalMessage)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Message streaming timed out", e)
            throw IllegalStateException("Message generation timed out. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stream generated message", e)
            throw e
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateDailySuggestion(
        dueCount: Int,
        upcomingOccasionSummary: String?,
        preferredLanguage: String
    ): String = withContext(Dispatchers.IO) {
        val prompt = buildString {
            appendLine("Write one warm, motivating 1-2 sentence daily relationship reflection for the KINORA home dashboard.")
            appendLine("People due for connection today: $dueCount.")
            if (!upcomingOccasionSummary.isNullOrBlank()) {
                appendLine("Upcoming occasion context: $upcomingOccasionSummary")
            }
            appendLine("Language: $preferredLanguage. Keep it calm, encouraging, and never guilt-tripping.")
        }

        var lastError: Exception? = null
        for (attempt in 1..2) {
            try {
                val response = withTimeout(DAILY_ATTEMPT_TIMEOUT_MS) {
                    dailySuggestionModel.generateContent(prompt)
                }
                val text = response.text?.trim()
                if (!text.isNullOrBlank()) {
                    return@withContext text
                }
                throw IllegalStateException("Gemini returned an empty daily suggestion.")
            } catch (e: TimeoutCancellationException) {
                lastError = IllegalStateException(
                    "Could not reach Gemini in time. Check your connection and tap Retry.",
                    e
                )
                Log.w(TAG, "Daily suggestion attempt $attempt timed out", e)
                if (attempt == 1) delay(1000L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate daily suggestion (attempt $attempt)", e)
                lastError = e
                break
            }
        }
        throw lastError ?: IllegalStateException("Unable to fetch daily suggestion.")
    }

    suspend fun generateFollowUpSuggestion(
        contactFirstName: String,
        relationship: String,
        noteText: String,
        preferredLanguage: String
    ): SmartFollowUpSuggestion = withContext(Dispatchers.IO) {
        val safeName = contactFirstName.trim().substringBefore(" ").ifBlank { "them" }
        val prompt = buildString {
            appendLine("A user just logged a conversation with $safeName ($relationship) and wrote this note:")
            appendLine("\"${noteText.take(300)}\"")
            appendLine("Create a thoughtful follow-up reminder question, recommended days from today (1-21), and a warm sample follow-up message.")
            appendLine("Language: $preferredLanguage")
        }

        try {
            val response = withTimeout(TIMEOUT_MS) {
                followUpModel.generateContent(prompt)
            }
            val json = extractJsonObject(
                response.text ?: throw IllegalStateException("Empty follow-up response")
            )
            val promptQuestion = json.optString("promptQuestion", "").trim()
                .ifBlank { "Would you like to check back in with $safeName in a few days?" }
            val suggestedMessage = json.optString("suggestedMessage", "").trim()
                .ifBlank { "Hi $safeName, just wanted to follow up on our last chat!" }
            SmartFollowUpSuggestion(
                promptQuestion = promptQuestion,
                suggestedDaysFromNow = json.optInt("suggestedDaysFromNow", 5).coerceIn(1, 21),
                suggestedMessage = suggestedMessage
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Follow-up suggestion timed out", e)
            throw IllegalStateException("Follow-up suggestion timed out.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate follow-up suggestion", e)
            throw e
        }
    }

    private fun extractJsonObject(raw: String): JSONObject {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val jsonCandidate = if (start >= 0 && end > start) {
            cleaned.substring(start, end + 1)
        } else {
            cleaned
        }
        return JSONObject(jsonCandidate)
    }
}
