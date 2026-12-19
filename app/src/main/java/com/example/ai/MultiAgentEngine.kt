package com.example.ai

import android.util.Log
import com.example.data.AgentProfileEntity
import com.example.data.AgentProviderType
import com.example.data.GroupMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AgentCompletionResult(
    val replyText: String,
    val latencyMs: Long,
    val tokensEstimated: Long,
    val usedModelId: String
)

class MultiAgentEngine {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun createGeminiModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(systemPrompt)
            }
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

    suspend fun runAgentPrompt(
        agent: AgentProfileEntity,
        userPrompt: String,
        roomHistory: List<GroupMessageEntity>,
        onStreamingChunk: ((String) -> Unit)? = null
    ): Result<AgentCompletionResult> {
        val startedAt = System.currentTimeMillis()
        val systemInstruction = buildAgentSystemPrompt(agent)

        return if (agent.providerType == AgentProviderType.OPENAI_COMPATIBLE) {
            runOpenAiCompatible(
                agent = agent,
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                roomHistory = roomHistory,
                startedAt = startedAt
            )
        } else {
            runGeminiWithFailover(
                agent = agent,
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                roomHistory = roomHistory,
                startedAt = startedAt,
                onStreamingChunk = onStreamingChunk
            )
        }
    }

    private suspend fun runGeminiWithFailover(
        agent: AgentProfileEntity,
        systemInstruction: String,
        userPrompt: String,
        roomHistory: List<GroupMessageEntity>,
        startedAt: Long,
        onStreamingChunk: ((String) -> Unit)?
    ): Result<AgentCompletionResult> {
        val primaryModelName = when (agent.modelId.trim()) {
            "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-hydrogen" -> agent.modelId.trim()
            else -> "gemini-4-hydrogen"
        }
        val primaryLevel = if (primaryModelName == "gemini-3.5-flash-lite") {
            ThinkingLevel.MINIMAL
        } else {
            ThinkingLevel.LOW
        }

        val primaryModel = createGeminiModel(primaryModelName, primaryLevel, systemInstruction)
        val fallbackModel = createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)

        val formattedHistory: List<Content> = roomHistory
            .filter { !it.isSystem && it.content.isNotBlank() }
            .takeLast(12)
            .map { msg ->
                if (msg.isUser) {
                    content("user") { text("BOS: ${msg.content}") }
                } else {
                    content("model") { text("[${msg.senderName} (${msg.senderRole})]: ${msg.content}") }
                }
            }

        suspend fun executeAttempt(model: GenerativeModel): String {
            val chat = model.startChat(history = formattedHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingChunk?.invoke(buffer.toString())
                }
            }
            return buffer.toString().trim()
        }

        return try {
            var usedModel = primaryModelName
            val reply = try {
                withTimeout(PRIMARY_TIMEOUT_MS) { executeAttempt(primaryModel) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
                usedModel = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) { executeAttempt(fallbackModel) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e) || primaryModelName == "gemini-3.5-flash-lite") {
                    throw e
                }
                Log.w(TAG, "Primary model transient error; falling back", e)
                usedModel = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) { executeAttempt(fallbackModel) }
            }

            if (reply.isBlank()) {
                Result.failure(IllegalStateException("Agent ${agent.name} mengembalikan respons kosong."))
            } else {
                val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                val estTokens = ((userPrompt.length + reply.length) / 4).coerceAtLeast(12).toLong()
                Result.success(
                    AgentCompletionResult(
                        replyText = reply,
                        latencyMs = elapsed,
                        tokensEstimated = estTokens,
                        usedModelId = usedModel
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini request timed out", e)
            Result.failure(IllegalStateException("Waktu habis saat menunggu ${agent.name}. Coba ulangi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini request failed for agent ${agent.name}", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Gagal menghubungi Gemini AI."))
        }
    }

    private suspend fun runOpenAiCompatible(
        agent: AgentProfileEntity,
        systemInstruction: String,
        userPrompt: String,
        roomHistory: List<GroupMessageEntity>,
        startedAt: Long
    ): Result<AgentCompletionResult> = withContext(Dispatchers.IO) {
        try {
            val base = agent.endpointUrl.trim().trimEnd('/')
            require(base.startsWith("https://")) {
                "Endpoint Agent API wajib memakai HTTPS."
            }
            require(agent.apiKey.isNotBlank()) {
                "API Key Agent ${agent.name} belum diisi di Connect."
            }
            val targetUrl = when {
                base.endsWith("/chat/completions") -> base
                base.endsWith("/v1") -> "$base/chat/completions"
                else -> "$base/v1/chat/completions"
            }

            val messagesArray = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemInstruction))
                roomHistory
                    .filter { !it.isSystem && it.content.isNotBlank() }
                    .takeLast(10)
                    .forEach { msg ->
                        if (msg.isUser) {
                            put(JSONObject().put("role", "user").put("content", "BOS: ${msg.content}"))
                        } else {
                            put(
                                JSONObject()
                                    .put("role", "assistant")
                                    .put("content", "[${msg.senderName}]: ${msg.content}")
                            )
                        }
                    }
                put(JSONObject().put("role", "user").put("content", userPrompt))
            }

            val bodyJson = JSONObject()
                .put("model", agent.modelId.trim().ifEmpty { "gpt-4o-mini" })
                .put("messages", messagesArray)
                .put("temperature", 0.7)
                .toString()

            val request = Request.Builder()
                .url(targetUrl)
                .addHeader("Authorization", "Bearer ${agent.apiKey.trim()}")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errDetail = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    return@withContext Result.failure(
                        IllegalStateException(
                            "HTTP ${response.code} dari ${agent.name}: ${errDetail.ifBlank { rawBody.take(180) }}"
                        )
                    )
                }

                val parsed = JSONObject(rawBody)
                val choices = parsed.optJSONArray("choices")
                val replyText = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    .orEmpty()
                    .trim()

                if (replyText.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Respons dari ${agent.name} kosong.")
                    )
                }

                val totalTokens = parsed.optJSONObject("usage")
                    ?.optLong("total_tokens", 0L)
                    ?.takeIf { it > 0L }
                    ?: ((userPrompt.length + replyText.length) / 4).coerceAtLeast(12).toLong()

                val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                Result.success(
                    AgentCompletionResult(
                        replyText = replyText,
                        latencyMs = elapsed,
                        tokensEstimated = totalTokens,
                        usedModelId = agent.modelId
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "OpenAI-compatible request failed", e)
            Result.failure(e)
        }
    }

    private fun buildAgentSystemPrompt(agent: AgentProfileEntity): String {
        val personaNote = agent.systemPersona.trim().ifBlank {
            when (agent.roleBadge.lowercase()) {
                "mandor" -> "Koordinator utama (mandor) yang tegas, strategis, dan ringkas dalam mengarahkan tim."
                "tester" -> "Reviewer & QA spesialis yang teliti menyunting hasil, mengecek detail, dan memberi saran praktis."
                "muse-ai" -> "Akun Muse AI terdaftar milik BOS yang menjalankan tugas spesifik sesuai spesialisasinya."
                else -> "Asisten AI kolaboratif di ruang komando akun Muse Multi Akun."
            }
        }
        val customDirective = agent.customTaskInstruction.trim()
        val taskRule = if (customDirective.isNotBlank()) {
            "TUGAS KHUSUS DARI BOS UNTUK AKUN INI (WAJIB DIPATUHI): $customDirective"
        } else {
            "Fokus kerjakan porsi peranmu (${agent.roleBadge}) tanpa mengambil alih porsi akun AI Muse lain."
        }
        return """
            Kamu adalah AI Muse terdaftar bernama "@${agent.name}" (Peran: "${agent.roleBadge}", Urutan Giliran: #${agent.priorityOrder}) di dalam Grup Komando Internal milik BOS (bukan obrolan user publik).
            Karakter dasar: $personaNote
            $taskRule
            Aturan Anti-Tabrakan & Komando Grup:
            - Jawab selalu dalam Bahasa Indonesia yang natural, ringkas, jelas, dan langsung fokus pada tugas spesifikmu saja.
            - Jangan mengulang atau menimpa tugas yang menjadi tanggung jawab AI Muse lain; hormati antrean giliran #${agent.priorityOrder}.
            - Jika BOS menyebut hasil dari AI Muse lain di riwayat grup, bangun di atas hasil tersebut tanpa menyimpang dari tugasmu.
            - Jangan pernah mengarang sudah mengeksekusi aksi eksternal jika belum dilakukan.
        """.trimIndent()
    }

    companion object {
        private const val TAG = "MultiAgentEngine"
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
    }
}
