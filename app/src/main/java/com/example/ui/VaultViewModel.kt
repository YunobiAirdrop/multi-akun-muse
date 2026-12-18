package com.example.ui

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MultiAgentEngine
import com.example.data.AccountProfileEntity
import com.example.data.AccountRepository
import com.example.data.ActivityLogEntity
import com.example.data.AdminGatewayConfig
import com.example.data.AgentProfileEntity
import com.example.data.AgentProviderType
import com.example.data.AgentTaskEntity
import com.example.data.AgentTaskStatus
import com.example.data.CloudAccountProfile
import com.example.data.CloudVaultRepository
import com.example.data.CloudVpnConfig
import com.example.data.CommandCenterDao
import com.example.data.DeviceAntiCheatException
import com.example.data.DeviceLock
import com.example.data.DeviceSecurityUtil
import com.example.data.GroupMessageEntity
import com.example.data.PaymentOrder
import com.example.data.PlanTier
import com.example.data.ProfileSessionManager
import com.example.data.StorePublicConfig
import com.example.data.UiState
import com.example.data.UserVaultProfile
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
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

data class PopupAlertBanner(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val isError: Boolean = false
)

class VaultViewModel(
    private val currentUserId: String,
    private val userEmail: String,
    val deviceHash: String,
    private val repository: AccountRepository,
    private val cloudRepository: CloudVaultRepository,
    private val vpnDao: VpnProfileDao,
    private val commandCenterDao: CommandCenterDao,
    val vpnManager: WireGuardVpnManager,
    val sessionManager: ProfileSessionManager,
    private val preferences: VaultPreferences,
    private val multiAgentEngine: MultiAgentEngine = MultiAgentEngine()
) : ViewModel() {

    private var pendingVpnProfile: VpnProfileEntity? = null
    private val groupExecutionMutex = Mutex()

    val isAdminUser: Boolean = cloudRepository.isCurrentUserAdmin()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _platformFilter = MutableStateFlow("ALL")
    val platformFilter: StateFlow<String> = _platformFilter.asStateFlow()

    private val _activeProfileId = MutableStateFlow<Long?>(null)
    private val _isBrowserOpen = MutableStateFlow(false)
    val isBrowserOpen: StateFlow<Boolean> = _isBrowserOpen.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _popupAlert = MutableStateFlow<PopupAlertBanner?>(null)
    val popupAlert: StateFlow<PopupAlertBanner?> = _popupAlert.asStateFlow()

    private val _ipTelemetry = MutableStateFlow<IpTelemetryState>(IpTelemetryState.Idle)
    val ipTelemetry: StateFlow<IpTelemetryState> = _ipTelemetry.asStateFlow()

    private val _isRegisteringProfile = MutableStateFlow(false)
    val isRegisteringProfile: StateFlow<Boolean> = _isRegisteringProfile.asStateFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    private val _antiCheatLockedByUsername = MutableStateFlow<String?>(null)
    val antiCheatLockedByUsername: StateFlow<String?> = _antiCheatLockedByUsername.asStateFlow()

    private val _isAdminPanelUnlocked = MutableStateFlow(false)
    val isAdminPanelUnlocked: StateFlow<Boolean> = _isAdminPanelUnlocked.asStateFlow()

    private val _isCreatingOrder = MutableStateFlow(false)
    val isCreatingOrder: StateFlow<Boolean> = _isCreatingOrder.asStateFlow()

    private val _isAgentBusy = MutableStateFlow(false)
    val isAgentBusy: StateFlow<Boolean> = _isAgentBusy.asStateFlow()

    private val _streamingAgentText = MutableStateFlow<Pair<String, String>?>(null)
    val streamingAgentText: StateFlow<Pair<String, String>?> = _streamingAgentText.asStateFlow()

    private val _latencySamples = MutableStateFlow<List<Long>>(listOf(240L, 286L, 215L, 310L))
    val latencySamples: StateFlow<List<Long>> = _latencySamples.asStateFlow()

    // Transient RAM-only password for Kontrol HP Smart Auto-Fill (never written to disk or cloud)
    private val _transientAutoFillEmail = MutableStateFlow("")
    val transientAutoFillEmail: StateFlow<String> = _transientAutoFillEmail.asStateFlow()

    private val _transientAutoFillPassword = MutableStateFlow("")
    val transientAutoFillPassword: StateFlow<String> = _transientAutoFillPassword.asStateFlow()

    private val _transientAutoFillOtp = MutableStateFlow("")
    val transientAutoFillOtp: StateFlow<String> = _transientAutoFillOtp.asStateFlow()

    private val _transientAutoFillName = MutableStateFlow("")
    val transientAutoFillName: StateFlow<String> = _transientAutoFillName.asStateFlow()

    private val _transientAutoFillDob = MutableStateFlow("17-08-1996")
    val transientAutoFillDob: StateFlow<String> = _transientAutoFillDob.asStateFlow()

    val userProfileState: StateFlow<UiState<UserVaultProfile?>> =
        cloudRepository.observeUserProfile(currentUserId)
            .map<UserVaultProfile?, UiState<UserVaultProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user profile", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat profil vault"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val isPremiumOrAdmin: StateFlow<Boolean> = userProfileState.map { state ->
        isAdminUser || ((state as? UiState.Success)?.data?.isPremium == true)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = isAdminUser
    )

    val maxAccountQuota: StateFlow<Int> = isPremiumOrAdmin.map { premium ->
        if (premium) AccountRepository.MAX_ACCOUNTS else PlanTier.FREE.maxAccounts
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = if (isAdminUser) AccountRepository.MAX_ACCOUNTS else PlanTier.FREE.maxAccounts
    )

    val storeConfig: StateFlow<StorePublicConfig?> =
        cloudRepository.observeStoreConfig()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    val userOrders: StateFlow<List<PaymentOrder>> =
        cloudRepository.observeUserOrders(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val adminConfig: StateFlow<AdminGatewayConfig?> =
        if (isAdminUser) {
            cloudRepository.observeAdminConfig()
                .catch { emit(null) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = null
                )
        } else {
            MutableStateFlow<AdminGatewayConfig?>(null).asStateFlow()
        }

    val adminAllUsers: StateFlow<List<UserVaultProfile>> =
        if (isAdminUser) {
            cloudRepository.observeAllUsers()
                .catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = emptyList()
                )
        } else {
            MutableStateFlow<List<UserVaultProfile>>(emptyList()).asStateFlow()
        }

    val adminAllOrders: StateFlow<List<PaymentOrder>> =
        if (isAdminUser) {
            cloudRepository.observeAllOrders()
                .catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = emptyList()
                )
        } else {
            MutableStateFlow<List<PaymentOrder>>(emptyList()).asStateFlow()
        }

    val adminDeviceLocks: StateFlow<List<DeviceLock>> =
        if (isAdminUser) {
            cloudRepository.observeAllDeviceLocks()
                .catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = emptyList()
                )
        } else {
            MutableStateFlow<List<DeviceLock>>(emptyList()).asStateFlow()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    val cloudSyncState: StateFlow<UiState<List<CloudAccountProfile>>> =
        userProfileState.flatMapLatest { profileState ->
            val profile = (profileState as? UiState.Success)?.data
            if (profile == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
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
            }
        }.stateIn(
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

    val autoApproveGlobal: StateFlow<Boolean> = preferences.autoApproveGlobalFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val popupNotificationsEnabled: StateFlow<Boolean> = preferences.popupNotificationsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val freeDailyAiUsed: StateFlow<Int> = preferences.freeDailyAiCountFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val groupCollisionMode: StateFlow<String> = preferences.groupCollisionModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultPreferences.MODE_ANTI_COLLISION_QUEUE
    )

    val agents: StateFlow<List<AgentProfileEntity>> = commandCenterDao.observeAgents().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val groupMessages: StateFlow<List<GroupMessageEntity>> = commandCenterDao.observeGroupMessages().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val agentTasks: StateFlow<List<AgentTaskEntity>> = commandCenterDao.observeTasks().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activityLogs: StateFlow<List<ActivityLogEntity>> = commandCenterDao.observeActivityLogs().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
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
            if (id == null) flowOf(null) else repository.observeProfileById(id)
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
                repository.clearLocalCacheOnly()
                vpnDao.deleteAll()
                preferences.setActiveProfileId(null)
            }
            preferences.setLastSignedInUid(currentUserId)

            val hub = preferences.defaultUsHubFlow.first()
            UsRegionLock.enforceAppUsEnvironment(hub)
            val savedActiveId = preferences.activeProfileIdFlow.first()
            if (savedActiveId != null && repository.getProfileById(savedActiveId) != null) {
                _activeProfileId.value = savedActiveId
            }

            seedDefaultAgentsIfNeeded()
        }

        viewModelScope.launch {
            allProfiles.collect { list ->
                syncMuseAccountsIntoGroupAgents(list)
            }
        }

        viewModelScope.launch {
            isPremiumOrAdmin
                .flatMapLatest { premium ->
                    if (!premium) flowOf(emptyList())
                    else cloudRepository.observeCloudVpnConfigs(currentUserId)
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing cloud VPN configs", firestoreError ?: error)
                            emit(emptyList())
                        }
                }
                .collect { cloudVpns ->
                    reconcileCloudVpns(cloudVpns)
                }
        }
    }

    private suspend fun syncMuseAccountsIntoGroupAgents(profiles: List<AccountProfileEntity>) {
        if (profiles.isEmpty()) return
        val existingAgents = commandCenterDao.getAgentsOnce()
        var nextOrder = (existingAgents.maxOfOrNull { it.priorityOrder } ?: 0) + 1
        profiles.forEach { profile ->
            val alreadyLinked = existingAgents.any { it.linkedAccountProfileId == profile.id }
            if (!alreadyLinked) {
                val cleanAlias = profile.name
                    .trim()
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "")
                    .ifBlank { "Muse${profile.slotNumber}" }
                val finalName = if (existingAgents.any { it.name.equals(cleanAlias, ignoreCase = true) }) {
                    "${cleanAlias}_${profile.slotNumber}"
                } else {
                    cleanAlias
                }
                commandCenterDao.insertAgent(
                    AgentProfileEntity(
                        name = finalName,
                        roleBadge = "muse-ai",
                        providerType = AgentProviderType.GEMINI_BUILTIN,
                        modelId = "gemini-4-hydrogen",
                        systemPersona = "Akun Muse terdaftar #${profile.slotNumber} (${profile.usernameHint.ifBlank { profile.platformTag }}).",
                        linkedAccountProfileId = profile.id,
                        customTaskInstruction = "",
                        priorityOrder = nextOrder++,
                        groupParticipationEnabled = true,
                        strictMentionOnly = true,
                        isConnected = true,
                        autoApprove = profile.autoApprove,
                        avatarColorHex = profile.accentColorHex,
                        createdAt = System.currentTimeMillis(),
                        lastSyncAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private suspend fun seedDefaultAgentsIfNeeded() {
        if (commandCenterDao.getAgentCount() == 0) {
            val now = System.currentTimeMillis()
            commandCenterDao.insertAgents(
                listOf(
                    AgentProfileEntity(
                        name = "SAKEN",
                        roleBadge = "mandor",
                        providerType = AgentProviderType.GEMINI_BUILTIN,
                        modelId = "gemini-4-hydrogen",
                        systemPersona = "Mandor utama Grup Komando Muse AI. Mengoordinasi pembagian tugas akun Muse agar tidak bertabrakan.",
                        customTaskInstruction = "Koordinator utama & pembagi tugas grup komando.",
                        priorityOrder = 1,
                        groupParticipationEnabled = true,
                        strictMentionOnly = false,
                        isConnected = true,
                        lastLatencyMs = 240L,
                        localTokensUsed = 0L,
                        weeklyPercent = 0,
                        autoApprove = true,
                        avatarColorHex = 0xFF2563EB,
                        createdAt = now,
                        lastSyncAt = now
                    ),
                    AgentProfileEntity(
                        name = "Sakura",
                        roleBadge = "tester",
                        providerType = AgentProviderType.GEMINI_BUILTIN,
                        modelId = "gemini-3.5-flash-lite",
                        systemPersona = "Reviewer & editor kreatif. Menyempurnakan hasil tugas dari akun Muse lain sebelum dikirim ke BOS.",
                        customTaskInstruction = "Menyunting dan memverifikasi hasil akhir agar rapi sebelum diserahkan ke BOS.",
                        priorityOrder = 2,
                        groupParticipationEnabled = true,
                        strictMentionOnly = true,
                        isConnected = true,
                        lastLatencyMs = 190L,
                        localTokensUsed = 0L,
                        weeklyPercent = 0,
                        autoApprove = true,
                        avatarColorHex = 0xFF10B981,
                        createdAt = now,
                        lastSyncAt = now
                    )
                )
            )
            commandCenterDao.insertMessage(
                GroupMessageEntity(
                    senderId = "agent_1",
                    senderName = "SAKEN",
                    senderRole = "mandor",
                    content = "Halo BOS, Grup Komando AI Muse siap! Setiap akun Muse terdaftar otomatis masuk ke grup ini. Ketuk ikon Atur Tugas AI di atas untuk mengatur tugas masing-masing akun & urutan anti-tabrakan sesuka BOS.",
                    timestamp = now
                )
            )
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

    fun registerVaultUsername(username: String) {
        viewModelScope.launch {
            _isRegisteringProfile.value = true
            _onboardingError.value = null
            _antiCheatLockedByUsername.value = null
            val result = cloudRepository.registerUserWithAntiCheat(
                userId = currentUserId,
                username = username,
                email = userEmail,
                deviceHash = deviceHash
            )
            result.onSuccess { profile ->
                _statusMessage.value = "Selamat datang @${profile.username}! Perangkat berhasil terikat aman."
            }.onFailure { err ->
                if (err is DeviceAntiCheatException) {
                    _antiCheatLockedByUsername.value = err.boundUsername
                } else {
                    _onboardingError.value = err.localizedMessage ?: "Gagal mendaftarkan akun vault"
                }
            }
            _isRegisteringProfile.value = false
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

    fun dismissPopupAlert() {
        _popupAlert.value = null
    }

    private fun emitPopupIfEnabled(title: String, message: String, isError: Boolean = false) {
        if (popupNotificationsEnabled.value) {
            _popupAlert.value = PopupAlertBanner(
                title = title,
                message = message,
                isError = isError
            )
        }
    }

    fun setGlobalUsHub(hub: UsHub) {
        viewModelScope.launch {
            if (!isPremiumOrAdmin.value && hub != UsHub.NEW_YORK) {
                _statusMessage.value = "Hub ${hub.city} khusus Premium. Free menggunakan New York, NY."
                return@launch
            }
            preferences.setDefaultUsHub(hub)
            UsRegionLock.enforceAppUsEnvironment(hub)
            _statusMessage.value = "Lokasi US terkunci ke ${hub.displayName}"
        }
    }

    fun setAutoApproveGlobal(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoApproveGlobal(enabled)
            _statusMessage.value = if (enabled) "Auto Approve diaktifkan" else "Auto Approve dimatikan (persetujuan manual)"
        }
    }

    fun setPopupNotifications(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPopupNotifications(enabled)
        }
    }

    fun updateTransientAutoFill(
        email: String? = null,
        password: String? = null,
        otp: String? = null,
        fullName: String? = null,
        dobDdMmYyyy: String? = null
    ) {
        email?.let { _transientAutoFillEmail.value = it }
        password?.let { _transientAutoFillPassword.value = it }
        otp?.let { _transientAutoFillOtp.value = it }
        fullName?.let { _transientAutoFillName.value = it }
        dobDdMmYyyy?.let { _transientAutoFillDob.value = it }
    }

    // ==================== BROWSER ACCOUNT OPERATIONS ====================

    suspend fun createAccountDirect(
        name: String,
        platformTag: String,
        usernameHint: String,
        startUrl: String,
        usHub: UsHub,
        proxyAddress: String = "",
        customColorHex: Long? = null
    ): Result<AccountProfileEntity> {
        val premium = isPremiumOrAdmin.value
        val limit = if (premium) AccountRepository.MAX_ACCOUNTS else PlanTier.FREE.maxAccounts
        val effectiveHub = if (premium) usHub else UsHub.NEW_YORK
        val effectiveProxy = if (premium) proxyAddress else ""

        val result = repository.createAccount(
            name = name,
            platformTag = platformTag,
            usernameHint = usernameHint,
            startUrl = startUrl,
            usHub = effectiveHub,
            proxyAddress = effectiveProxy,
            maxAllowedAccounts = limit,
            customColorHex = customColorHex
        )
        result.onSuccess { created ->
            cloudRepository.createAccount(currentUserId, created)
            logActivity(
                category = "OTP",
                title = "Akun #${created.slotNumber} dibuat (${created.platformTag})",
                detail = "${created.name} • ${created.usernameHint.ifBlank { "Tanpa email" }}"
            )
        }
        return result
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
            val result = createAccountDirect(
                name = name,
                platformTag = platformTag,
                usernameHint = usernameHint,
                startUrl = startUrl,
                usHub = usHub,
                proxyAddress = proxyAddress
            )
            result.onSuccess { created ->
                _statusMessage.value = "Akun #${created.slotNumber.toString().padStart(4, '0')} (${created.name}) dibuat & tersinkron"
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
            if (!isPremiumOrAdmin.value) {
                _statusMessage.value = "Buat Massal hanya tersedia untuk paket Premium (Rp 50.000 sekali bayar)."
                return@launch
            }
            val result = repository.batchCreateAccountsAndReturn(
                count = count,
                prefix = prefix,
                platformTag = platformTag,
                startUrl = startUrl,
                usHub = usHub,
                maxAllowedAccounts = AccountRepository.MAX_ACCOUNTS
            )
            result.onSuccess { createdEntities ->
                val cloudResult = cloudRepository.batchCreateAccounts(currentUserId, createdEntities)
                logActivity(
                    category = "QUOTA",
                    title = "Buat Massal ${createdEntities.size} Akun $platformTag",
                    detail = "Hub ${usHub.displayName}"
                )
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

    fun importAccountsFromBackupText(rawBackup: String) {
        viewModelScope.launch {
            val lines = rawBackup.lines().map { it.trim() }.filter { it.startsWith("#") }
            if (lines.isEmpty()) {
                _statusMessage.value = "Format backup tidak dikenali. Tempel hasil ekspor USVault."
                return@launch
            }
            val premium = isPremiumOrAdmin.value
            val limit = if (premium) AccountRepository.MAX_ACCOUNTS else PlanTier.FREE.maxAccounts
            var imported = 0
            lines.forEach { line ->
                val cols = line.split("|").map { it.trim() }
                if (cols.size >= 3) {
                    val platform = cols.getOrNull(1).orEmpty().ifBlank { "Muse AI" }
                    val name = cols.getOrNull(2).orEmpty().ifBlank { "Impor Akun" }
                    val hint = cols.getOrNull(3).orEmpty().let { if (it == "-") "" else it }
                    val hub = if (premium) UsHub.fromId(cols.getOrNull(4)) else UsHub.NEW_YORK
                    val url = cols.getOrNull(5).orEmpty()
                    val res = repository.createAccount(
                        name = name,
                        platformTag = platform,
                        usernameHint = hint,
                        startUrl = url,
                        usHub = hub,
                        maxAllowedAccounts = limit
                    )
                    res.onSuccess { entity ->
                        cloudRepository.createAccount(currentUserId, entity)
                        imported++
                    }
                }
            }
            _statusMessage.value = if (imported > 0) {
                "$imported akun berhasil diimpor ke vault terisolasi"
            } else {
                "Tidak ada slot tersedia untuk mengimpor akun baru"
            }
        }
    }

    fun updateProfileVmAndQuota(
        profileId: Long,
        vmId: String,
        weeklyPercent: Int,
        extraTokensLabel: String = ""
    ) {
        viewModelScope.launch {
            repository.updateVmQuotaInfo(profileId, vmId, weeklyPercent, extraTokensLabel)
            repository.getProfileById(profileId)?.let { updated ->
                cloudRepository.updateProfileFields(currentUserId, updated)
            }
            logActivity(
                category = "QUOTA",
                title = "Cek Kuota Akun #$profileId",
                detail = "Terpakai $weeklyPercent% • VM: ${vmId.ifBlank { "Siap" }}"
            )
            emitPopupIfEnabled(
                title = "Kuota Diperbarui",
                message = "Terpakai $weeklyPercent% Weekly${if (vmId.isNotBlank()) " • VM $vmId" else ""}"
            )
        }
    }

    fun toggleProfileAutoApprove(profile: AccountProfileEntity) {
        viewModelScope.launch {
            val next = !profile.autoApprove
            repository.updateAutoApprove(profile.id, next)
            _statusMessage.value = "${profile.name}: Auto Approve ${if (next) "Aktif" else "Nonaktif"}"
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
            if (!isPremiumOrAdmin.value) {
                _statusMessage.value = "Mode Desktop US adalah fitur Premium (Rp 50.000 sekali bayar)."
                return@launch
            }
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
            val premium = isPremiumOrAdmin.value
            val effectiveHub = if (premium) newHub else UsHub.fromId(profile.usHubId)
            val effectiveProxy = if (premium) newProxy.trim() else ""
            val updated = profile.copy(
                name = newName.trim().ifEmpty { profile.name },
                usernameHint = newHint.trim(),
                usHubId = effectiveHub.id,
                proxyAddress = effectiveProxy
            )
            repository.updateProfile(updated)
            cloudRepository.updateProfileFields(currentUserId, updated)
            if (_activeProfileId.value == profile.id) {
                UsRegionLock.enforceAppUsEnvironment(effectiveHub)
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
            commandCenterDao.getAgentByLinkedAccountId(profile.id)?.let { linkedAgent ->
                commandCenterDao.deleteAgent(linkedAgent.id)
            }
            cloudRepository.deleteAccount(currentUserId, profile.profileKey)
            _statusMessage.value = "Akun ${profile.name} dihapus"
        }
    }

    fun buildVaultExportText(): String {
        val list = allProfiles.value
        if (list.isEmpty()) return "Belum ada akun di USVault."
        return buildString {
            appendLine("=== USVault Backup (${list.size} Akun) ===")
            list.forEach { item ->
                appendLine("#${item.slotNumber.toString().padStart(4, '0')} | ${item.platformTag} | ${item.name} | ${item.usernameHint.ifBlank { "-" }} | ${item.usHubId.uppercase()} | ${item.lastUrl}")
            }
        }
    }

    // ==================== MULTI-AGENT COMMAND CENTER ====================

    fun addOrConnectAgent(
        name: String,
        roleBadge: String,
        providerType: String,
        modelId: String,
        endpointUrl: String,
        apiKey: String,
        systemPersona: String,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val premium = isPremiumOrAdmin.value
            val currentAgents = commandCenterDao.getAgentsOnce()
            if (!premium) {
                if (providerType == AgentProviderType.OPENAI_COMPATIBLE) {
                    _statusMessage.value = "Koneksi API Eksternal (OpenAI/DeepSeek/OpenRouter) khusus paket Premium."
                    return@launch
                }
                if (currentAgents.count { it.isConnected } >= FREE_MAX_ACTIVE_AGENTS) {
                    _statusMessage.value = "User Gratis hanya dapat mengaktifkan $FREE_MAX_ACTIVE_AGENTS AI Agent. Upgrade Premium untuk Multi-Agent Unlimited!"
                    return@launch
                }
            }
            val cleanName = name.trim().replace(Regex("\\s+"), "_").ifEmpty { "Agent #${currentAgents.size + 1}" }
            val nextOrder = (currentAgents.maxOfOrNull { it.priorityOrder } ?: 0) + 1
            val entity = AgentProfileEntity(
                name = cleanName,
                roleBadge = roleBadge.trim().ifEmpty { "agent" },
                providerType = providerType,
                modelId = modelId.trim().ifEmpty {
                    if (providerType == AgentProviderType.GEMINI_BUILTIN) "gemini-4-hydrogen" else "gpt-4o-mini"
                },
                endpointUrl = endpointUrl.trim(),
                apiKey = apiKey.trim(),
                systemPersona = systemPersona.trim(),
                customTaskInstruction = systemPersona.trim(),
                priorityOrder = nextOrder,
                groupParticipationEnabled = true,
                strictMentionOnly = false,
                isConnected = true,
                autoApprove = autoApproveGlobal.value,
                avatarColorHex = colorHex
            )
            commandCenterDao.insertAgent(entity)
            logActivity("AGENT", "Agent @$cleanName terhubung", "${entity.providerType} • ${entity.modelId}")
            _statusMessage.value = "Agent @$cleanName ($modelId) siap di Group Chat!"
        }
    }

    fun toggleAgentAutoApprove(agent: AgentProfileEntity) {
        viewModelScope.launch {
            val next = !agent.autoApprove
            commandCenterDao.updateAgentAutoApprove(agent.id, next)
        }
    }

    fun deleteAgent(agent: AgentProfileEntity) {
        viewModelScope.launch {
            commandCenterDao.deleteAgent(agent.id)
            _statusMessage.value = "Agent @${agent.name} dihapus"
        }
    }

    fun setGroupCollisionMode(mode: String) {
        viewModelScope.launch {
            preferences.setGroupCollisionMode(mode)
            _statusMessage.value = if (mode == VaultPreferences.MODE_STRICT_MENTION_ONLY) {
                "Mode Ketat @Mention aktif: hanya akun Muse yang ditag yang menjawab"
            } else {
                "Mode Antrean Anti-Tabrakan aktif: tiap akun Muse berjalan berurutan sesuai giliran"
            }
        }
    }

    fun updateAgentCustomization(
        agent: AgentProfileEntity,
        newName: String,
        newRoleBadge: String,
        newCustomTaskInstruction: String,
        newPriorityOrder: Int,
        groupParticipationEnabled: Boolean,
        strictMentionOnly: Boolean
    ) {
        viewModelScope.launch {
            val cleanName = newName.trim().replace(Regex("\\s+"), "_").ifBlank { agent.name }
            val updated = agent.copy(
                name = cleanName,
                roleBadge = newRoleBadge.trim().ifBlank { agent.roleBadge },
                customTaskInstruction = newCustomTaskInstruction.trim(),
                priorityOrder = newPriorityOrder.coerceIn(1, 999),
                groupParticipationEnabled = groupParticipationEnabled,
                strictMentionOnly = strictMentionOnly
            )
            commandCenterDao.updateAgent(updated)
            logActivity(
                category = "AGENT",
                title = "Aturan @${updated.name} diperbarui",
                detail = "Urutan #${updated.priorityOrder} • ${updated.customTaskInstruction.ifBlank { updated.roleBadge }}"
            )
            _statusMessage.value = "Tugas & aturan @${updated.name} (Urutan #${updated.priorityOrder}) disimpan"
        }
    }

    fun openLinkedAccountByProfileId(profileId: Long) {
        viewModelScope.launch {
            val profile = repository.getProfileById(profileId)
            if (profile != null) {
                openProfileInBrowser(profile)
            } else {
                _statusMessage.value = "Akun Muse terhubung tidak ditemukan di vault"
            }
        }
    }

    fun sendGroupChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isAgentBusy.value) return

        viewModelScope.launch {
            groupExecutionMutex.withLock {
                val premium = isPremiumOrAdmin.value
                val allAgents = commandCenterDao.getAgentsOnce()
                val participatingAgents = allAgents.filter { it.groupParticipationEnabled && it.isConnected }
                val availableAgents = if (premium) participatingAgents else participatingAgents.take(FREE_MAX_ACTIVE_AGENTS)
                if (availableAgents.isEmpty()) {
                    _statusMessage.value = "Belum ada akun Muse AI aktif di grup. Aktifkan di Atur Tugas AI atau Connect."
                    return@withLock
                }

                if (!premium) {
                    val usedToday = preferences.getFreeDailyAiCountOnce()
                    if (usedToday >= FREE_DAILY_AI_LIMIT) {
                        _statusMessage.value = "Batas chat AI Gratis ($FREE_DAILY_AI_LIMIT perintah/hari) tercapai. Upgrade Premium Rp 50.000 untuk Unlimited!"
                        return@withLock
                    }
                }

                commandCenterDao.insertMessage(
                    GroupMessageEntity(
                        senderId = "BOS",
                        senderName = "BOS",
                        senderRole = "bos",
                        isUser = true,
                        content = text
                    )
                )

                val mentionedTargets = parseChainTargets(text, participatingAgents)
                if (mentionedTargets.size >= 2) {
                    if (!premium) {
                        commandCenterDao.insertMessage(
                            GroupMessageEntity(
                                senderId = "SYSTEM",
                                senderName = "Sistem",
                                senderRole = "sistem",
                                isSystem = true,
                                content = "Antrean Anti-Tabrakan multi-akun (${mentionedTargets.joinToString(" → ") { "@${it.name}" }}) adalah fitur Premium Rp 50.000."
                            )
                        )
                        _statusMessage.value = "Multi-Agent berantai khusus Premium. Upgrade ke PRO!"
                        return@withLock
                    }
                    // Sort strictly by user-defined mention order or anti-collision priority
                    val ordered = if (groupCollisionMode.value == VaultPreferences.MODE_ANTI_COLLISION_QUEUE) {
                        mentionedTargets.sortedBy { it.priorityOrder }
                    } else {
                        mentionedTargets
                    }
                    executeChainedTask(
                        userTitle = text.take(80),
                        orderedAgents = ordered,
                        initialPrompt = text
                    )
                } else {
                    val explicitMention = Regex("@([a-zA-Z0-9_\\-]+)").find(text)?.groupValues?.getOrNull(1)
                    val targetAgent = mentionedTargets.firstOrNull() ?: run {
                        if (explicitMention != null) {
                            val lockedOrMuted = allAgents.firstOrNull { it.name.equals(explicitMention, ignoreCase = true) }
                            if (lockedOrMuted != null && !lockedOrMuted.groupParticipationEnabled) {
                                commandCenterDao.insertMessage(
                                    GroupMessageEntity(
                                        senderId = "SYSTEM",
                                        senderName = "Sistem",
                                        senderRole = "sistem",
                                        isSystem = true,
                                        content = "@${lockedOrMuted.name} sedang di-Mute dari grup. Aktifkan lagi di Atur Tugas AI."
                                    )
                                )
                                return@withLock
                            }
                            if (lockedOrMuted != null && !premium) {
                                commandCenterDao.insertMessage(
                                    GroupMessageEntity(
                                        senderId = "SYSTEM",
                                        senderName = "Sistem",
                                        senderRole = "sistem",
                                        isSystem = true,
                                        content = "@${lockedOrMuted.name} membutuhkan paket Premium untuk Multi-Akun AI."
                                    )
                                )
                                return@withLock
                            }
                            if (lockedOrMuted == null) {
                                val speaker = availableAgents.first()
                                commandCenterDao.insertMessage(
                                    GroupMessageEntity(
                                        senderId = "agent_${speaker.id}",
                                        senderName = speaker.name,
                                        senderRole = speaker.roleBadge,
                                        content = "@$explicitMention belum terdaftar di grup komando, Bos. Daftarkan akun Muse atau atur di Connect!",
                                        chainTaskId = speaker.linkedAccountProfileId
                                    )
                                )
                                return@withLock
                            }
                        }
                        if (groupCollisionMode.value == VaultPreferences.MODE_STRICT_MENTION_ONLY) {
                            val eligibleDefault = availableAgents.firstOrNull { !it.strictMentionOnly }
                            if (eligibleDefault == null) {
                                commandCenterDao.insertMessage(
                                    GroupMessageEntity(
                                        senderId = "SYSTEM",
                                        senderName = "Sistem",
                                        senderRole = "sistem",
                                        isSystem = true,
                                        content = "Mode Ketat @Mention aktif: ketik @NamaAkunMuse agar AI yang dituju merespons tanpa bertabrakan."
                                    )
                                )
                                return@withLock
                            }
                            eligibleDefault
                        } else {
                            // Anti-collision: pick lowest priorityOrder non-mention-only agent (or first available)
                            availableAgents.firstOrNull { !it.strictMentionOnly } ?: availableAgents.first()
                        }
                    }
                    executeSingleAgentReply(targetAgent, text, countAgainstFreeQuota = !premium)
                }
            }
        }
    }

    private fun parseChainTargets(prompt: String, allAgents: List<AgentProfileEntity>): List<AgentProfileEntity> {
        val mentions = Regex("@([a-zA-Z0-9_\\-]+)").findAll(prompt)
            .map { it.groupValues[1] }
            .toList()
        val matched = mutableListOf<AgentProfileEntity>()
        mentions.forEach { token ->
            val found = allAgents.firstOrNull { it.name.equals(token, ignoreCase = true) }
            if (found != null && matched.none { it.id == found.id }) {
                matched.add(found)
            }
        }
        return matched
    }

    private suspend fun executeSingleAgentReply(
        agent: AgentProfileEntity,
        prompt: String,
        countAgainstFreeQuota: Boolean
    ) {
        _isAgentBusy.value = true
        val history = commandCenterDao.getRecentMessagesOnce(14).reversed()
        val result = multiAgentEngine.runAgentPrompt(
            agent = agent,
            userPrompt = prompt,
            roomHistory = history,
            onStreamingChunk = { partial ->
                _streamingAgentText.value = agent.name to partial
            }
        )
        _streamingAgentText.value = null

        result.onSuccess { completion ->
            if (countAgainstFreeQuota) {
                preferences.incrementFreeDailyAiUsage()
            }
            recordAgentMetrics(agent, completion.latencyMs, completion.tokensEstimated, connected = true)
            commandCenterDao.insertMessage(
                GroupMessageEntity(
                    senderId = "agent_${agent.id}",
                    senderName = agent.name,
                    senderRole = agent.roleBadge,
                    content = completion.replyText,
                    latencyMs = completion.latencyMs
                )
            )
            logActivity(
                category = "AGENT",
                title = "${agent.name} membalas BOS",
                detail = "${completion.usedModelId} • ${completion.tokensEstimated} token",
                latencyMs = completion.latencyMs
            )
            emitPopupIfEnabled(agent.name, completion.replyText.take(110))
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Gagal menghubungi ${agent.name}"
            recordAgentMetrics(agent, 0L, 0L, connected = false)
            commandCenterDao.insertMessage(
                GroupMessageEntity(
                    senderId = "SYSTEM",
                    senderName = "Sistem",
                    senderRole = "sistem",
                    isSystem = true,
                    content = "Error dari ${agent.name}: $msg"
                )
            )
            emitPopupIfEnabled("Gagal: ${agent.name}", msg, isError = true)
        }
        _isAgentBusy.value = false
    }

    fun startExplicitChainTask(
        title: String,
        agentIds: List<Long>,
        initialPrompt: String
    ) {
        viewModelScope.launch {
            if (!isPremiumOrAdmin.value) {
                _statusMessage.value = "Tugas Berantai adalah fitur Premium Rp 50.000 sekali bayar."
                return@launch
            }
            val all = commandCenterDao.getAgentsOnce()
            val selected = agentIds.mapNotNull { id -> all.firstOrNull { it.id == id } }
            if (selected.isEmpty() || initialPrompt.isBlank()) {
                _statusMessage.value = "Pilih minimal 1 agent dan isi instruksi tugas."
                return@launch
            }
            commandCenterDao.insertMessage(
                GroupMessageEntity(
                    senderId = "BOS",
                    senderName = "BOS",
                    senderRole = "bos",
                    isUser = true,
                    content = initialPrompt
                )
            )
            executeChainedTask(
                userTitle = title.ifBlank { initialPrompt.take(70) },
                orderedAgents = selected,
                initialPrompt = initialPrompt
            )
        }
    }

    private suspend fun executeChainedTask(
        userTitle: String,
        orderedAgents: List<AgentProfileEntity>,
        initialPrompt: String
    ) {
        val total = orderedAgents.size
        val summary = orderedAgents.joinToString(" → ") { it.name }
        val taskId = commandCenterDao.insertTask(
            AgentTaskEntity(
                title = userTitle,
                chainSummary = summary,
                status = AgentTaskStatus.RUNNING,
                currentStep = 1,
                totalSteps = total
            )
        )

        commandCenterDao.insertMessage(
            GroupMessageEntity(
                senderId = "SYSTEM",
                senderName = "Sistem",
                senderRole = "sistem",
                isSystem = true,
                chainTaskId = taskId,
                content = "Tugas dibuat: Rantai $summary • $total langkah ($summary). Ketuk Tugas & Laporan untuk memantau."
            )
        )

        continueChainFromStep(
            taskId = taskId,
            orderedAgents = orderedAgents,
            startIndex = 0,
            currentInput = initialPrompt,
            originalGoal = initialPrompt
        )
    }

    fun approvePendingTaskStep(task: AgentTaskEntity) {
        viewModelScope.launch {
            if (_isAgentBusy.value) return@launch
            val all = commandCenterDao.getAgentsOnce()
            val remainingIds = task.remainingChainIdsCsv
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }
            val agentsQueue = remainingIds.mapNotNull { id -> all.firstOrNull { it.id == id } }
            if (agentsQueue.isEmpty()) return@launch
            continueChainFromStep(
                taskId = task.id,
                orderedAgents = agentsQueue,
                startIndex = 0,
                currentInput = task.pendingPromptForNextStep,
                originalGoal = task.title
            )
        }
    }

    private suspend fun continueChainFromStep(
        taskId: Long,
        orderedAgents: List<AgentProfileEntity>,
        startIndex: Int,
        currentInput: String,
        originalGoal: String
    ) {
        _isAgentBusy.value = true
        var rollingText = currentInput
        val existingTask = commandCenterDao.getTaskById(taskId)
        val totalSteps = existingTask?.totalSteps ?: orderedAgents.size
        val stepOffset = (totalSteps - orderedAgents.size).coerceAtLeast(0)

        for (i in startIndex until orderedAgents.size) {
            val agent = orderedAgents[i]
            val stepNumber = stepOffset + i + 1

            // Check Auto Approve gate for steps > 1
            if (stepNumber > 1 && !(autoApproveGlobal.value && agent.autoApprove)) {
                val remainingCsv = orderedAgents.drop(i).joinToString(",") { it.id.toString() }
                commandCenterDao.getTaskById(taskId)?.let { cur ->
                    commandCenterDao.updateTask(
                        cur.copy(
                            status = AgentTaskStatus.AWAITING_APPROVAL,
                            currentStep = stepNumber,
                            pendingPromptForNextStep = rollingText,
                            pendingAgentId = agent.id,
                            remainingChainIdsCsv = remainingCsv,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                commandCenterDao.insertMessage(
                    GroupMessageEntity(
                        senderId = "SYSTEM",
                        senderName = "Sistem",
                        senderRole = "sistem",
                        isSystem = true,
                        chainTaskId = taskId,
                        content = "Menunggu persetujuan BOS untuk langkah $stepNumber/$totalSteps (${agent.name}). Ketuk Tugas & Laporan atau aktifkan Auto Approve."
                    )
                )
                _isAgentBusy.value = false
                return
            }

            commandCenterDao.getTaskById(taskId)?.let { cur ->
                commandCenterDao.updateTask(
                    cur.copy(
                        status = AgentTaskStatus.RUNNING,
                        currentStep = stepNumber,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }

            commandCenterDao.insertMessage(
                GroupMessageEntity(
                    senderId = "SYSTEM",
                    senderName = "Sistem",
                    senderRole = "sistem",
                    isSystem = true,
                    chainTaskId = taskId,
                    content = "Tugas berantai: langkah $stepNumber/$totalSteps ${agent.name} berjalan…"
                )
            )

            val stepPrompt = if (stepNumber == 1) {
                rollingText
            } else {
                """
                Ini adalah tugas berantai langkah $stepNumber/$totalSteps untuk tujuan awal BOS: "$originalGoal".
                Berikut hasil dari agent sebelumnya:
                ---
                $rollingText
                ---
                Jalankan bagian tugasmu (${agent.roleBadge}) dan berikan hasil terbaik yang siap diteruskan atau dikirim ke BOS.
                """.trimIndent()
            }

            val history = commandCenterDao.getRecentMessagesOnce(12).reversed()
            val res = multiAgentEngine.runAgentPrompt(
                agent = agent,
                userPrompt = stepPrompt,
                roomHistory = history,
                onStreamingChunk = { partial ->
                    _streamingAgentText.value = agent.name to partial
                }
            )
            _streamingAgentText.value = null

            val completion = res.getOrElse { err ->
                val msg = err.localizedMessage ?: "Gagal pada langkah $stepNumber"
                commandCenterDao.getTaskById(taskId)?.let { cur ->
                    commandCenterDao.updateTask(
                        cur.copy(
                            status = AgentTaskStatus.FAILED,
                            resultSummary = msg,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                commandCenterDao.insertMessage(
                    GroupMessageEntity(
                        senderId = "SYSTEM",
                        senderName = "Sistem",
                        senderRole = "sistem",
                        isSystem = true,
                        chainTaskId = taskId,
                        content = "Rantai berhenti di langkah $stepNumber/$totalSteps (${agent.name}): $msg"
                    )
                )
                _isAgentBusy.value = false
                return
            }

            recordAgentMetrics(agent, completion.latencyMs, completion.tokensEstimated, connected = true)
            rollingText = completion.replyText
            commandCenterDao.insertMessage(
                GroupMessageEntity(
                    senderId = "agent_${agent.id}",
                    senderName = agent.name,
                    senderRole = agent.roleBadge,
                    content = completion.replyText,
                    chainTaskId = taskId,
                    latencyMs = completion.latencyMs
                )
            )
        }

        commandCenterDao.getTaskById(taskId)?.let { cur ->
            commandCenterDao.updateTask(
                cur.copy(
                    status = AgentTaskStatus.COMPLETED,
                    currentStep = totalSteps,
                    resultSummary = rollingText,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        logActivity(
            category = "CHAIN",
            title = "Tugas Berantai Selesai ($totalSteps/$totalSteps)",
            detail = originalGoal.take(100)
        )
        emitPopupIfEnabled("Tugas Berantai Selesai", "Rantai ${existingTask?.chainSummary ?: ""} selesai diproses.")
        _isAgentBusy.value = false
    }

    fun broadcastPromptToAllAgents(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isAgentBusy.value) return
        viewModelScope.launch {
            groupExecutionMutex.withLock {
                if (!isPremiumOrAdmin.value) {
                    _statusMessage.value = "Broadcast ke semua AI Muse adalah fitur Premium Rp 50.000."
                    return@withLock
                }
                val activeAgents = commandCenterDao.getAgentsOnce()
                    .filter { it.isConnected && it.groupParticipationEnabled }
                if (activeAgents.isEmpty()) {
                    _statusMessage.value = "Tidak ada akun Muse AI aktif untuk Broadcast."
                    return@withLock
                }
                _isAgentBusy.value = true
                commandCenterDao.insertMessage(
                    GroupMessageEntity(
                        senderId = "BOS",
                        senderName = "BOS",
                        senderRole = "bos",
                        isUser = true,
                        content = "[BROADCAST] $clean"
                    )
                )
                if (groupCollisionMode.value == VaultPreferences.MODE_ANTI_COLLISION_QUEUE) {
                    // Anti-collision queue: run sequentially according to priorityOrder
                    activeAgents.forEach { agent ->
                        val history = commandCenterDao.getRecentMessagesOnce(10).reversed()
                        val res = multiAgentEngine.runAgentPrompt(
                            agent = agent,
                            userPrompt = clean,
                            roomHistory = history,
                            onStreamingChunk = { partial ->
                                _streamingAgentText.value = agent.name to partial
                            }
                        )
                        _streamingAgentText.value = null
                        res.onSuccess { completion ->
                            recordAgentMetrics(agent, completion.latencyMs, completion.tokensEstimated, true)
                            commandCenterDao.insertMessage(
                                GroupMessageEntity(
                                    senderId = "agent_${agent.id}",
                                    senderName = agent.name,
                                    senderRole = agent.roleBadge,
                                    content = completion.replyText,
                                    latencyMs = completion.latencyMs
                                )
                            )
                        }.onFailure { err ->
                            recordAgentMetrics(agent, 0L, 0L, false)
                            commandCenterDao.insertMessage(
                                GroupMessageEntity(
                                    senderId = "SYSTEM",
                                    senderName = "Sistem",
                                    senderRole = "sistem",
                                    isSystem = true,
                                    content = "[Broadcast ${agent.name} gagal]: ${err.localizedMessage ?: "Error"}"
                                )
                            )
                        }
                    }
                } else {
                    val history = commandCenterDao.getRecentMessagesOnce(10).reversed()
                    coroutineScope {
                        activeAgents.map { agent ->
                            async {
                                val res = multiAgentEngine.runAgentPrompt(agent, clean, history)
                                res.onSuccess { completion ->
                                    recordAgentMetrics(agent, completion.latencyMs, completion.tokensEstimated, true)
                                    commandCenterDao.insertMessage(
                                        GroupMessageEntity(
                                            senderId = "agent_${agent.id}",
                                            senderName = agent.name,
                                            senderRole = agent.roleBadge,
                                            content = completion.replyText,
                                            latencyMs = completion.latencyMs
                                        )
                                    )
                                }.onFailure { err ->
                                    recordAgentMetrics(agent, 0L, 0L, false)
                                    commandCenterDao.insertMessage(
                                        GroupMessageEntity(
                                            senderId = "SYSTEM",
                                            senderName = "Sistem",
                                            senderRole = "sistem",
                                            isSystem = true,
                                            content = "[Broadcast ${agent.name} gagal]: ${err.localizedMessage ?: "Error"}"
                                        )
                                    )
                                }
                            }
                        }.awaitAll()
                    }
                }
                logActivity("BROADCAST", "Broadcast ke ${activeAgents.size} AI Muse", clean.take(100))
                emitPopupIfEnabled("Broadcast Selesai", "${activeAgents.size} AI Muse telah membalas di Grup Komando.")
                _isAgentBusy.value = false
            }
        }
    }

    fun syncAllAgentsQuota() {
        viewModelScope.launch {
            val all = commandCenterDao.getAgentsOnce()
            val now = System.currentTimeMillis()
            all.forEach { agent ->
                commandCenterDao.updateAgent(agent.copy(lastSyncAt = now))
            }
            logActivity("QUOTA", "Sync Kuota ${all.size} Agent & ${allProfiles.value.size} Akun", "Sinkronisasi selesai")
            _statusMessage.value = "Sync kuota selesai (${all.size} agent, ${allProfiles.value.size} akun)"
        }
    }

    private suspend fun recordAgentMetrics(
        agent: AgentProfileEntity,
        latencyMs: Long,
        tokensDelta: Long,
        connected: Boolean
    ) {
        if (latencyMs > 0L) {
            _latencySamples.value = (_latencySamples.value + latencyMs).takeLast(14)
        }
        val nextWeekly = ((agent.localTokensUsed + tokensDelta) / 500L).toInt().coerceIn(0, 100)
        commandCenterDao.recordAgentTelemetry(
            id = agent.id,
            latencyMs = latencyMs,
            tokensDelta = tokensDelta,
            weeklyPercent = nextWeekly,
            connected = connected,
            syncAt = System.currentTimeMillis()
        )
    }

    private suspend fun logActivity(
        category: String,
        title: String,
        detail: String,
        latencyMs: Long = 0L
    ) {
        commandCenterDao.insertActivityLog(
            ActivityLogEntity(
                category = category,
                title = title,
                detail = detail,
                latencyMs = latencyMs
            )
        )
    }

    // ==================== NETWORK, VPN & PROXY ====================

    fun checkPublicIpTelemetry() {
        viewModelScope.launch {
            _ipTelemetry.value = IpTelemetryState.Loading
            val started = System.currentTimeMillis()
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
            val elapsed = System.currentTimeMillis() - started
            if (result is IpTelemetryState.Loaded) {
                _latencySamples.value = (_latencySamples.value + elapsed).takeLast(14)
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
            if (!isPremiumOrAdmin.value) {
                _statusMessage.value = "Proxy US & VPN adalah fitur Premium."
                return@launch
            }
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
            if (!isPremiumOrAdmin.value) {
                _statusMessage.value = "WireGuard VPN US adalah fitur Premium."
                return@launch
            }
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
        if (!isPremiumOrAdmin.value) {
            _statusMessage.value = "WireGuard VPN US membutuhkan paket Premium."
            return
        }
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

    // ==================== PREMIUM CHECKOUT ====================

    fun submitPremiumOrder(paymentNote: String, onOrderCreated: (PaymentOrder) -> Unit = {}) {
        viewModelScope.launch {
            _isCreatingOrder.value = true
            val profile = (userProfileState.value as? UiState.Success)?.data
            val provider = storeConfig.value?.gatewayProvider ?: "QRIS / Transfer"
            val result = cloudRepository.createPremiumOrder(
                userId = currentUserId,
                username = profile?.username ?: "member",
                email = userEmail,
                gatewayProvider = provider,
                paymentNote = paymentNote
            )
            result.onSuccess { order ->
                _statusMessage.value = "Pesanan ${order.referenceCode} dibuat! Menunggu konfirmasi gateway/admin."
                onOrderCreated(order)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Gagal membuat pesanan Premium"
            }
            _isCreatingOrder.value = false
        }
    }

    fun checkGatewayStatus(order: PaymentOrder) {
        viewModelScope.launch {
            val url = storeConfig.value?.checkoutUrl.orEmpty()
            if (url.isBlank()) {
                _statusMessage.value = "Pesanan ${order.referenceCode} berstatus ${order.status}. Menunggu persetujuan Admin atau webhook backend."
                return@launch
            }
            val result = cloudRepository.checkGatewayOrderStatus(url, order.referenceCode)
            result.onSuccess { msg ->
                _statusMessage.value = "Status Gateway: $msg"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Belum dapat menghubungi endpoint gateway"
            }
        }
    }

    // ==================== ADMIN PANEL ====================

    fun setupAdminPasscode(username: String, passcode: String) {
        viewModelScope.launch {
            if (!isAdminUser) return@launch
            val result = cloudRepository.saveAdminPasscodeAndDefaults(
                adminUsername = username,
                rawPasscode = passcode,
                existingConfig = adminConfig.value
            )
            result.onSuccess {
                _isAdminPanelUnlocked.value = true
                _statusMessage.value = "Passcode Panel Admin @${it.adminUsername} disimpan & dibuka"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Gagal menyimpan passcode admin"
            }
        }
    }

    fun verifyAndUnlockAdminPanel(usernameInput: String, passcodeInput: String): Boolean {
        if (!isAdminUser) return false
        val cfg = adminConfig.value ?: return false
        val userMatch = usernameInput.trim().equals(cfg.adminUsername.trim(), ignoreCase = true)
        val computedHash = DeviceSecurityUtil.sha256WithSalt(cfg.passcodeSalt, passcodeInput)
        val passMatch = DeviceSecurityUtil.constantTimeEquals(computedHash, cfg.passcodeHash)
        if (userMatch && passMatch) {
            _isAdminPanelUnlocked.value = true
            return true
        }
        _statusMessage.value = "Username atau password panel admin salah."
        return false
    }

    fun lockAdminPanel() {
        _isAdminPanelUnlocked.value = false
    }

    fun saveGatewaySettings(
        adminUsername: String,
        provider: String,
        apiEndpointUrl: String,
        merchantId: String,
        gatewayApiToken: String,
        webhookVerifyUrl: String,
        clientKey: String,
        checkoutUrl: String,
        qrisOrBankInfo: String,
        premiumPriceIdr: Long,
        gatewayEnabled: Boolean
    ) {
        viewModelScope.launch {
            if (!isAdminUser) return@launch
            val existing = adminConfig.value ?: return@launch
            val nextAdmin = existing.copy(
                adminUsername = adminUsername.trim().ifEmpty { existing.adminUsername },
                gatewayProvider = provider.trim().ifEmpty { "Midtrans" },
                apiEndpointUrl = apiEndpointUrl.trim(),
                merchantId = merchantId.trim(),
                gatewayApiToken = gatewayApiToken.trim(),
                webhookVerifyUrl = webhookVerifyUrl.trim()
            )
            val nextStore = StorePublicConfig(
                gatewayProvider = provider.trim().ifEmpty { "QRIS / Transfer" },
                clientKey = clientKey.trim(),
                checkoutUrl = checkoutUrl.trim(),
                qrisOrBankInfo = qrisOrBankInfo.trim(),
                premiumPriceIdr = premiumPriceIdr.coerceIn(1000L, 10_000_000L),
                gatewayEnabled = gatewayEnabled
            )
            val result = cloudRepository.saveGatewayConfigs(nextAdmin, nextStore)
            _statusMessage.value = if (result.isSuccess) {
                "Konfigurasi Payment Gateway berhasil disimpan!"
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan gateway"
            }
        }
    }

    fun approveOrder(order: PaymentOrder) {
        viewModelScope.launch {
            if (!isAdminUser) return@launch
            val res = cloudRepository.approveOrderAndUpgradeUser(order)
            _statusMessage.value = if (res.isSuccess) {
                "Order ${order.referenceCode} disetujui • @${order.username} kini PREMIUM!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menyetujui order"
            }
        }
    }

    fun rejectOrder(order: PaymentOrder, reason: String = "Pembayaran tidak ditemukan") {
        viewModelScope.launch {
            if (!isAdminUser) return@launch
            val res = cloudRepository.rejectOrder(order.id, reason)
            _statusMessage.value = if (res.isSuccess) {
                "Order ${order.referenceCode} ditolak"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menolak order"
            }
        }
    }

    fun setUserPlanTier(targetUserId: String, tier: PlanTier) {
        viewModelScope.launch {
            if (!isAdminUser) return@launch
            val res = cloudRepository.setUserPlanTier(targetUserId, tier)
            _statusMessage.value = if (res.isSuccess) {
                "Paket pengguna diubah ke ${tier.id}"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mengubah paket"
            }
        }
    }

    fun resetDeviceLock(deviceHash: String) {
        viewModelScope.launch {
            if (!isAdminUser) return@launch
            val res = cloudRepository.resetDeviceLock(deviceHash)
            _statusMessage.value = if (res.isSuccess) {
                "Kunci perangkat ${deviceHash.take(8)}… berhasil direset"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mereset device lock"
            }
        }
    }

    companion object {
        private const val TAG = "VaultViewModel"
        const val FREE_MAX_ACTIVE_AGENTS = 1
        const val FREE_DAILY_AI_LIMIT = 10
    }
}
