package com.example.vpn

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit

data class PublicIpInfo(
    val ip: String,
    val country: String,
    val countryCode: String,
    val city: String,
    val isp: String,
    val providerName: String,
    val viaProxy: Boolean
)

object NetworkIpTelemetry {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val PROVIDERS = listOf(
        "ipwho.is" to "https://ipwho.is/",
        "ipinfo.io" to "https://ipinfo.io/json",
        "freeipapi.com" to "https://freeipapi.com/api/json",
        "ipify.org" to "https://api.ipify.org?format=json"
    )

    fun parseProxy(rawProxy: String): Proxy? {
        val cleaned = rawProxy.trim()
        if (cleaned.isEmpty()) return null
        return runCatching {
            val withScheme = if (cleaned.contains("://")) cleaned else "http://$cleaned"
            val uri = URI(withScheme)
            val host = uri.host ?: return null
            val port = uri.port.takeIf { it in 1..65535 } ?: return null
            val scheme = (uri.scheme ?: "http").lowercase()
            val type = if (scheme.startsWith("socks")) Proxy.Type.SOCKS else Proxy.Type.HTTP
            Proxy(type, InetSocketAddress.createUnresolved(host, port))
        }.getOrNull()
    }

    fun validateProxyAddress(rawProxy: String): Result<String> {
        val cleaned = rawProxy.trim()
        if (cleaned.isEmpty()) return Result.success("")
        val parsed = parseProxy(cleaned)
        return if (parsed == null) {
            Result.failure(
                IllegalArgumentException(
                    "Format proxy tidak valid. Gunakan host:port, http://host:port, atau socks5://host:port."
                )
            )
        } else {
            Result.success(cleaned)
        }
    }

    fun parseProviderResponse(providerName: String, body: String): PublicIpInfo? {
        return runCatching {
            val json = JSONObject(body)
            when (providerName) {
                "ipwho.is" -> {
                    if (!json.optBoolean("success", true)) return null
                    val ip = json.optString("ip", "").trim()
                    if (ip.isEmpty()) return null
                    PublicIpInfo(
                        ip = ip,
                        country = json.optString("country", "Unknown"),
                        countryCode = json.optString("country_code", "--"),
                        city = json.optString("city", "Unknown"),
                        isp = json.optJSONObject("connection")?.optString("isp", "").orEmpty(),
                        providerName = providerName,
                        viaProxy = false
                    )
                }

                "ipinfo.io" -> {
                    val ip = json.optString("ip", "").trim()
                    if (ip.isEmpty()) return null
                    val cc = json.optString("country", "--").ifBlank { "--" }
                    PublicIpInfo(
                        ip = ip,
                        country = if (cc.equals("US", true)) "United States" else cc,
                        countryCode = cc,
                        city = json.optString("city", "Unknown"),
                        isp = json.optString("org", ""),
                        providerName = providerName,
                        viaProxy = false
                    )
                }

                "freeipapi.com" -> {
                    val ip = json.optString("ipAddress", "").trim()
                    if (ip.isEmpty()) return null
                    PublicIpInfo(
                        ip = ip,
                        country = json.optString("countryName", "Unknown"),
                        countryCode = json.optString("countryCode", "--"),
                        city = json.optString("cityName", "Unknown"),
                        isp = "",
                        providerName = providerName,
                        viaProxy = false
                    )
                }

                else -> {
                    val ip = json.optString("ip", "").trim()
                    if (ip.isEmpty()) return null
                    PublicIpInfo(
                        ip = ip,
                        country = "Tidak diketahui",
                        countryCode = "--",
                        city = "N/A",
                        isp = "",
                        providerName = providerName,
                        viaProxy = false
                    )
                }
            }
        }.getOrNull()
    }

    fun fetchPublicIp(proxyAddress: String = ""): Result<PublicIpInfo> {
        val proxy = parseProxy(proxyAddress)
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .apply {
                if (proxy != null) {
                    proxy(proxy)
                }
            }
            .build()

        val errors = mutableListOf<String>()
        for ((name, url) in PROVIDERS) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        errors.add("$name: HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    val parsed = parseProviderResponse(name, body)
                    if (parsed != null) {
                        return Result.success(parsed.copy(viaProxy = proxy != null))
                    } else {
                        errors.add("$name: respons tidak terbaca")
                    }
                }
            } catch (e: Exception) {
                errors.add("$name: ${e.javaClass.simpleName}")
            }
        }

        val proxyHint = if (proxy != null) {
            " Proxy ($proxyAddress) mungkin tidak aktif / gagal terhubung."
        } else {
            ""
        }
        return Result.failure(
            IllegalStateException(
                "Gagal cek IP dari semua layanan (${errors.take(2).joinToString("; ")}).$proxyHint"
            )
        )
    }
}
