package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.uslock.UsHub
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "usvault_prefs")

class VaultPreferences(private val context: Context) {

    private object Keys {
        val DEFAULT_US_HUB = stringPreferencesKey("default_us_hub")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val GLOBAL_PROXY_ADDRESS = stringPreferencesKey("global_proxy_address")
        val ACTIVE_VPN_PROFILE_ID = longPreferencesKey("active_vpn_profile_id")
        val VPN_APP_ONLY_SCOPE = booleanPreferencesKey("vpn_app_only_scope")
        val LAST_SIGNED_IN_UID = stringPreferencesKey("last_signed_in_uid")
        val AUTO_APPROVE_GLOBAL = booleanPreferencesKey("auto_approve_global")
        val POPUP_NOTIFICATIONS = booleanPreferencesKey("popup_notifications")
        val FREE_DAILY_AI_COUNT = intPreferencesKey("free_daily_ai_count")
        val FREE_DAILY_AI_DAY = stringPreferencesKey("free_daily_ai_day")
        val GROUP_COLLISION_MODE = stringPreferencesKey("group_collision_mode")
    }

    val defaultUsHubFlow: Flow<UsHub> = context.vaultDataStore.data.map { prefs ->
        UsHub.fromId(prefs[Keys.DEFAULT_US_HUB])
    }

    val activeProfileIdFlow: Flow<Long?> = context.vaultDataStore.data.map { prefs ->
        val id = prefs[Keys.ACTIVE_PROFILE_ID] ?: -1L
        if (id > 0L) id else null
    }

    val globalProxyAddressFlow: Flow<String> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.GLOBAL_PROXY_ADDRESS] ?: ""
    }

    val activeVpnProfileIdFlow: Flow<Long?> = context.vaultDataStore.data.map { prefs ->
        val id = prefs[Keys.ACTIVE_VPN_PROFILE_ID] ?: -1L
        if (id > 0L) id else null
    }

    val vpnAppOnlyScopeFlow: Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.VPN_APP_ONLY_SCOPE] ?: true
    }

    val lastSignedInUidFlow: Flow<String> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.LAST_SIGNED_IN_UID] ?: ""
    }

    val autoApproveGlobalFlow: Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.AUTO_APPROVE_GLOBAL] ?: true
    }

    val popupNotificationsFlow: Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.POPUP_NOTIFICATIONS] ?: true
    }

    val freeDailyAiCountFlow: Flow<Int> = context.vaultDataStore.data.map { prefs ->
        val today = currentDayKey()
        if (prefs[Keys.FREE_DAILY_AI_DAY] == today) {
            prefs[Keys.FREE_DAILY_AI_COUNT] ?: 0
        } else {
            0
        }
    }

    val groupCollisionModeFlow: Flow<String> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.GROUP_COLLISION_MODE] ?: MODE_ANTI_COLLISION_QUEUE
    }

    suspend fun setDefaultUsHub(hub: UsHub) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_US_HUB] = hub.id
        }
    }

    suspend fun setActiveProfileId(profileId: Long?) {
        context.vaultDataStore.edit { prefs ->
            if (profileId == null) {
                prefs.remove(Keys.ACTIVE_PROFILE_ID)
            } else {
                prefs[Keys.ACTIVE_PROFILE_ID] = profileId
            }
        }
    }

    suspend fun setGlobalProxyAddress(proxyAddress: String) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_PROXY_ADDRESS] = proxyAddress.trim()
        }
    }

    suspend fun setActiveVpnProfileId(vpnId: Long?) {
        context.vaultDataStore.edit { prefs ->
            if (vpnId == null) {
                prefs.remove(Keys.ACTIVE_VPN_PROFILE_ID)
            } else {
                prefs[Keys.ACTIVE_VPN_PROFILE_ID] = vpnId
            }
        }
    }

    suspend fun setVpnAppOnlyScope(appOnly: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.VPN_APP_ONLY_SCOPE] = appOnly
        }
    }

    suspend fun setLastSignedInUid(uid: String) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.LAST_SIGNED_IN_UID] = uid
        }
    }

    suspend fun setAutoApproveGlobal(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.AUTO_APPROVE_GLOBAL] = enabled
        }
    }

    suspend fun setPopupNotifications(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.POPUP_NOTIFICATIONS] = enabled
        }
    }

    suspend fun incrementFreeDailyAiUsage(): Int {
        val today = currentDayKey()
        var next = 1
        context.vaultDataStore.edit { prefs ->
            val current = if (prefs[Keys.FREE_DAILY_AI_DAY] == today) {
                prefs[Keys.FREE_DAILY_AI_COUNT] ?: 0
            } else {
                0
            }
            next = current + 1
            prefs[Keys.FREE_DAILY_AI_DAY] = today
            prefs[Keys.FREE_DAILY_AI_COUNT] = next
        }
        return next
    }

    suspend fun getFreeDailyAiCountOnce(): Int {
        return freeDailyAiCountFlow.first()
    }

    suspend fun setGroupCollisionMode(mode: String) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.GROUP_COLLISION_MODE] = mode
        }
    }

    private fun currentDayKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    companion object {
        const val MODE_ANTI_COLLISION_QUEUE = "ANTI_COLLISION_QUEUE"
        const val MODE_STRICT_MENTION_ONLY = "STRICT_MENTION_ONLY"
    }
}
