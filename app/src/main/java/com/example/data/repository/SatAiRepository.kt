package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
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

    private val balancedModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SatAiMode.SMART.modelName,
            systemInstruction = systemPromptContent
        )
    }

    private val balancedGroundedModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SatAiMode.SMART.modelName,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = systemPromptContent
        )
    }

    private val fastModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SatAiMode.FAST.modelName,
            systemInstruction = systemPromptContent
        )
    }

    private val fastGroundedModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SatAiMode.FAST.modelName,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = systemPromptContent
        )
    }

    private val reasoningModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SatAiMode.REASONING.modelName,
            systemInstruction = systemPromptContent
        )
    }

    private val reasoningGroundedModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SatAiMode.REASONING.modelName,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = systemPromptContent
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

        withTimeout(AI_TIMEOUT_MS) {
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
            val unaryResponse = withTimeout(AI_TIMEOUT_MS) {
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

    private fun isAppCheckOrNetworkFailure(error: Throwable): Boolean {
        val msg = error.localizedMessage.orEmpty()
        return msg.contains("App Check", ignoreCase = true) ||
            msg.contains("attestation", ignoreCase = true) ||
            msg.contains("403") ||
            msg.contains("Unable to resolve host", ignoreCase = true) ||
            msg.contains("Failed to connect", ignoreCase = true) ||
            msg.contains("network", ignoreCase = true)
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

            // Build an ordered list of model candidates so grounding tool or Blaze-only model
            // incompatibilities recover automatically to the standard non-billed model.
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
            }.distinct()

            var lastError: Exception? = null
            var succeededResult: SatAiStreamResult? = null

            for ((attemptMode, attemptGrounding) in attempts) {
                try {
                    val model = resolveModel(attemptMode, attemptGrounding)
                    succeededResult = executeInference(
                        model = model,
                        sdkHistory = sdkHistory,
                        promptContent = promptContent,
                        onPartialText = onPartialText
                    )
                    break
                } catch (e: TimeoutCancellationException) {
                    throw e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(
                        TAG,
                        "AI attempt failed (mode=${attemptMode.modelName}, grounding=$attemptGrounding): ${e.localizedMessage}"
                    )
                    if (isAppCheckOrNetworkFailure(e)) {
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
            Log.e(TAG, "SAT Limited AI request timed out after ${AI_TIMEOUT_MS}ms", e)
            Result.failure(
                IllegalStateException("SAT Limited AI timed out after 60 seconds. Please try again.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "SAT Limited AI inference failed", e)
            val rawMessage = e.localizedMessage.orEmpty()
            val userFriendlyError = when {
                rawMessage.contains("App Check", ignoreCase = true) ||
                    rawMessage.contains("403") -> {
                    IllegalStateException(
                        "App Check verification failed ($rawMessage). Make sure Google Play Services is enabled and retry."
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
        const val AI_TIMEOUT_MS = 60_000L
    }
}
