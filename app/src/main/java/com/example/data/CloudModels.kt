package com.example.data

import androidx.annotation.Keep
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudAccountProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotNumber: Long = 1L,
    val profileKey: String = "",
    val name: String = "",
    val platformTag: String = "Muse AI",
    val usernameHint: String = "",
    val accentColorHex: Long = 0xFF6366F1L,
    val lastUrl: String = UsRegionLock.DEFAULT_HOME_URL,
    val lastTitle: String = "Muse AI",
    val pinned: Boolean = false,
    val desktopMode: Boolean = false,
    val usHubId: String = UsHub.NEW_YORK.id,
    val proxyAddress: String = "",
    val hasActiveSession: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(existingLocal: AccountProfileEntity? = null): AccountProfileEntity {
        val safeHub = UsHub.fromId(usHubId).id
        return AccountProfileEntity(
            id = existingLocal?.id ?: 0L,
            slotNumber = slotNumber.toInt().coerceIn(1, AccountRepository.MAX_ACCOUNTS),
            profileKey = profileKey.ifBlank { id },
            name = name.ifBlank { "US Account #$slotNumber" },
            platformTag = platformTag.ifBlank { "Custom" },
            usernameHint = usernameHint,
            accentColorHex = accentColorHex,
            lastUrl = lastUrl.ifBlank { UsRegionLock.DEFAULT_HOME_URL },
            lastTitle = lastTitle,
            isPinned = pinned,
            isDesktopMode = desktopMode,
            usHubId = safeHub,
            proxyAddress = proxyAddress,
            hasActiveSession = existingLocal?.hasActiveSession ?: hasActiveSession,
            fallbackCookiesJson = existingLocal?.fallbackCookiesJson ?: "",
            createdAt = createdAt?.toDate()?.time ?: existingLocal?.createdAt ?: System.currentTimeMillis(),
            lastOpenedAt = existingLocal?.lastOpenedAt ?: (updatedAt?.toDate()?.time ?: 0L)
        )
    }

    companion object {
        fun createPayload(userId: String, profile: AccountProfileEntity): Map<String, Any> {
            val safeHub = UsHub.fromId(profile.usHubId).id
            return mapOf(
                "userId" to userId,
                "slotNumber" to profile.slotNumber.coerceIn(1, AccountRepository.MAX_ACCOUNTS).toLong(),
                "profileKey" to profile.profileKey.take(64),
                "name" to profile.name.trim().ifEmpty { "Account #${profile.slotNumber}" }.take(120),
                "platformTag" to profile.platformTag.trim().ifEmpty { "Custom" }.take(40),
                "usernameHint" to profile.usernameHint.trim().take(160),
                "accentColorHex" to profile.accentColorHex,
                "lastUrl" to profile.lastUrl.trim().ifEmpty { UsRegionLock.DEFAULT_HOME_URL }.take(1024),
                "lastTitle" to profile.lastTitle.trim().take(200),
                "pinned" to profile.isPinned,
                "desktopMode" to profile.isDesktopMode,
                "usHubId" to safeHub,
                "proxyAddress" to profile.proxyAddress.trim().take(200),
                "hasActiveSession" to profile.hasActiveSession,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudVpnConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val usHubId: String = UsHub.NEW_YORK.id,
    val endpointHost: String = "",
    val wireGuardConfig: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(existingId: Long = 0L): VpnProfileEntity {
        return VpnProfileEntity(
            id = existingId,
            name = name.ifBlank { "US VPN" },
            usHubId = UsHub.fromId(usHubId).id,
            endpointHost = endpointHost,
            wireGuardConfig = wireGuardConfig,
            createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            lastConnectedAt = 0L
        )
    }

    companion object {
        fun createPayload(userId: String, entity: VpnProfileEntity): Map<String, Any> {
            return mapOf(
                "userId" to userId,
                "name" to entity.name.trim().ifEmpty { "US VPN" }.take(100),
                "usHubId" to UsHub.fromId(entity.usHubId).id,
                "endpointHost" to entity.endpointHost.trim().take(200),
                "wireGuardConfig" to entity.wireGuardConfig.trim().take(8192),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}
