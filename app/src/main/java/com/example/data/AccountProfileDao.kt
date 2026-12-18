package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountProfileDao {
    @Query(
        """
        SELECT * FROM account_profiles
        WHERE (:platformFilter = 'ALL' OR platformTag = :platformFilter)
          AND (
            :query = ''
            OR name LIKE '%' || :query || '%'
            OR platformTag LIKE '%' || :query || '%'
            OR usernameHint LIKE '%' || :query || '%'
            OR CAST(slotNumber AS TEXT) LIKE '%' || :query || '%'
          )
        ORDER BY isPinned DESC, lastOpenedAt DESC, slotNumber ASC
        """
    )
    fun observeProfiles(query: String, platformFilter: String): Flow<List<AccountProfileEntity>>

    @Query("SELECT * FROM account_profiles ORDER BY isPinned DESC, lastOpenedAt DESC, slotNumber ASC")
    fun observeAllProfiles(): Flow<List<AccountProfileEntity>>

    @Query("SELECT * FROM account_profiles ORDER BY slotNumber ASC")
    suspend fun getAllProfilesOnce(): List<AccountProfileEntity>

    @Query("SELECT COUNT(*) FROM account_profiles")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM account_profiles")
    suspend fun getTotalCount(): Int

    @Query("SELECT MAX(slotNumber) FROM account_profiles")
    suspend fun getMaxSlotNumber(): Int?

    @Query("SELECT slotNumber FROM account_profiles ORDER BY slotNumber ASC")
    suspend fun getUsedSlotNumbers(): List<Int>

    @Query("SELECT * FROM account_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): AccountProfileEntity?

    @Query("SELECT * FROM account_profiles WHERE id = :id LIMIT 1")
    fun observeProfileById(id: Long): Flow<AccountProfileEntity?>

    @Query("SELECT * FROM account_profiles WHERE profileKey = :profileKey LIMIT 1")
    suspend fun getByProfileKey(profileKey: String): AccountProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: AccountProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<AccountProfileEntity>)

    @Update
    suspend fun update(profile: AccountProfileEntity)

    @Query("UPDATE account_profiles SET lastUrl = :url, lastTitle = :title, lastOpenedAt = :openedAt, hasActiveSession = 1 WHERE id = :id")
    suspend fun updateNavigationState(id: Long, url: String, title: String, openedAt: Long)

    @Query("UPDATE account_profiles SET hasActiveSession = :active, fallbackCookiesJson = '' WHERE id = :id")
    suspend fun updateSessionCleared(id: Long, active: Boolean = false)

    @Query("UPDATE account_profiles SET fallbackCookiesJson = :cookiesJson, hasActiveSession = :hasSession WHERE id = :id")
    suspend fun updateFallbackCookies(id: Long, cookiesJson: String, hasSession: Boolean)

    @Query("UPDATE account_profiles SET vmId = :vmId, weeklyUsagePercent = :weeklyPercent, extraTokensLabel = :extraTokensLabel, lastQuotaCheckedAt = :checkedAt, hasActiveSession = 1 WHERE id = :id")
    suspend fun updateVmQuotaInfo(
        id: Long,
        vmId: String,
        weeklyPercent: Int,
        extraTokensLabel: String,
        checkedAt: Long
    )

    @Query("UPDATE account_profiles SET autoApprove = :autoApprove WHERE id = :id")
    suspend fun updateAutoApprove(id: Long, autoApprove: Boolean)

    @Query("DELETE FROM account_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM account_profiles")
    suspend fun deleteAll()
}
