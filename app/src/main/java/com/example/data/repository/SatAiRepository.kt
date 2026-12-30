package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.ui.theme.ChatWallpaperPattern
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class SatAiMode(
    val id: String,
    val label: String,
    val modelName: String,
    val description: String
) {
    SMART(
        id = "smart",
        label = "Smart",
        modelName = "gemini-4-hydrogen",
        description = "Balanced intelligence & live Google Search grounding"
    ),
    FAST(
        id = "fast",
        label = "Fast",
        modelName = "gemini-3.5-flash-lite",
        description = "Ultra-low-latency answers"
    ),
    REASONING(
        id = "reasoning",
        label = "Reasoning",
        modelName = "gemini-4-argon",
        description = "Deep multi-step technical & analytical reasoning"
    )
}

data class GroundingSource(
    val title: String,
    val uri: String,
    val domain: String? = null
)

data class SatAiMessage(
    val id: String,
    val role: String, // "user" or "model"
    val text: String,
    val modelLabel: String = "",
    val webSearchQueries: List<String> = emptyList(),
    val groundingSources: List<GroundingSource> = emptyList(),
    val attachmentPreviewUri: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface SatAiUiState {
    data object Idle : SatAiUiState
    data object Loading : SatAiUiState
    data class Streaming(val partialText: String) : SatAiUiState
    data object Success : SatAiUiState
    data class Error(val message: String) : SatAiUiState
}

data class SatAiStreamResult(
    val fullText: String,
    val webSearchQueries: List<String>,
    val groundingSources: List<GroundingSource>
)

data class AiGeneratedChatTheme(
    val name: String,
    val backgroundStartHex: Long,
    val backgroundEndHex: Long,
    val outgoingBubbleHex: Long,
    val incomingBubbleHex: Long,
    val pattern: ChatWallpaperPattern,
    val summary: String
)

data class MessageTranslationResult(
    val detectedLanguage: String,
    val translatedText: String
)

internal fun parseTranslationResultJson(rawJson: String): MessageTranslationResult {
    val json = JSONObject(rawJson.trim())
    val detected = json.optString("detectedLanguage", "Auto").trim().ifBlank { "Auto" }
    val translated = json.optString("translatedText", "").trim()
    if (translated.isBlank()) {
        throw IllegalStateException("Translation returned empty text.")
    }
    return MessageTranslationResult(
        detectedLanguage = detected,
        translatedText = translated
    )
}

data class ChatSummaryResult(
    val headline: String,
    val bulletPoints: List<String>,
    val actionItems: List<String> = emptyList()
)

internal fun parseChatSummaryJson(rawJson: String): ChatSummaryResult {
    val json = JSONObject(rawJson.trim())
    val headline = json.optString("headline", "").trim().ifBlank { "Conversation Summary" }
    val bulletsArr = json.optJSONArray("bulletPoints")
    val bullets = buildList {
        if (bulletsArr != null) {
            for (i in 0 until bulletsArr.length()) {
                val item = bulletsArr.optString(i, "").trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }
    val actionsArr = json.optJSONArray("actionItems")
    val actions = buildList {
        if (actionsArr != null) {
            for (i in 0 until actionsArr.length()) {
                val item = actionsArr.optString(i, "").trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }
    if (bullets.isEmpty() && actions.isEmpty()) {
        throw IllegalStateException("Summary returned no key points.")
    }
    return ChatSummaryResult(
        headline = headline,
        bulletPoints = bullets,
        actionItems = actions
    )
}

internal fun parseSmartRepliesJson(rawJson: String): List<String> {
    val json = JSONObject(rawJson.trim())
    val arr = json.optJSONArray("replies") ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val reply = arr.optString(i, "").trim()
            if (reply.isNotBlank() && reply.length <= 60) add(reply)
        }
    }.distinct().take(3)
}

open class SatAiRepository {

    private val systemPromptContent: Content by lazy {
        content {
            text(
                "You are SAT Limited AI, the helpful enterprise and productivity assistant built into SAT Messenger for SAT Limited personnel. " +
                    "Provide clear, accurate, concise, and well-structured answers tailored to engineering, operations, team communication, planning, and general knowledge. " +
                    "When Google Search results are used, synthesize facts accurately and stay truthful."
            )
        }
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        webGroundingEnabled: Boolean
    ): GenerativeModel {
        val config = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return if (webGroundingEnabled) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                tools = listOf(Tool.googleSearch()),
                generationConfig = config,
                systemInstruction = systemPromptContent
            )
        } else {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = config,
                systemInstruction = systemPromptContent
            )
        }
    }

    private val balancedModel: GenerativeModel by lazy {
        buildModel(SatAiMode.SMART.modelName, ThinkingLevel.LOW, webGroundingEnabled = false)
    }

    private val balancedGroundedModel: GenerativeModel by lazy {
        buildModel(SatAiMode.SMART.modelName, ThinkingLevel.LOW, webGroundingEnabled = true)
    }

    private val fastModel: GenerativeModel by lazy {
        buildModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL, webGroundingEnabled = false)
    }

    private val fastGroundedModel: GenerativeModel by lazy {
        buildModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL, webGroundingEnabled = true)
    }

    private val reasoningModel: GenerativeModel by lazy {
        buildModel(SatAiMode.REASONING.modelName, ThinkingLevel.LOW, webGroundingEnabled = false)
    }

    private val reasoningGroundedModel: GenerativeModel by lazy {
        buildModel(SatAiMode.REASONING.modelName, ThinkingLevel.LOW, webGroundingEnabled = true)
    }

    private val chatThemeSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "name" to Schema.string(description = "Short 2-3 word theme title"),
                "backgroundStartHex" to Schema.string(description = "6-digit hex color like #1B365D for top background gradient"),
                "backgroundEndHex" to Schema.string(description = "6-digit hex color like #3B6E8C for bottom background gradient"),
                "outgoingBubbleHex" to Schema.string(description = "6-digit hex color like #0B5CFF with clear contrast against background"),
                "incomingBubbleHex" to Schema.string(description = "6-digit hex color like #FFFFFF or #1C273A with high legibility"),
                "pattern" to Schema.enumeration(
                    values = ChatWallpaperPattern.entries.map { it.storageKey },
                    description = "Subtle wallpaper artwork pattern"
                ),
                "summary" to Schema.string(description = "Short 1-sentence visual description of the theme")
            )
        )
    }

    private val chatThemeSystemInstruction: Content by lazy {
        content {
            text(
                "You are a mobile UI color-system designer creating readable, cohesive chat themes for SAT Messenger. " +
                    "Return valid JSON matching the schema with distinct #RRGGBB hex colors for background gradient and message bubbles."
            )
        }
    }

    private fun buildThemeModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = chatThemeSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = chatThemeSystemInstruction
        )
    }

    private val primaryThemeModel: GenerativeModel by lazy {
        buildThemeModel(THEME_PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackThemeModel: GenerativeModel by lazy {
        buildThemeModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL)
    }

    private val translationSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "detectedLanguage" to Schema.string(description = "Detected source language name in English, e.g. Spanish, French, Shona"),
                "translatedText" to Schema.string(description = "Natural, accurate translation into the requested target language preserving tone, emojis, and formatting")
            )
        )
    }

    private val translationSystemInstruction: Content by lazy {
        content {
            text(
                "You are a precise multilingual translator for SAT Messenger. " +
                    "Detect the source language and translate messages accurately into the target language while preserving emojis, tone, names, technical terms, and line breaks. " +
                    "Return valid JSON matching the schema with no commentary."
            )
        }
    }

    private fun buildTranslationModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = translationSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = translationSystemInstruction
        )
    }

    private val primaryTranslationModel: GenerativeModel by lazy {
        buildTranslationModel(THEME_PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTranslationModel: GenerativeModel by lazy {
        buildTranslationModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL)
    }

    private val chatSummarySchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "headline" to Schema.string(description = "One concise sentence summarizing the conversation"),
                "bulletPoints" to Schema.array(
                    items = Schema.string(description = "Short bullet summarizing a key point or decision")
                ),
                "actionItems" to Schema.array(
                    items = Schema.string(description = "Optional concrete follow-up or task mentioned")
                )
            )
        )
    }

    private fun buildSummaryModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = chatSummarySchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = content {
                text(
                    "You summarize SAT Messenger chats concisely and accurately. " +
                        "Produce a crisp headline, 2 to 5 bullet points, and any action items mentioned. " +
                        "Return valid JSON matching the schema."
                )
            }
        )
    }

    private val primarySummaryModel: GenerativeModel by lazy {
        buildSummaryModel(THEME_PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackSummaryModel: GenerativeModel by lazy {
        buildSummaryModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL)
    }

    private val smartRepliesSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "replies" to Schema.array(
                    items = Schema.string(description = "Short, natural reply under 7 words matching the tone")
                )
            )
        )
    }

    private fun buildSmartRepliesModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = smartRepliesSchema
            maxOutputTokens = 1024
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = content {
                text(
                    "Generate 3 short, natural, distinct suggested replies (under 7 words each) to the latest incoming message. " +
                        "Match the language of the latest message. Return valid JSON matching the schema."
                )
            }
        )
    }

    private val primarySmartRepliesModel: GenerativeModel by lazy {
        buildSmartRepliesModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL)
    }

    private val fallbackSmartRepliesModel: GenerativeModel by lazy {
        buildSmartRepliesModel(THEME_PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private fun buildTranscriptModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val config = generationConfig {
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = content {
                text(
                    "Transcribe the spoken words from this voice message accurately in the language spoken. " +
                        "Return only the plain transcript text with proper punctuation, no commentary or labels."
                )
            }
        )
    }

    private val primaryTranscriptModel: GenerativeModel by lazy {
        buildTranscriptModel(THEME_PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTranscriptModel: GenerativeModel by lazy {
        buildTranscriptModel(SatAiMode.FAST.modelName, ThinkingLevel.MINIMAL)
    }

    private val wallpaperImageModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = WALLPAPER_IMAGE_MODEL,
            generationConfig = config
        )
    }

    private fun resolveModel(mode: SatAiMode, webGroundingEnabled: Boolean): GenerativeModel {
        return when (mode) {
            SatAiMode.SMART -> if (webGroundingEnabled) balancedGroundedModel else balancedModel
            SatAiMode.FAST -> if (webGroundingEnabled) fastGroundedModel else fastModel
            SatAiMode.REASONING -> if (webGroundingEnabled) reasoningGroundedModel else reasoningModel
        }
    }

    internal fun sanitizeHistoryForChat(historyMessages: List<SatAiMessage>): List<Content> {
        // Gemini startChat requires strictly alternating user -> model pairs ending with model.
        val cleaned = mutableListOf<SatAiMessage>()
        for (msg in historyMessages) {
            val trimmedText = msg.text.trim()
            if (trimmedText.isBlank()) continue
            val normalizedRole = if (msg.role == "user") "user" else "model"
            if (cleaned.isEmpty()) {
                if (normalizedRole == "user") {
                    cleaned.add(msg.copy(role = "user", text = trimmedText))
                }
            } else {
                val prevRole = cleaned.last().role
                if (prevRole == normalizedRole) {
                    // Replace consecutive same-role entries (e.g. failed unpaired user message)
                    cleaned[cleaned.lastIndex] = msg.copy(role = normalizedRole, text = trimmedText)
                } else {
                    cleaned.add(msg.copy(role = normalizedRole, text = trimmedText))
                }
            }
        }
        // History before a new user turn must end with a "model" turn.
        if (cleaned.lastOrNull()?.role == "user") {
            cleaned.removeAt(cleaned.lastIndex)
        }
        return cleaned.map { msg ->
            content(role = msg.role) {
                text(msg.text)
            }
        }
    }

    private suspend fun executeInference(
        model: GenerativeModel,
        sdkHistory: List<Content>,
        promptContent: Content,
        timeoutMs: Long,
        onPartialText: (String) -> Unit
    ): SatAiStreamResult {
        val accumulated = StringBuilder()
        val collectedQueries = linkedSetOf<String>()
        val collectedSources = linkedMapOf<String, GroundingSource>()

        val stream = if (sdkHistory.isEmpty()) {
            model.generateContentStream(promptContent)
        } else {
            model.startChat(history = sdkHistory).sendMessageStream(promptContent)
        }

        withTimeout(timeoutMs) {
            stream.collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    onPartialText(accumulated.toString())
                }

                val grounding = chunk.candidates.firstOrNull()?.groundingMetadata
                if (grounding != null) {
                    grounding.webSearchQueries.forEach { query ->
                        if (query.isNotBlank()) collectedQueries.add(query)
                    }
                    grounding.groundingChunks.forEach { gChunk ->
                        val web = gChunk.web
                        val uri = web?.uri.orEmpty()
                        if (uri.isNotBlank()) {
                            val title = web?.title?.takeIf { it.isNotBlank() }
                                ?: web?.domain?.takeIf { it.isNotBlank() }
                                ?: uri
                            collectedSources[uri] = GroundingSource(
                                title = title,
                                uri = uri,
                                domain = web?.domain
                            )
                        }
                    }
                }
            }
        }

        if (accumulated.isBlank()) {
            // Fallback to unary call in case the stream completed without emitting text deltas
            val unaryResponse = withTimeout(timeoutMs) {
                if (sdkHistory.isEmpty()) {
                    model.generateContent(promptContent)
                } else {
                    model.startChat(history = sdkHistory).sendMessage(promptContent)
                }
            }
            val unaryText = unaryResponse.text.orEmpty()
            if (unaryText.isNotBlank()) {
                accumulated.append(unaryText)
                onPartialText(unaryText)
            }
            val grounding = unaryResponse.candidates.firstOrNull()?.groundingMetadata
            if (grounding != null) {
                grounding.webSearchQueries.forEach { query ->
                    if (query.isNotBlank()) collectedQueries.add(query)
                }
                grounding.groundingChunks.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri.orEmpty()
                    if (uri.isNotBlank()) {
                        val title = web?.title?.takeIf { it.isNotBlank() }
                            ?: web?.domain?.takeIf { it.isNotBlank() }
                            ?: uri
                        collectedSources[uri] = GroundingSource(
                            title = title,
                            uri = uri,
                            domain = web?.domain
                        )
                    }
                }
            }
        }

        val finalText = accumulated.toString().trim()
        if (finalText.isBlank()) {
            throw IllegalStateException("SAT Limited AI returned an empty response.")
        }

        return SatAiStreamResult(
            fullText = finalText,
            webSearchQueries = collectedQueries.toList(),
            groundingSources = collectedSources.values.toList()
        )
    }

    private fun isAppCheckFailure(error: Throwable): Boolean {
        val msg = error.localizedMessage.orEmpty()
        return msg.contains("App Check", ignoreCase = true) ||
            msg.contains("AppCheck", ignoreCase = true) ||
            msg.contains("attestation", ignoreCase = true) ||
            msg.contains("token is invalid", ignoreCase = true) ||
            NON_FAILOVER_HTTP_REGEX.containsMatchIn(msg) && msg.contains("403")
    }

    private fun isNetworkFailure(error: Throwable): Boolean {
        val msg = error.localizedMessage.orEmpty()
        return msg.contains("Unable to resolve host", ignoreCase = true) ||
            msg.contains("Failed to connect", ignoreCase = true) ||
            msg.contains("network", ignoreCase = true)
    }

    private fun isNonTransientFailure(error: Throwable): Boolean {
        val msg = error.localizedMessage.orEmpty()
        if (isAppCheckFailure(error) || isNetworkFailure(error)) return true
        return error !is TimeoutCancellationException &&
            error !is RequestTimeoutException &&
            error !is QuotaExceededException &&
            NON_FAILOVER_HTTP_REGEX.containsMatchIn(msg) &&
            !TRANSIENT_HTTP_REGEX.containsMatchIn(msg)
    }

    open suspend fun sendMessageStreaming(
        historyMessages: List<SatAiMessage>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        mode: SatAiMode = SatAiMode.SMART,
        webGroundingEnabled: Boolean = true,
        onPartialText: (String) -> Unit
    ): Result<SatAiStreamResult> {
        return try {
            val sdkHistory = sanitizeHistoryForChat(historyMessages)
            val promptContent = content("user") {
                attachedImage?.let { image(it) }
                text(userPrompt.ifBlank { "Please analyze the attached image." })
            }

            // Build ordered model failover candidates for transient timeouts, 429/503/504, or
            // grounding/Blaze incompatibilities. App Check / HTTP 403 / 400 errors surface directly.
            val attempts = buildList {
                add(mode to webGroundingEnabled)
                if (webGroundingEnabled) {
                    add(mode to false)
                }
                if (mode == SatAiMode.REASONING) {
                    add(SatAiMode.SMART to webGroundingEnabled)
                    if (webGroundingEnabled) {
                        add(SatAiMode.SMART to false)
                    }
                }
                if (mode != SatAiMode.FAST) {
                    add(SatAiMode.FAST to false)
                }
            }.distinct()

            var lastError: Exception? = null
            var succeededResult: SatAiStreamResult? = null

            for ((index, candidate) in attempts.withIndex()) {
                val (attemptMode, attemptGrounding) = candidate
                val timeoutMs = if (index == 0) PRIMARY_TIMEOUT_MS else FALLBACK_TIMEOUT_MS
                try {
                    val model = resolveModel(attemptMode, attemptGrounding)
                    succeededResult = executeInference(
                        model = model,
                        sdkHistory = sdkHistory,
                        promptContent = promptContent,
                        timeoutMs = timeoutMs,
                        onPartialText = onPartialText
                    )
                    break
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    Log.w(TAG, "AI attempt timed out after ${timeoutMs}ms (mode=${attemptMode.modelName}, grounding=$attemptGrounding)")
                    if (index == attempts.lastIndex) throw e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(
                        TAG,
                        "AI attempt failed (mode=${attemptMode.modelName}, grounding=$attemptGrounding): ${e.localizedMessage}"
                    )
                    if (isNonTransientFailure(e) && !attemptGrounding && attemptMode != SatAiMode.REASONING) {
                        throw e
                    }
                    if (isAppCheckFailure(e) || isNetworkFailure(e)) {
                        throw e
                    }
                }
            }

            if (succeededResult != null) {
                Result.success(succeededResult)
            } else {
                throw (lastError ?: IllegalStateException("SAT Limited AI could not complete the request."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "SAT Limited AI request timed out after fallback attempts", e)
            Result.failure(
                IllegalStateException("SAT Limited AI timed out. Please try again.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "SAT Limited AI inference failed", e)
            Result.failure(mapAiException(e))
        }
    }

    open suspend fun generateChatThemePalette(prompt: String): Result<AiGeneratedChatTheme> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a theme style or mood prompt."))
        }
        return try {
            val userInstruction = "Design a cohesive mobile chat theme for this aesthetic: \"$cleanPrompt\". " +
                "Ensure outgoing and incoming message bubbles remain crisp and readable over the gradient background."

            val attempts = listOf(
                primaryThemeModel to PRIMARY_TIMEOUT_MS,
                fallbackThemeModel to FALLBACK_TIMEOUT_MS
            )

            var lastError: Exception? = null
            var rawJson: String? = null

            for ((index, candidate) in attempts.withIndex()) {
                val (model, timeoutMs) = candidate
                try {
                    rawJson = withTimeout(timeoutMs) {
                        val buffer = StringBuilder()
                        model.generateContentStream(userInstruction).collect { chunk ->
                            buffer.append(chunk.text.orEmpty())
                        }
                        if (buffer.isBlank()) {
                            model.generateContent(userInstruction).text.orEmpty()
                        } else {
                            buffer.toString()
                        }
                    }
                    if (!rawJson.isNullOrBlank()) break
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    Log.w(TAG, "AI theme palette attempt ${index + 1} timed out after ${timeoutMs}ms")
                    if (index == attempts.lastIndex) throw e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "AI theme palette attempt ${index + 1} failed: ${e.localizedMessage}")
                    if (isNonTransientFailure(e) || index == attempts.lastIndex) {
                        throw e
                    }
                }
            }

            val jsonText = rawJson?.trim().orEmpty()
            if (jsonText.isBlank()) {
                throw (lastError ?: IllegalStateException("SAT AI returned an empty theme response."))
            }

            val json = JSONObject(jsonText)
            val themeName = json.optString("name", "AI Theme").trim().ifBlank { "AI Theme" }
            val startHex = parseHexColorToArgbLong(json.optString("backgroundStartHex"), 0xFF1A2A4AL)
            val endHex = parseHexColorToArgbLong(json.optString("backgroundEndHex"), 0xFF2B4C7EL)
            val outgoingHex = parseHexColorToArgbLong(json.optString("outgoingBubbleHex"), 0xFF0B5CFFL)
            val incomingHex = parseHexColorToArgbLong(json.optString("incomingBubbleHex"), 0xFFF8FAFFL)
            val pattern = ChatWallpaperPattern.fromStorageKey(json.optString("pattern"))
            val summary = json.optString("summary", "Custom AI chat theme").trim()
                .ifBlank { "Custom AI chat theme" }

            Result.success(
                AiGeneratedChatTheme(
                    name = themeName,
                    backgroundStartHex = startHex,
                    backgroundEndHex = endHex,
                    outgoingBubbleHex = outgoingHex,
                    incomingBubbleHex = incomingHex,
                    pattern = pattern,
                    summary = summary
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chat theme generation timed out", e)
            Result.failure(IllegalStateException("AI theme generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI chat theme generation failed", e)
            Result.failure(mapAiException(e))
        }
    }

    open suspend fun generateChatWallpaperBitmap(prompt: String): Result<Bitmap> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a prompt to generate wallpaper art."))
        }
        return try {
            val wallpaperPrompt = "Clean atmospheric mobile chat background illustration: $cleanPrompt. " +
                "No text, no words, no watermarks, balanced negative space and gentle contrast suitable behind chat bubbles."
            val bitmap = withTimeout(WALLPAPER_TIMEOUT_MS) {
                val response = wallpaperImageModel.generateContent(wallpaperPrompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("AI did not return a wallpaper image. Please retry."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI wallpaper generation timed out", e)
            Result.failure(IllegalStateException("AI wallpaper generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI wallpaper generation failed", e)
            Result.failure(mapAiException(e))
        }
    }

    open suspend fun translateMessageText(
        text: String,
        targetLanguageName: String,
        sourceLanguageName: String? = null
    ): Result<MessageTranslationResult> {
        val cleanText = text.trim()
        val cleanTarget = targetLanguageName.trim()
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter text to translate."))
        }
        if (cleanTarget.isBlank()) {
            return Result.failure(IllegalArgumentException("Select a target language."))
        }
        return try {
            val sourceHint = if (!sourceLanguageName.isNullOrBlank()) {
                "Source language hint: $sourceLanguageName. "
            } else {
                ""
            }
            val prompt = "${sourceHint}Translate the following message into $cleanTarget:\n\n$cleanText"

            val attempts = listOf(
                primaryTranslationModel to PRIMARY_TIMEOUT_MS,
                fallbackTranslationModel to FALLBACK_TIMEOUT_MS
            )

            var lastError: Exception? = null
            var rawJson: String? = null

            for ((index, candidate) in attempts.withIndex()) {
                val (model, timeoutMs) = candidate
                try {
                    rawJson = withTimeout(timeoutMs) {
                        val buffer = StringBuilder()
                        model.generateContentStream(prompt).collect { chunk ->
                            buffer.append(chunk.text.orEmpty())
                        }
                        if (buffer.isBlank()) {
                            model.generateContent(prompt).text.orEmpty()
                        } else {
                            buffer.toString()
                        }
                    }
                    if (!rawJson.isNullOrBlank()) break
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    Log.w(TAG, "Translation attempt ${index + 1} timed out after ${timeoutMs}ms")
                    if (index == attempts.lastIndex) throw e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "Translation attempt ${index + 1} failed: ${e.localizedMessage}")
                    if (isNonTransientFailure(e) || index == attempts.lastIndex) {
                        throw e
                    }
                }
            }

            val jsonText = rawJson?.trim().orEmpty()
            if (jsonText.isBlank()) {
                throw (lastError ?: IllegalStateException("Translation returned an empty response."))
            }
            Result.success(parseTranslationResultJson(jsonText))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(IllegalStateException("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Message translation failed", e)
            Result.failure(mapAiException(e))
        }
    }

    suspend fun summarizeChatMessages(
        chatTitle: String,
        transcriptLines: List<String>,
        unreadOnly: Boolean
    ): Result<ChatSummaryResult> {
        val cleaned = transcriptLines.map { it.trim() }.filter { it.isNotBlank() }.takeLast(45)
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("No messages available to summarize."))
        }
        val scopeLabel = if (unreadOnly) "unread messages" else "recent messages"
        val prompt = buildString {
            appendLine("Summarize these $scopeLabel from \"$chatTitle\":")
            cleaned.forEach { appendLine(it) }
        }
        val attempts = listOf(
            primarySummaryModel to PRIMARY_TIMEOUT_MS,
            fallbackSummaryModel to FALLBACK_TIMEOUT_MS
        )
        return try {
            var rawJson: String? = null
            var lastError: Exception? = null
            for ((index, attempt) in attempts.withIndex()) {
                val (model, timeoutMs) = attempt
                try {
                    val buf = StringBuilder()
                    withTimeout(timeoutMs) {
                        model.generateContentStream(content { text(prompt) }).collect { chunk ->
                            buf.append(chunk.text.orEmpty())
                        }
                    }
                    if (buf.isNotBlank()) {
                        rawJson = buf.toString()
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "Summary attempt ${index + 1} failed: ${e.localizedMessage}")
                    if (isNonTransientFailure(e) || index == attempts.lastIndex) throw e
                }
            }
            val finalJson = rawJson?.trim().orEmpty()
            if (finalJson.isBlank()) throw (lastError ?: IllegalStateException("Empty summary response."))
            Result.success(parseChatSummaryJson(finalJson))
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Summary timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat summary failed", e)
            Result.failure(mapAiException(e))
        }
    }

    suspend fun generateSmartReplies(
        recentContextLines: List<String>
    ): Result<List<String>> {
        val cleaned = recentContextLines.map { it.trim() }.filter { it.isNotBlank() }.takeLast(8)
        if (cleaned.isEmpty()) return Result.success(emptyList())
        val prompt = buildString {
            appendLine("Recent conversation:")
            cleaned.forEach { appendLine(it) }
            appendLine("Suggest 3 short replies to send next.")
        }
        val attempts = listOf(
            primarySmartRepliesModel to 12_000L,
            fallbackSmartRepliesModel to 18_000L
        )
        return try {
            var rawJson: String? = null
            for ((index, attempt) in attempts.withIndex()) {
                val (model, timeoutMs) = attempt
                try {
                    val buf = StringBuilder()
                    withTimeout(timeoutMs) {
                        model.generateContentStream(content { text(prompt) }).collect { chunk ->
                            buf.append(chunk.text.orEmpty())
                        }
                    }
                    if (buf.isNotBlank()) {
                        rawJson = buf.toString()
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Smart reply attempt ${index + 1} failed: ${e.localizedMessage}")
                    if (isNonTransientFailure(e) || index == attempts.lastIndex) throw e
                }
            }
            val finalJson = rawJson?.trim().orEmpty()
            if (finalJson.isBlank()) return Result.success(emptyList())
            Result.success(parseSmartRepliesJson(finalJson))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart reply generation failed", e)
            Result.failure(mapAiException(e))
        }
    }

    suspend fun transcribeAudioMessage(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4"
    ): Result<String> {
        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Voice message audio is empty."))
        }
        if (audioBytes.size > 18 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Voice message is too large to transcribe."))
        }
        val safeMime = mimeType.substringBefore(';').trim().ifBlank { "audio/mp4" }
        val requestContent = content {
            inlineData(audioBytes, safeMime)
            text("Transcribe the speech in this voice message.")
        }
        val attempts = listOf(
            primaryTranscriptModel to PRIMARY_TIMEOUT_MS,
            fallbackTranscriptModel to FALLBACK_TIMEOUT_MS
        )
        return try {
            var transcript: String? = null
            var lastError: Exception? = null
            for ((index, attempt) in attempts.withIndex()) {
                val (model, timeoutMs) = attempt
                try {
                    val buf = StringBuilder()
                    withTimeout(timeoutMs) {
                        model.generateContentStream(requestContent).collect { chunk ->
                            buf.append(chunk.text.orEmpty())
                        }
                    }
                    if (buf.isNotBlank()) {
                        transcript = buf.toString().trim()
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "Transcription attempt ${index + 1} failed: ${e.localizedMessage}")
                    if (isNonTransientFailure(e) || index == attempts.lastIndex) throw e
                }
            }
            val finalText = transcript?.trim().orEmpty()
            if (finalText.isBlank()) {
                throw (lastError ?: IllegalStateException("No speech detected in this voice message."))
            }
            Result.success(finalText)
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Transcription timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice transcription failed", e)
            Result.failure(mapAiException(e))
        }
    }

    private fun mapAiException(e: Exception): Throwable {
        val rawMessage = e.localizedMessage.orEmpty()
        return when {
            isAppCheckFailure(e) -> {
                IllegalStateException(
                    "App Check verification failed ($rawMessage). Ensure Google Play Services and automatic Date & Time are enabled, install the latest registered SAT Messenger build, and retry."
                )
            }
            e is QuotaExceededException -> {
                IllegalStateException("AI usage quota reached. Please try again later.")
            }
            rawMessage.contains("Unable to resolve host", ignoreCase = true) ||
                rawMessage.contains("Failed to connect", ignoreCase = true) ||
                rawMessage.contains("network", ignoreCase = true) -> {
                IllegalStateException("Network unavailable. Check your internet connection and try again.")
            }
            else -> e
        }
    }

    private fun parseHexColorToArgbLong(raw: String?, fallback: Long): Long {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return try {
            when (cleaned.length) {
                6 -> 0xFF000000L or cleaned.toLong(16)
                8 -> cleaned.toLong(16) and 0xFFFFFFFFL
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private companion object {
        const val TAG = "SatAiRepository"
        const val THEME_PRIMARY_MODEL = "gemini-4-hydrogen"
        const val WALLPAPER_IMAGE_MODEL = "gemini-nano-banana-2.1"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        const val WALLPAPER_TIMEOUT_MS = 60_000L
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_FAILOVER_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    }
}
