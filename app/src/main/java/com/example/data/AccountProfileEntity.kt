package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock

@Entity(
    tableName = "account_profiles",
    indices = [
        Index(value = ["slotNumber"], unique = true),
        Index(value = ["profileKey"], unique = true),
        Index(value = ["platformTag"]),
        Index(value = ["lastOpenedAt"])
    ]
)
data class AccountProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slotNumber: Int,
    val profileKey: String,
    val name: String,
    val platformTag: String = "Facebook",
    val usernameHint: String = "",
    val accentColorHex: Long = 0xFF3B82F6,
    val lastUrl: String = UsRegionLock.DEFAULT_HOME_URL,
    val lastTitle: String = "Facebook",
    val isPinned: Boolean = false,
    val isDesktopMode: Boolean = false,
    val usHubId: String = UsHub.NEW_YORK.id,
    val proxyAddress: String = "",
    val hasActiveSession: Boolean = false,
    val fallbackCookiesJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L
)
