package com.example.ui

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountProfileEntity
import com.example.data.AccountRepository
import com.example.data.CloudAccountProfile
import com.example.data.CloudVaultRepository
import com.example.data.CloudVpnConfig
import com.example.data.ProfileSessionManager
import com.example.data.UiState
import com.example.data.VaultPreferences
import com.example.data.VpnProfileDao
import com.example.data.VpnProfileEntity
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import com.example.vpn.VpnTunnelState
import com.example.vpn.WireGuardVpnManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface IpTelemetryState {
    data object Idle : IpTelemetryState
    data object Loading : IpTelemetryState
    data class Loaded(
        val ip: String,
        val country: String,
        val countryCode: String,
        val city: String,
        val isp: String
    ) : IpTelemetryState
    data class Error(val message: String) : IpTelemetryState
}

class VaultViewModel(
    private val currentUserId: String,
    private val repository: AccountRepository,
    private val cloudRepository: CloudVaultRepository,
    private val vpnDao: VpnProfileDao,
    val vpnManager: WireGuardVpnManager,
    val sessionManager: ProfileSessionManager,
    private val preferences: VaultPreferences
) : ViewModel() {

    private var pendingVpnProfile: VpnProfileEntity? = null

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _platformFilter = MutableStateFlow("ALL")
    val platformFilter: StateFlow<String> = _platformFilter.asStateFlow()

    private val _activeProfileId = MutableStateFlow<Long?>(null)
    private val _isBrowserOpen = MutableStateFlow(false)
    val isBrowserOpen: StateFlow<Boolean> = _isBrowserOpen.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _ipTelemetry = MutableStateFlow<IpTelemetryState>(IpTelemetryState.Idle)
    val ipTelemetry: StateFlow<IpTelemetryState> = _ipTelemetry.asStateFlow()

    val cloudSyncState: StateFlow<UiState<List<CloudAccountProfile>>> =
        cloudRepository.observeCloudAccounts(currentUserId)
            .onEach { cloudList ->
                repository.syncFromCloud(cloudList)
            }
            .map<List<CloudAccountProfile>, UiState<List<CloudAccountProfile>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud accounts", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal menyinkronkan cloud"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val defaultUsHub: StateFlow<UsHub> = preferences.defaultUsHubFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UsHub.NEW_YORK
    )

    val vpnState: StateFlow<VpnTunnelState> = vpnManager.state

    val vpnProfiles: StateFlow<List<VpnProfileEntity>> = vpnDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val globalProxyAddress: StateFlow<String> = preferences.globalProxyAddressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val vpnAppOnlyScope: StateFlow<Boolean> = preferences.vpnAppOnlyScopeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val totalAccountCount: StateFlow<Int> = repository.totalCountFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val allProfiles: StateFlow<List<AccountProfileEntity>> = repository.observeAllProfiles().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredProfiles: StateFlow<List<AccountProfileEntity>> =
        combine(_searchQuery, _platformFilter) { query, filter -> query to filter }
            .flatMapLatest { (query, filter) ->
                repository.observeProfiles(query, filter)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeProfile: StateFlow<AccountProfileEntity?> =
        _activeProfileId.flatMapLatest { id ->
            if (id == null) {
                kotlinx.coroutines.flow.flowOf(null)
            } else {
                repository.observeProfileById(id)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val isMultiProfileSupported: StateFlow<Boolean> = sessionManager.isMultiProfileSupportedFlow

    init {
        require(currentUserId.isNotBlank()) { "Authenticated userId is required for VaultViewModel" }
        sessionManager.warmUpAsync()
        viewModelScope.launch {
            val previousUid = preferences.lastSignedInUidFlow.first()
            if (previousUid.isNotBlank() && previousUid != currentUserId) {
                // Switching Google accounts on the same device: clear previous user's local metadata cache
                repository.clearLocalCacheOnly()
                vpnDao.deleteAll()
                preferences.setActiveProfileId(null)
            } else if (previousUid.isBlank()) {
                // First sign-in upgrade: push any existing local profiles to this user's cloud vault
                val existingLocal = repository.getAllProfilesOnce()
                if (existingLocal.isNotEmpty()) {
                    cloudRepository.batchCreateAccounts(currentUserId, existingLocal)
                }
                val existingVpns = vpnDao.getAllOnce()
                existingVpns.forEach { cloudRepository.saveVpnConfig(currentUserId, it) }
            }
            preferences.setLastSignedInUid(currentUserId)

            val hub = preferences.defaultUsHubFlow.first()
            UsRegionLock.enforceAppUsEnvironment(hub)
            val savedActiveId = preferences.activeProfileIdFlow.first()
            if (savedActiveId != null && repository.getProfileById(savedActiveId) != null) {
                _activeProfileId.value = savedActiveId
            }
        }

        // Observe cloud VPN configs and reconcile missing items locally
        viewModelScope.launch {
            cloudRepository.observeCloudVpnConfigs(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing cloud VPN configs", firestoreError ?: error)
                }
                .collect { cloudVpns ->
                    reconcileCloudVpns(cloudVpns)
                }
        }
    }

    private suspend fun reconcileCloudVpns(cloudVpns: List<CloudVpnConfig>) {
        if (cloudVpns.isEmpty()) return
        val localExisting = vpnDao.getAllOnce()
        val localConfigs = localExisting.map { it.wireGuardConfig.trim() }.toHashSet()
        cloudVpns.forEach { cloud ->
            if (!localConfigs.contains(cloud.wireGuardConfig.trim())) {
                vpnDao.insert(cloud.toLocalEntity())
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setPlatformFilter(filter: String) {
        _platformFilter.value = filter
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setGlobalUsHub(hub: UsHub) {
        viewModelScope.launch {
            preferences.setDefaultUsHub(hub)
            UsRegionLock.enforceAppUsEnvironment(hub)
            _statusMessage.value = "Lokasi US terkunci ke ${hub.displayName}"
        }
    }

    fun createSingleAccount(
        name: String,
        platformTag: String,
        usernameHint: String,
        startUrl: String,
        usHub: UsHub,
        proxyAddress: String,
        openImmediately: Boolean = false
    ) {
        viewModelScope.launch {
            val result = repository.createAccount(
                name = name,
                platformTag = platformTag,
                usernameHint = usernameHint,
                startUrl = startUrl,
                usHub = usHub,
                proxyAddress = proxyAddress
            )
            result.onSuccess { created ->
                val cloudResult = cloudRepository.createAccount(currentUserId, created)
                _statusMessage.value = if (cloudResult.isSuccess) {
                    "Akun #${created.slotNumber.toString().padStart(4, '0')} (${created.name}) dibuat & tersinkron"
                } else {
                    "Akun #${created.slotNumber.toString().padStart(4, '0')} dibuat lokal (sync pending)"
                }
                if (openImmediately) {
                    openProfileInBrowser(created)
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Gagal membuat akun"
            }
        }
    }

    fun batchCreateAccounts(
        count: Int,
        prefix: String,
        platformTag: String,
        startUrl: String,
        usHub: UsHub
    ) {
        viewModelScope.launch {
            val result = repository.batchCreateAccountsAndReturn(
                count = count,
                prefix = prefix,
                platformTag = platformTag,
                startUrl = startUrl,
                usHub = usHub
            )
            result.onSuccess { createdEntities ->
                val cloudResult = cloudRepository.batchCreateAccounts(currentUserId, createdEntities)
                _statusMessage.value = if (cloudResult.isSuccess) {
                    "${createdEntities.size} sesi akun terisolasi dibuat & tersinkron ke cloud"
                } else {
                    "${createdEntities.size} sesi akun dibuat lokal (sync cloud gagal)"
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Gagal membuat akun massal"
            }
        }
    }

    fun openProfileInBrowser(profile: AccountProfileEntity) {
        viewModelScope.launch {
            val hub = UsHub.fromId(profile.usHubId)
            UsRegionLock.enforceAppUsEnvironment(hub)
            _activeProfileId.value = profile.id
            preferences.setActiveProfileId(profile.id)
            _isBrowserOpen.value = true
        }
    }

    fun switchProfileInBrowser(profile: AccountProfileEntity) {
        openProfileInBrowser(profile)
    }

    fun closeBrowserToVault() {
        _isBrowserOpen.value = false
    }

    fun updateNavigationState(profileId: Long, url: String, title: String) {
        viewModelScope.launch {
            repository.updateNavigationState(profileId, url, title)
            repository.getProfileById(profileId)?.let { updated ->
                cloudRepository.updateProfileFields(currentUserId, updated)
            }
        }
    }

    fun saveFallbackCookies(profileId: Long, cookiesJson: String) {
        viewModelScope.launch {
            repository.saveFallbackCookies(profileId, cookiesJson)
        }
    }

    fun togglePin(profile: AccountProfileEntity) {
        viewModelScope.launch {
            val updated = profile.copy(isPinned = !profile.isPinned)
            repository.updateProfile(updated)
            cloudRepository.updateProfileFields(currentUserId, updated)
        }
    }

    fun toggleDesktopMode(profile: AccountProfileEntity) {
        viewModelScope.launch {
            val updated = profile.copy(isDesktopMode = !profile.isDesktopMode)
            repository.updateProfile(updated)
            cloudRepository.updateProfileFields(currentUserId, updated)
            _statusMessage.value = if (updated.isDesktopMode) {
                "Mode Desktop US diaktifkan"
            } else {
                "Mode Mobile US diaktifkan"
            }
        }
    }

    fun updateProfileDetails(
        profile: AccountProfileEntity,
        newName: String,
        newHint: String,
        newHub: UsHub,
        newProxy: String
    ) {
        viewModelScope.launch {
            val updated = profile.copy(
                name = newName.trim().ifEmpty { profile.name },
                usernameHint = newHint.trim(),
                usHubId = newHub.id,
                proxyAddress = newProxy.trim()
            )
            repository.updateProfile(updated)
            cloudRepository.updateProfileFields(currentUserId, updated)
            if (_activeProfileId.value == profile.id) {
                UsRegionLock.enforceAppUsEnvironment(newHub)
            }
            _statusMessage.value = "Profil #${profile.slotNumber.toString().padStart(4, '0')} diperbarui"
        }
    }

    fun clearProfileSession(profile: AccountProfileEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.Main) {
                sessionManager.clearProfileSessionData(profile.profileKey)
            }
            repository.markSessionCleared(profile.id)
            repository.getProfileById(profile.id)?.let { updated ->
                cloudRepository.updateProfileFields(currentUserId, updated)
            }
            _statusMessage.value = "Sesi & cookie ${profile.name} direset (akun lain tetap aman)"
        }
    }

    fun deleteProfile(profile: AccountProfileEntity) {
        viewModelScope.launch {
            if (_activeProfileId.value == profile.id) {
                _isBrowserOpen.value = false
                _activeProfileId.value = null
                preferences.setActiveProfileId(null)
            }
            repository.deleteAccount(profile)
            cloudRepository.deleteAccount(currentUserId, profile.profileKey)
            _statusMessage.value = "Akun ${profile.name} dihapus"
        }
    }

    fun checkPublicIpTelemetry() {
        viewModelScope.launch {
            _ipTelemetry.value = IpTelemetryState.Loading
            val result = withContext(Dispatchers.IO) {
                try {
                    val conn = (URL("https://ipwho.is/").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("Accept-Language", UsRegionLock.LOCKED_ACCEPT_LANGUAGE)
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    if (json.optBoolean("success", true)) {
                        IpTelemetryState.Loaded(
                            ip = json.optString("ip", "Unknown"),
                            country = json.optString("country", "Unknown"),
                            countryCode = json.optString("country_code", "--"),
                            city = json.optString("city", "Unknown"),
                            isp = json.optJSONObject("connection")?.optString("isp", "") ?: ""
                        )
                    } else {
                        IpTelemetryState.Error("Gagal membaca info IP jaringan")
                    }
                } catch (e: Exception) {
                    IpTelemetryState.Error(e.localizedMessage ?: "Koneksi jaringan tidak tersedia")
                }
            }
            _ipTelemetry.value = result
        }
    }

    fun setVpnAppOnlyScope(appOnly: Boolean) {
        viewModelScope.launch {
            preferences.setVpnAppOnlyScope(appOnly)
        }
    }

    fun saveGlobalProxy(proxyAddress: String) {
        viewModelScope.launch {
            val cleaned = proxyAddress.trim()
            preferences.setGlobalProxyAddress(cleaned)
            _statusMessage.value = if (cleaned.isEmpty()) {
                "Proxy US global dihapus"
            } else {
                "Proxy US global diterapkan: $cleaned"
            }
        }
    }

    fun saveVpnConfig(name: String, usHub: UsHub, rawConfig: String) {
        viewModelScope.launch {
            val parsed = vpnManager.parseAndValidateConfig(rawConfig)
            parsed.onSuccess { summary ->
                val entity = VpnProfileEntity(
                    name = name.trim().ifEmpty { "US VPN (${usHub.stateCode})" },
                    usHubId = usHub.id,
                    endpointHost = summary.endpointHost,
                    wireGuardConfig = rawConfig.trim()
                )
                vpnDao.insert(entity)
                cloudRepository.saveVpnConfig(currentUserId, entity)
                _statusMessage.value = "Config VPN ${entity.name} disimpan & tersinkron"
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Config WireGuard tidak valid"
            }
        }
    }

    fun requestConnectVpn(
        profile: VpnProfileEntity,
        onNeedPermission: (Intent) -> Unit
    ) {
        val permIntent = vpnManager.prepareVpnPermissionIntent()
        if (permIntent != null) {
            pendingVpnProfile = profile
            onNeedPermission(permIntent)
        } else {
            connectVpnInternal(profile)
        }
    }

    fun onVpnPermissionGranted() {
        val target = pendingVpnProfile ?: return
        pendingVpnProfile = null
        connectVpnInternal(target)
    }

    private fun connectVpnInternal(profile: VpnProfileEntity) {
        viewModelScope.launch {
            val appOnly = vpnAppOnlyScope.value
            val result = vpnManager.connect(profile, appOnly)
            result.onSuccess {
                vpnDao.updateLastConnected(profile.id, System.currentTimeMillis())
                preferences.setActiveVpnProfileId(profile.id)
                _statusMessage.value = "VPN US terhubung: ${profile.name}"
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Gagal menghubungkan VPN"
            }
        }
    }

    fun disconnectVpn() {
        viewModelScope.launch {
            vpnManager.disconnect()
            preferences.setActiveVpnProfileId(null)
            _statusMessage.value = "VPN diputuskan"
        }
    }

    fun deleteVpnProfile(profile: VpnProfileEntity) {
        viewModelScope.launch {
            val current = vpnManager.state.value
            if (current is VpnTunnelState.Connected && current.profileId == profile.id) {
                vpnManager.disconnect()
            }
            vpnDao.deleteById(profile.id)
            cloudRepository.deleteVpnConfig(currentUserId, profile)
            _statusMessage.value = "Config VPN ${profile.name} dihapus"
        }
    }

    private companion object {
        const val TAG = "VaultViewModel"
    }
}
