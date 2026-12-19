package com.example.tempmail

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

object TempMailApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val random = SecureRandom()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private const val USER_AGENT = "USVault-Android/1.0"

    suspend fun createRandomAccount(
        preferredProvider: TempMailProvider,
        customPrefix: String? = null
    ): Result<TempMailAccount> = withContext(Dispatchers.IO) {
        val candidates = listOf(preferredProvider) +
            TempMailProvider.entries.filter { it != preferredProvider }
        val errors = mutableListOf<String>()

        for (provider in candidates) {
            val result = createAccountOnProvider(provider, customPrefix)
            if (result.isSuccess) return@withContext result
            errors += "${provider.label}: ${result.exceptionOrNull()?.message ?: "gagal"}"
        }

        Result.failure(
            IOException(
                "Gagal membuat email sementara (${errors.joinToString(" | ")}). Periksa koneksi internet Anda."
            )
        )
    }

    private fun createAccountOnProvider(
        provider: TempMailProvider,
        customPrefix: String?
    ): Result<TempMailAccount> {
        return runCatching {
            val domains = fetchDomains(provider)
            if (domains.isEmpty()) {
                throw IOException("Tidak ada domain aktif dari ${provider.label}")
            }
            val domain = domains[random.nextInt(domains.size)]
            val cleanPrefix = customPrefix
                ?.lowercase()
                ?.replace(Regex("[^a-z0-9]"), "")
                ?.take(12)
                .orEmpty()
            val username = if (cleanPrefix.length >= 3) {
                "${cleanPrefix}${randomAlphaNumeric(5)}"
            } else {
                "usv${randomAlphaNumeric(9)}"
            }
            val address = "$username@$domain"
            val password = "Usv!${randomAlphaNumeric(14)}"

            val accountPayload = JSONObject()
                .put("address", address)
                .put("password", password)
                .toString()

            val createResp = executeRequest(
                Request.Builder()
                    .url("${provider.baseUrl}/accounts")
                    .post(accountPayload.toRequestBody(jsonMediaType))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
            )
            if (createResp.code !in 200..299) {
                throw IOException("HTTP ${createResp.code} saat membuat akun")
            }
            val accountId = JSONObject(createResp.body).optString("id")

            val token = requestToken(provider, address, password)
            TempMailAccount(
                id = accountId,
                address = address,
                password = password,
                token = token,
                provider = provider
            )
        }
    }

    suspend fun refreshToken(account: TempMailAccount): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching { requestToken(account.provider, account.address, account.password) }
        }

    private fun requestToken(
        provider: TempMailProvider,
        address: String,
        password: String
    ): String {
        val payload = JSONObject()
            .put("address", address)
            .put("password", password)
            .toString()
        val resp = executeRequest(
            Request.Builder()
                .url("${provider.baseUrl}/token")
                .post(payload.toRequestBody(jsonMediaType))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
        )
        if (resp.code !in 200..299) {
            throw IOException("HTTP ${resp.code} saat login token")
        }
        val token = JSONObject(resp.body).optString("token")
        if (token.isBlank()) throw IOException("Token kosong dari ${provider.label}")
        return token
    }

    suspend fun fetchMessages(account: TempMailAccount): Result<List<TempMailMessage>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = executeRequest(
                    Request.Builder()
                        .url("${account.provider.baseUrl}/messages")
                        .get()
                        .header("Authorization", "Bearer ${account.token}")
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/ld+json, application/json")
                        .build()
                )
                if (resp.code == 401) {
                    throw UnauthorizedException()
                }
                if (resp.code !in 200..299) {
                    throw IOException("HTTP ${resp.code} saat memuat inbox ${account.provider.label}")
                }
                parseMessagesListJson(resp.body)
            }
        }

    suspend fun fetchMessageDetail(
        account: TempMailAccount,
        messageId: String
    ): Result<TempMailMessage> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = executeRequest(
                Request.Builder()
                    .url("${account.provider.baseUrl}/messages/$messageId")
                    .get()
                    .header("Authorization", "Bearer ${account.token}")
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/ld+json, application/json")
                    .build()
            )
            if (resp.code == 401) {
                throw UnauthorizedException()
            }
            if (resp.code !in 200..299) {
                throw IOException("HTTP ${resp.code} saat membuka pesan")
            }
            parseMessageDetailJson(resp.body)
        }
    }

    suspend fun deleteMessage(
        account: TempMailAccount,
        messageId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = executeRequest(
                Request.Builder()
                    .url("${account.provider.baseUrl}/messages/$messageId")
                    .delete()
                    .header("Authorization", "Bearer ${account.token}")
                    .header("User-Agent", USER_AGENT)
                    .build()
            )
            if (resp.code !in 200..299 && resp.code != 404) {
                throw IOException("HTTP ${resp.code} saat menghapus pesan")
            }
        }
    }

    private fun fetchDomains(provider: TempMailProvider): List<String> {
        val resp = executeRequest(
            Request.Builder()
                .url("${provider.baseUrl}/domains")
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/ld+json, application/json")
                .build()
        )
        if (resp.code !in 200..299) {
            throw IOException("HTTP ${resp.code} saat ambil domain")
        }
        return parseDomainsJson(resp.body)
    }

    internal fun parseDomainsJson(raw: String): List<String> {
        val trimmed = raw.trim()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("hydra:member") ?: obj.optJSONArray("member")
            }
            else -> null
        } ?: return emptyList()

        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val isActive = item.optBoolean("isActive", true)
            val isPrivate = item.optBoolean("isPrivate", false)
            val domain = item.optString("domain").trim()
            if (isActive && !isPrivate && domain.contains(".")) {
                result += domain
            }
        }
        return result
    }

    internal fun parseMessagesListJson(raw: String): List<TempMailMessage> {
        val trimmed = raw.trim()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("hydra:member") ?: obj.optJSONArray("member")
            }
            else -> null
        } ?: return emptyList()

        val out = mutableListOf<TempMailMessage>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            out += parseMessageObject(obj)
        }
        return out
    }

    internal fun parseMessageDetailJson(raw: String): TempMailMessage =
        parseMessageObject(JSONObject(raw))

    private fun parseMessageObject(obj: JSONObject): TempMailMessage {
        val id = obj.optString("id")
        val fromObj = obj.optJSONObject("from")
        val fromName = fromObj?.optString("name").orEmpty().trim()
        val fromAddress = fromObj?.optString("address").orEmpty().trim()
        val subject = obj.optString("subject").trim().ifBlank { "(Tanpa Subjek)" }
        val intro = obj.optString("intro").trim()
        val seen = obj.optBoolean("seen", false)
        val createdAt = obj.optString("createdAt")

        val plainText = obj.optString("text").trim()
        val htmlArray = obj.optJSONArray("html")
        val htmlJoined = buildString {
            if (htmlArray != null) {
                for (i in 0 until htmlArray.length()) {
                    append(htmlArray.optString(i))
                    append('\n')
                }
            } else {
                append(obj.optString("html"))
            }
        }
        val cleanBody = when {
            plainText.isNotBlank() -> plainText
            htmlJoined.isNotBlank() -> stripHtml(htmlJoined)
            else -> intro
        }.trim()

        val otp = extractOtpCode(subject, cleanBody.ifBlank { intro })
        return TempMailMessage(
            id = id,
            fromName = fromName.ifBlank { fromAddress.substringBefore("@") },
            fromAddress = fromAddress,
            subject = subject,
            intro = intro.ifBlank { cleanBody.take(140) },
            textBody = cleanBody,
            seen = seen,
            createdAt = createdAt,
            detectedOtp = otp
        )
    }

    internal fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        return html
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|tr|li|h[1-6])>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    internal fun extractOtpCode(subject: String, body: String): String? {
        val combined = "$subject\n$body"
        if (combined.isBlank()) return null

        // Priority 1: Code explicitly near OTP/verification keywords (4–8 digits)
        val keywordFirst = Regex(
            "(?i)(?:otp|code|kode|verify|verification|verifikasi|confirm|confirmation|konfirmasi|pin|passcode|token|security\\s+code)[^0-9]{0,28}\\b([0-9]{4,8})\\b"
        )
        keywordFirst.findAll(combined).forEach { match ->
            val candidate = match.groupValues[1]
            if (!isLikelyYearOrInvalid(candidate)) return candidate
        }

        // Priority 2: Code placed right before keyword (e.g., "482913 is your Muse verification code")
        val codeBeforeKeyword = Regex(
            "(?i)\\b([0-9]{4,8})\\b[^\\n]{0,24}(?:is your|adalah kode|verification|verify|kode|code|otp|confirm)"
        )
        codeBeforeKeyword.findAll(combined).forEach { match ->
            val candidate = match.groupValues[1]
            if (!isLikelyYearOrInvalid(candidate)) return candidate
        }

        // Priority 3: Standalone 6-digit code in subject or body (very common for Meta/Muse OTP)
        val sixDigitSubject = Regex("(?<!\\d)([0-9]{6})(?!\\d)")
        sixDigitSubject.find(subject)?.groupValues?.getOrNull(1)?.let { return it }
        sixDigitSubject.find(body)?.groupValues?.getOrNull(1)?.let { return it }

        return null
    }

    private fun isLikelyYearOrInvalid(digits: String): Boolean {
        if (digits.length == 4) {
            val num = digits.toIntOrNull() ?: return true
            if (num in 1900..2035) return true
        }
        return false
    }

    private fun randomAlphaNumeric(length: Int): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return buildString(length) {
            repeat(length) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    private data class RawHttpResponse(val code: Int, val body: String)

    private fun executeRequest(request: Request): RawHttpResponse {
        client.newCall(request).execute().use { response ->
            return RawHttpResponse(
                code = response.code,
                body = response.body?.string().orEmpty()
            )
        }
    }

    class UnauthorizedException : IOException("Token sesi Temp Mail kedaluwarsa")
}
