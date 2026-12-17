package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.uslock.UsHub

@Entity(tableName = "vpn_profiles")
data class VpnProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val usHubId: String = UsHub.NEW_YORK.id,
    val endpointHost: String = "",
    val wireGuardConfig: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastConnectedAt: Long = 0L
)
