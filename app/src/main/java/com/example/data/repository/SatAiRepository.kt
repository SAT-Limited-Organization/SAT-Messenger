package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

enum class SatAiMode(
    val id: String,
    val label: String,
    val modelName: String,
    val description: String
) {
    SMART(
        id = "smart",
        label = "Smart",
        modelName = "gemini-3.8-flash",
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

    private fun isNonTransientFailure(error: Throwable): Boolean {
        val msg = error.localizedMessage.orEmpty()
        if (isAppCheckFailure(error)) return true
        if (msg.contains("Unable to resolve host", ignoreCase = true) ||
            msg.contains("Failed to connect", ignoreCase = true) ||
            msg.contains("network", ignoreCase = true)
        ) {
            return true
        }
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
                    if (isNonTransientFailure(e)) {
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
            val rawMessage = e.localizedMessage.orEmpty()
            val userFriendlyError = when {
                isAppCheckFailure(e) -> {
                    IllegalStateException(
                        "App Check verification failed ($rawMessage). Ensure Google Play Services and automatic Date & Time are enabled, install the latest registered SAT Messenger build, and retry."
                    )
                }
                rawMessage.contains("Unable to resolve host", ignoreCase = true) ||
                    rawMessage.contains("Failed to connect", ignoreCase = true) ||
                    rawMessage.contains("network", ignoreCase = true) -> {
                    IllegalStateException(
                        "Network unavailable. Check your internet connection and try again."
                    )
                }
                else -> e
            }
            Result.failure(userFriendlyError)
        }
    }

    private companion object {
        const val TAG = "SatAiRepository"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_FAILOVER_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    }
}
