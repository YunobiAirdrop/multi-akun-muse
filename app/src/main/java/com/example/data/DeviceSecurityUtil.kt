package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest
import java.security.SecureRandom

object DeviceSecurityUtil {

    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_.\\-]{3,32}$")
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    @SuppressLint("HardwareIds")
    fun getDeviceHash(context: Context): String {
        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Exception) {
            null
        }
        val rawSeed = if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c") {
            "usvault-v1:$androidId:${context.packageName}"
        } else {
            "usvault-v1:${Build.BRAND}:${Build.MODEL}:${Build.HARDWARE}:${Build.FINGERPRINT}:${context.packageName}"
        }
        return sha256Hex(rawSeed)
    }

    fun generateSalt(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount.coerceIn(16, 32))
        SecureRandom().nextBytes(bytes)
        return bytes.toHexString()
    }

    fun sha256WithSalt(salt: String, secret: String): String {
        return sha256Hex("$salt:$secret")
    }

    fun constantTimeEquals(firstHex: String, secondHex: String): Boolean {
        if (firstHex.isBlank() || secondHex.isBlank()) return false
        return MessageDigest.isEqual(
            firstHex.lowercase().toByteArray(Charsets.UTF_8),
            secondHex.lowercase().toByteArray(Charsets.UTF_8)
        )
    }

    fun isValidUsername(username: String): Boolean {
        return USERNAME_REGEX.matches(username.trim())
    }

    fun sanitizeSuggestedUsername(raw: String?): String {
        val cleaned = raw.orEmpty()
            .substringBefore("@")
            .lowercase()
            .replace(Regex("[^a-z0-9_.\\-]"), "_")
            .trim('_')
            .take(24)
        return if (cleaned.length >= 3) cleaned else "user_${cleaned.padEnd(3, '1')}"
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.toHexString()
    }

    private fun ByteArray.toHexString(): String {
        val out = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }
}
