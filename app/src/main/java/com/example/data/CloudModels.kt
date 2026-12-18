package com.example.data

import androidx.annotation.Keep
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlanTier(
    val id: String,
    val displayName: String,
    val maxAccounts: Int
) {
    FREE("FREE", "Gratis (Maks 5 Akun)", 5),
    PREMIUM("PREMIUM", "Premium Lifetime (5.000 Akun)", 5000);

    companion object {
        const val PREMIUM_PRICE_IDR: Long = 50_000L

        fun fromId(id: String?): PlanTier =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FREE
    }
}

@Keep
@IgnoreExtraProperties
data class UserVaultProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val email: String = "",
    val planTier: String = PlanTier.FREE.id,
    val deviceHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tier: PlanTier
        get() = PlanTier.fromId(planTier)

    val isPremium: Boolean
        get() = tier == PlanTier.PREMIUM

    companion object {
        fun createPayload(
            userId: String,
            username: String,
            email: String,
            deviceHash: String
        ): Map<String, Any> = mapOf(
            "userId" to userId,
            "username" to username.trim().take(32),
            "email" to email.trim().take(160),
            "planTier" to PlanTier.FREE.id,
            "deviceHash" to deviceHash.lowercase(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DeviceLock(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val deviceHash: String = "",
    val ownerUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        fun createPayload(
            ownerUid: String,
            deviceHash: String,
            ownerUsername: String
        ): Map<String, Any> = mapOf(
            "ownerUid" to ownerUid,
            "deviceHash" to deviceHash.lowercase(),
            "ownerUsername" to ownerUsername.trim().take(32),
            "createdAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val email: String = "",
    val planTier: String = PlanTier.PREMIUM.id,
    val amountIdr: Long = PlanTier.PREMIUM_PRICE_IDR,
    val gatewayProvider: String = "Manual / QRIS",
    val referenceCode: String = "",
    val paymentNote: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun createPayload(
            userId: String,
            username: String,
            email: String,
            gatewayProvider: String,
            referenceCode: String,
            paymentNote: String
        ): Map<String, Any> = mapOf(
            "userId" to userId,
            "username" to username.trim().take(32),
            "email" to email.trim().take(160),
            "planTier" to PlanTier.PREMIUM.id,
            "amountIdr" to PlanTier.PREMIUM_PRICE_IDR,
            "gatewayProvider" to gatewayProvider.trim().ifEmpty { "Manual / QRIS" }.take(40),
            "referenceCode" to referenceCode.trim().take(64),
            "paymentNote" to paymentNote.trim().take(300),
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class StorePublicConfig(
    @DocumentId val id: String = "",
    val gatewayProvider: String = "QRIS / Transfer",
    val clientKey: String = "",
    val checkoutUrl: String = "",
    val qrisOrBankInfo: String = "Hubungi Admin untuk detail pembayaran Rp 50.000",
    val premiumPriceIdr: Long = PlanTier.PREMIUM_PRICE_IDR,
    val gatewayEnabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toPayload(): Map<String, Any> = mapOf(
        "gatewayProvider" to gatewayProvider.trim().ifEmpty { "QRIS / Transfer" }.take(40),
        "clientKey" to clientKey.trim().take(256),
        "checkoutUrl" to checkoutUrl.trim().take(512),
        "qrisOrBankInfo" to qrisOrBankInfo.trim().take(500),
        "premiumPriceIdr" to premiumPriceIdr.coerceIn(1000L, 10_000_000L),
        "gatewayEnabled" to gatewayEnabled,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AdminGatewayConfig(
    @DocumentId val id: String = "",
    val adminUsername: String = "yunobi",
    val passcodeSalt: String = "",
    val passcodeHash: String = "",
    val gatewayProvider: String = "Midtrans / Tripay / Xendit",
    val apiEndpointUrl: String = "",
    val merchantId: String = "",
    val gatewayApiToken: String = "",
    val webhookVerifyUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toPayload(): Map<String, Any> = mapOf(
        "adminUsername" to adminUsername.trim().ifEmpty { "yunobi" }.take(32),
        "passcodeSalt" to passcodeSalt,
        "passcodeHash" to passcodeHash,
        "gatewayProvider" to gatewayProvider.trim().ifEmpty { "Midtrans" }.take(40),
        "apiEndpointUrl" to apiEndpointUrl.trim().take(512),
        "merchantId" to merchantId.trim().take(128),
        "gatewayApiToken" to gatewayApiToken.trim().take(512),
        "webhookVerifyUrl" to webhookVerifyUrl.trim().take(512),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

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
            vmId = existingLocal?.vmId ?: "",
            weeklyUsagePercent = existingLocal?.weeklyUsagePercent ?: 0,
            extraTokensLabel = existingLocal?.extraTokensLabel ?: "",
            autoApprove = existingLocal?.autoApprove ?: true,
            lastQuotaCheckedAt = existingLocal?.lastQuotaCheckedAt ?: 0L,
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
