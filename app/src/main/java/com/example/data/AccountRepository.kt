package com.example.data

import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

data class PlatformPreset(
    val tag: String,
    val defaultUrl: String,
    val accentColorHex: Long
)

object PlatformPresets {
    val all = listOf(
        PlatformPreset("Muse AI", "https://muse.ai", 0xFF6366F1),
        PlatformPreset("Meta AI", "https://www.meta.ai", 0xFF0EA5E9),
        PlatformPreset("Facebook", "https://m.facebook.com", 0xFF1877F2),
        PlatformPreset("Instagram", "https://www.instagram.com", 0xFFE1306C),
        PlatformPreset("Google", "https://www.google.com/?gl=us&hl=en", 0xFF34A853),
        PlatformPreset("X / Twitter", "https://x.com", 0xFF38BDF8),
        PlatformPreset("TikTok", "https://www.tiktok.com", 0xFFEC4899),
        PlatformPreset("Custom", "https://www.google.com/?gl=us&hl=en", 0xFF8B5CF6)
    )

    fun forTag(tag: String): PlatformPreset =
        all.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: all.first()
}

class AccountRepository(
    private val dao: AccountProfileDao,
    private val sessionManager: ProfileSessionManager
) {
    companion object {
        const val MAX_ACCOUNTS = 5000
    }

    val totalCountFlow: Flow<Int> = dao.observeTotalCount()

    fun observeProfiles(query: String, platformFilter: String): Flow<List<AccountProfileEntity>> =
        dao.observeProfiles(query.trim(), platformFilter)

    fun observeAllProfiles(): Flow<List<AccountProfileEntity>> =
        dao.observeAllProfiles()

    fun observeProfileById(id: Long): Flow<AccountProfileEntity?> =
        dao.observeProfileById(id)

    suspend fun getProfileById(id: Long): AccountProfileEntity? =
        dao.getProfileById(id)

    suspend fun createAccount(
        name: String,
        platformTag: String,
        usernameHint: String,
        startUrl: String,
        usHub: UsHub,
        proxyAddress: String = "",
        maxAllowedAccounts: Int = MAX_ACCOUNTS,
        customColorHex: Long? = null
    ): Result<AccountProfileEntity> = withContext(Dispatchers.IO) {
        val effectiveLimit = maxAllowedAccounts.coerceIn(1, MAX_ACCOUNTS)
        val currentCount = dao.getTotalCount()
        if (currentCount >= effectiveLimit) {
            return@withContext Result.failure(
                IllegalStateException("Batas paket saat ini ($effectiveLimit akun) telah tercapai.")
            )
        }
        val nextSlot = findNextAvailableSlot(effectiveLimit)
        if (nextSlot > effectiveLimit) {
            return@withContext Result.failure(
                IllegalStateException("Slot #$nextSlot melebihi batas paket ($effectiveLimit akun).")
            )
        }
        val preset = PlatformPresets.forTag(platformTag)
        val resolvedUrl = if (startUrl.isBlank()) preset.defaultUrl else UsRegionLock.resolveNavigationUrl(startUrl)
        val cleanName = name.trim().ifEmpty { "${preset.tag} #$nextSlot" }
        val entity = AccountProfileEntity(
            slotNumber = nextSlot,
            profileKey = "usvault_p_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            name = cleanName,
            platformTag = preset.tag,
            usernameHint = usernameHint.trim(),
            accentColorHex = customColorHex ?: preset.accentColorHex,
            lastUrl = resolvedUrl,
            lastTitle = preset.tag,
            usHubId = usHub.id,
            proxyAddress = proxyAddress.trim(),
            createdAt = System.currentTimeMillis()
        )
        val insertedId = dao.insert(entity)
        Result.success(entity.copy(id = insertedId))
    }

    suspend fun getAllProfilesOnce(): List<AccountProfileEntity> = withContext(Dispatchers.IO) {
        dao.getAllProfilesOnce()
    }

    suspend fun clearLocalCacheOnly() = withContext(Dispatchers.IO) {
        dao.deleteAll()
    }

    suspend fun syncFromCloud(cloudProfiles: List<CloudAccountProfile>) = withContext(Dispatchers.IO) {
        if (cloudProfiles.isEmpty()) return@withContext
        val existingByKey = dao.getAllProfilesOnce().associateBy { it.profileKey }
        val existingSlots = existingByKey.values.associateBy { it.slotNumber }
        val toUpsert = ArrayList<AccountProfileEntity>(cloudProfiles.size)

        cloudProfiles.forEach { cloud ->
            val key = cloud.profileKey.ifBlank { cloud.id }
            if (key.isNotBlank()) {
                val localMatch = existingByKey[key]
                val slotCollision = existingSlots[cloud.slotNumber.toInt()]
                if (localMatch != null) {
                    toUpsert.add(cloud.toLocalEntity(localMatch))
                } else if (slotCollision == null) {
                    toUpsert.add(cloud.toLocalEntity(null))
                }
            }
        }
        if (toUpsert.isNotEmpty()) {
            dao.insertAll(toUpsert)
        }
    }

    suspend fun batchCreateAccountsAndReturn(
        count: Int,
        prefix: String,
        platformTag: String,
        startUrl: String,
        usHub: UsHub,
        maxAllowedAccounts: Int = MAX_ACCOUNTS
    ): Result<List<AccountProfileEntity>> = withContext(Dispatchers.IO) {
        val effectiveLimit = maxAllowedAccounts.coerceIn(1, MAX_ACCOUNTS)
        val currentCount = dao.getTotalCount()
        val remaining = (effectiveLimit - currentCount).coerceAtLeast(0)
        if (remaining == 0) {
            return@withContext Result.failure(
                IllegalStateException("Kuota paket ($effectiveLimit akun) telah penuh.")
            )
        }
        val toCreate = count.coerceIn(1, remaining)
        val usedSlots = dao.getUsedSlotNumbers().toHashSet()
        val preset = PlatformPresets.forTag(platformTag)
        val resolvedUrl = if (startUrl.isBlank()) preset.defaultUrl else UsRegionLock.resolveNavigationUrl(startUrl)
        val cleanPrefix = prefix.trim().ifEmpty { "${preset.tag} Akun" }
        val now = System.currentTimeMillis()

        val entities = ArrayList<AccountProfileEntity>(toCreate)
        var candidateSlot = 1
        while (entities.size < toCreate && candidateSlot <= effectiveLimit) {
            if (!usedSlots.contains(candidateSlot)) {
                usedSlots.add(candidateSlot)
                entities.add(
                    AccountProfileEntity(
                        slotNumber = candidateSlot,
                        profileKey = "usvault_p_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        name = "$cleanPrefix #${candidateSlot.toString().padStart(4, '0')}",
                        platformTag = preset.tag,
                        accentColorHex = preset.accentColorHex,
                        lastUrl = resolvedUrl,
                        lastTitle = preset.tag,
                        usHubId = usHub.id,
                        createdAt = now
                    )
                )
            }
            candidateSlot++
        }
        dao.insertAll(entities)
        Result.success(entities)
    }

    suspend fun batchCreateAccounts(
        count: Int,
        prefix: String,
        platformTag: String,
        startUrl: String,
        usHub: UsHub,
        maxAllowedAccounts: Int = MAX_ACCOUNTS
    ): Result<Int> = batchCreateAccountsAndReturn(
        count = count,
        prefix = prefix,
        platformTag = platformTag,
        startUrl = startUrl,
        usHub = usHub,
        maxAllowedAccounts = maxAllowedAccounts
    ).map { it.size }

    suspend fun updateProfile(profile: AccountProfileEntity) = withContext(Dispatchers.IO) {
        dao.update(profile)
    }

    suspend fun updateNavigationState(id: Long, url: String, title: String) = withContext(Dispatchers.IO) {
        dao.updateNavigationState(
            id = id,
            url = url,
            title = title.ifBlank { url },
            openedAt = System.currentTimeMillis()
        )
    }

    suspend fun saveFallbackCookies(id: Long, cookiesJson: String) = withContext(Dispatchers.IO) {
        dao.updateFallbackCookies(
            id = id,
            cookiesJson = cookiesJson,
            hasSession = cookiesJson.isNotBlank() && cookiesJson != "{}"
        )
    }

    suspend fun togglePin(profile: AccountProfileEntity) = withContext(Dispatchers.IO) {
        dao.update(profile.copy(isPinned = !profile.isPinned))
    }

    suspend fun markSessionCleared(id: Long) = withContext(Dispatchers.IO) {
        dao.updateSessionCleared(id, false)
    }

    suspend fun deleteAccount(profile: AccountProfileEntity) {
        withContext(Dispatchers.Main) {
            sessionManager.deleteProfileStorage(profile.profileKey)
        }
        withContext(Dispatchers.IO) {
            dao.deleteById(profile.id)
        }
    }

    suspend fun deleteAllAccounts(profiles: List<AccountProfileEntity>) {
        withContext(Dispatchers.Main) {
            profiles.forEach { sessionManager.deleteProfileStorage(it.profileKey) }
        }
        withContext(Dispatchers.IO) {
            dao.deleteAll()
        }
    }

    suspend fun updateVmQuotaInfo(
        id: Long,
        vmId: String,
        weeklyPercent: Int,
        extraTokensLabel: String
    ) = withContext(Dispatchers.IO) {
        dao.updateVmQuotaInfo(
            id = id,
            vmId = vmId.trim(),
            weeklyPercent = weeklyPercent.coerceIn(0, 100),
            extraTokensLabel = extraTokensLabel.trim(),
            checkedAt = System.currentTimeMillis()
        )
    }

    suspend fun updateAutoApprove(id: Long, autoApprove: Boolean) = withContext(Dispatchers.IO) {
        dao.updateAutoApprove(id, autoApprove)
    }

    private suspend fun findNextAvailableSlot(effectiveLimit: Int = MAX_ACCOUNTS): Int {
        val used = dao.getUsedSlotNumbers().toHashSet()
        for (slot in 1..effectiveLimit) {
            if (!used.contains(slot)) return slot
        }
        return (dao.getMaxSlotNumber() ?: 0) + 1
    }
}
