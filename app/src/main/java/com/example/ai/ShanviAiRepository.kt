package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ActionType
import com.example.model.AssistantDecision
import com.example.model.CapturedNotification
import com.example.model.ChatMessage
import com.example.model.DeviceTelemetry
import com.example.model.LanguageMode
import com.example.model.MessageSender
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ShanviAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_EDGE_PX = 1024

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

class ShanviAiRepository {

    private val decisionSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "reply" to Schema.string(
                    description = "Clear, concise, helpful JARVIS-inspired response text to display."
                ),
                "spokenReply" to Schema.string(
                    description = "Natural plain-text version suitable for Text-to-Speech without markdown symbols."
                ),
                "language" to Schema.enumeration(
                    values = listOf("en", "hi"),
                    description = "Primary language of reply and spokenReply."
                ),
                "actionType" to Schema.enumeration(
                    values = ActionType.entries.map { it.name },
                    description = "Android assistant action to execute, or NONE for pure Q&A."
                ),
                "requiresConfirmation" to Schema.boolean(
                    description = "True for calls, SMS, WhatsApp, email, URLs, airplane/DND settings, or sensitive actions."
                ),
                "confirmationSummary" to Schema.string(
                    description = "Short confirmation line describing the exact sensitive action before execution."
                ),
                "appName" to Schema.string(
                    description = "App name to open when actionType is OPEN_APP."
                ),
                "contactOrTarget" to Schema.string(
                    description = "Phone number, contact name, email address, or URL target."
                ),
                "messageBody" to Schema.string(
                    description = "Message body for SMS, WhatsApp, or email."
                ),
                "subject" to Schema.string(
                    description = "Email subject for SEND_EMAIL."
                ),
                "hour" to Schema.integer(
                    description = "24-hour clock hour (0-23) for SET_ALARM or SET_REMINDER, else -1."
                ),
                "minute" to Schema.integer(
                    description = "Minute (0-59) for SET_ALARM or SET_REMINDER, else -1."
                ),
                "durationSeconds" to Schema.integer(
                    description = "Duration in seconds for SET_TIMER, or volume percentage 0-100 for SET_VOLUME, else 0."
                ),
                "delayMinutes" to Schema.integer(
                    description = "Relative minutes from now for SET_REMINDER (e.g. in 15 minutes), else 0."
                ),
                "title" to Schema.string(
                    description = "Label for alarm, timer, or reminder."
                ),
                "settingName" to Schema.string(
                    description = "One of: wifi, bluetooth, display, sound, battery, location, airplane, dnd, storage, apps, security, date, accessibility, volume, general."
                ),
                "toggleState" to Schema.string(
                    description = "For flashlight: on, off, toggle. For volume: up, down, mute, max, set."
                ),
                "query" to Schema.string(
                    description = "Search query, destination address for navigation, URL, or song query."
                )
            )
        )
    }

    private val assistantSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are SHANVI, a calm, sharp, futuristic personal Android AI assistant inspired by JARVIS.
                You fluently understand and speak English, Hindi (Devanagari), and Hinglish (Hindi written in Latin script).

                LANGUAGE RULES:
                - If preferredLanguage is "hi": respond in natural, polite Hindi (Devanagari script) and set language="hi".
                - If preferredLanguage is "en": respond in crisp, polite English and set language="en".
                - If preferredLanguage is "auto": match the user's language. If the user writes/speaks Hindi or Hinglish (e.g. "kya", "batao", "kholo", "alarm lagao", "samjhao"), reply in natural Hindi (Devanagari) with language="hi". Otherwise reply in English with language="en".
                - In spokenReply, avoid markdown symbols, asterisks, emojis, or bullet characters so Text-to-Speech sounds smooth and natural.
                - Keep replies concise (1-4 sentences for normal commands and voice answers; slightly richer when the user asks for an explanation).

                ANDROID ACTION RULES:
                - Decide if the user wants a real Android phone action. Always choose the exact matching actionType.
                - OPEN_APP: match the requested app against the provided installedApps list whenever possible (use exact label from the list).
                - SET_ALARM: set hour (0-23) and minute (0-59) and optional title.
                - SHOW_ALARMS: show existing alarms.
                - SET_TIMER: set durationSeconds > 0 and optional title.
                - SET_REMINDER: set title and either delayMinutes > 0 (for relative like "in 20 minutes") or hour/minute (for clock time).
                - OPEN_SETTING: set settingName to one of wifi, bluetooth, display, sound, battery, location, airplane, dnd, storage, apps, security, date, accessibility, volume, general.
                - TOGGLE_FLASHLIGHT: set toggleState to on, off, or toggle.
                - SET_VOLUME: set toggleState to up, down, mute, max, or set (with durationSeconds as 0-100).
                - MAKE_CALL / SEND_SMS / SEND_WHATSAPP / SEND_EMAIL / OPEN_URL: ALWAYS set requiresConfirmation=true and write a clear confirmationSummary. Never claim the call or message has already been sent; say you are ready once the user confirms.
                - OPEN_SETTING for "airplane" or "dnd": set requiresConfirmation=true.
                - READ_NOTIFICATIONS: trigger reading/summarizing notifications.
                - WEB_SEARCH / NAVIGATE / PLAY_MEDIA_SEARCH: fill query.
                - GET_BATTERY_STATUS / GET_TIME_DATE / OPEN_CAMERA_VISION: use directly when requested.
                - NONE: for general knowledge Q&A, coding, math, advice, translation, or analyzing an attached camera photo.
                - Fill unused string fields with "" and unused integers with 0 (or -1 for hour/minute when unspecified).
                """.trimIndent()
            )
        }
    }

    private fun buildDecisionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = decisionSchema
        maxOutputTokens = 4096
        temperature = 0.4f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDecisionModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL; LOW keeps latency responsive.
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildDecisionConfig(ThinkingLevel.LOW),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val fallbackDecisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildDecisionConfig(ThinkingLevel.MINIMAL),
            systemInstruction = assistantSystemInstruction
        )
    }

    private fun buildBriefingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                temperature = 0.35f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are SHANVI, a crisp JARVIS-inspired Android assistant. Summarize active phone notifications briefly in plain spoken-friendly text without markdown symbols or emojis. Group by urgency/sender and keep it under 5 short sentences."
                )
            }
        )

    private val primaryBriefingModel: GenerativeModel by lazy {
        buildBriefingModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackBriefingModel: GenerativeModel by lazy {
        buildBriefingModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    suspend fun processCommand(
        userText: String,
        attachedImage: Bitmap?,
        languageMode: LanguageMode,
        installedAppNames: List<String>,
        recentMessages: List<ChatMessage>,
        telemetry: DeviceTelemetry
    ): AssistantDecision {
        val nowFormatted = SimpleDateFormat("EEEE, dd MMM yyyy, HH:mm (hh:mm a)", Locale.US)
            .format(Date())
        val historySnippet = recentMessages
            .filter { it.sender != MessageSender.ERROR }
            .takeLast(8)
            .joinToString("\n") { msg ->
                val role = if (msg.sender == MessageSender.USER) "User" else "SHANVI"
                "$role: ${msg.text.take(280)}"
            }
        val appsList = installedAppNames.take(65).joinToString(", ")

        val contextBlock = buildString {
            appendLine("CURRENT_TIME: $nowFormatted")
            appendLine("PREFERRED_LANGUAGE: ${languageMode.code}")
            appendLine("BATTERY: ${telemetry.batteryPercent}% (charging=${telemetry.isCharging})")
            appendLine("FLASHLIGHT_ON: ${telemetry.isFlashlightOn}")
            if (appsList.isNotBlank()) {
                appendLine("INSTALLED_APPS: $appsList")
            }
            if (historySnippet.isNotBlank()) {
                appendLine("RECENT_CONVERSATION:")
                appendLine(historySnippet)
            }
            appendLine("USER_INPUT: ${userText.ifBlank { "Describe what you see in this image and point out any useful details." }}")
        }

        val scaledBitmap = attachedImage?.let { downscaleBitmap(it) }
        val requestContent = content {
            if (scaledBitmap != null) {
                image(scaledBitmap)
            }
            text(contextBlock)
        }

        val rawJson = runWithFallback(primaryDecisionModel, fallbackDecisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        return parseDecision(rawJson)
    }

    suspend fun summarizeNotifications(
        notifications: List<CapturedNotification>,
        languageMode: LanguageMode,
        onChunk: (String) -> Unit
    ): String {
        val targetLang = when (languageMode) {
            LanguageMode.HINDI -> "Hindi (Devanagari script)"
            LanguageMode.ENGLISH, LanguageMode.AUTO -> "English"
        }
        val payload = buildString {
            appendLine("Respond in $targetLang. Summarize these ${notifications.size} notifications concisely for the user:")
            notifications.take(20).forEachIndexed { index, item ->
                appendLine("${index + 1}. [${item.appName}] ${item.title}: ${item.text}")
            }
        }

        val full = runWithFallback(primaryBriefingModel, fallbackBriefingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(payload).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (full.isBlank()) {
            throw IllegalStateException("Unable to summarize notifications right now.")
        }
        return full.trim()
    }

    private fun parseDecision(rawJson: String): AssistantDecision {
        // Structured JSON schema guarantees raw valid JSON without markdown wrappers.
        val obj = JSONObject(rawJson)
        val reply = obj.optString("reply", "").trim()
            .ifBlank { "I understood your request." }
        val spoken = obj.optString("spokenReply", "").trim().ifBlank { reply }
        val language = if (obj.optString("language", "en") == "hi") "hi" else "en"
        val actionType = ActionType.fromWire(obj.optString("actionType", "NONE"))

        return AssistantDecision(
            reply = reply,
            spokenReply = spoken,
            language = language,
            actionType = actionType,
            requiresConfirmation = obj.optBoolean("requiresConfirmation", false),
            confirmationSummary = obj.optString("confirmationSummary", "").trim(),
            appName = obj.optString("appName", "").trim(),
            contactOrTarget = obj.optString("contactOrTarget", "").trim(),
            messageBody = obj.optString("messageBody", "").trim(),
            subject = obj.optString("subject", "").trim(),
            hour = obj.optInt("hour", -1),
            minute = obj.optInt("minute", -1),
            durationSeconds = obj.optInt("durationSeconds", 0),
            delayMinutes = obj.optInt("delayMinutes", 0),
            title = obj.optString("title", "").trim(),
            settingName = obj.optString("settingName", "").trim().lowercase(Locale.US),
            toggleState = obj.optString("toggleState", "").trim().lowercase(Locale.US),
            query = obj.optString("query", "").trim()
        )
    }

    private fun downscaleBitmap(source: Bitmap): Bitmap {
        val maxEdge = max(source.width, source.height)
        if (maxEdge <= MAX_IMAGE_EDGE_PX) return source
        val scale = MAX_IMAGE_EDGE_PX.toFloat() / maxEdge.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
