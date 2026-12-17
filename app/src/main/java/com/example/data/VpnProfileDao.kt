package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VpnProfileDao {
    @Query("SELECT * FROM vpn_profiles ORDER BY lastConnectedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<VpnProfileEntity>>

    @Query("SELECT * FROM vpn_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VpnProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: VpnProfileEntity): Long

    @Update
    suspend fun update(profile: VpnProfileEntity)

    @Query("UPDATE vpn_profiles SET lastConnectedAt = :timestamp WHERE id = :id")
    suspend fun updateLastConnected(id: Long, timestamp: Long)

    @Query("SELECT * FROM vpn_profiles ORDER BY lastConnectedAt DESC, createdAt DESC")
    suspend fun getAllOnce(): List<VpnProfileEntity>

    @Query("DELETE FROM vpn_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM vpn_profiles")
    suspend fun deleteAll()
}
