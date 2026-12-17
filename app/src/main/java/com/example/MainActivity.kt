package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutFromVault
import com.example.data.AccountProfileEntity
import com.example.data.AccountRepository
import com.example.data.AppDatabase
import com.example.data.CloudVaultRepository
import com.example.data.DeviceSecurityUtil
import com.example.data.ProfileSessionManager
import com.example.data.UiState
import com.example.data.VaultPreferences
import com.example.ui.AuthScreen
import com.example.ui.IsolatedBrowserScreen
import com.example.ui.ProfileOnboardingScreen
import com.example.ui.VaultDashboardScreen
import com.example.ui.VaultViewModel
import com.example.ui.components.AdminPanelSheet
import com.example.ui.components.BatchCreateDialog
import com.example.ui.components.CreateAccountDialog
import com.example.ui.components.EditAccountDialog
import com.example.ui.components.PremiumUpgradeSheet
import com.example.ui.components.QuickAccountSwitcherSheet
import com.example.ui.components.UsLockInspectorSheet
import com.example.ui.components.VpnManagerSheet
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.USVaultTheme
import com.example.ui.theme.VaultBg
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import com.example.vpn.WireGuardVpnManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        UsRegionLock.enforceAppUsEnvironment(UsHub.NEW_YORK)
        super.attachBaseContext(UsRegionLock.wrapUsLocaleContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UsRegionLock.enforceAppUsEnvironment(UsHub.NEW_YORK)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            USVaultTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen()
    } else {
        key(user.uid) {
            AuthenticatedVaultApp(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedVaultApp(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: VaultViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                val localDb = AppDatabase.getInstance(app)
                val sessionManager = ProfileSessionManager(app)
                val vpnManager = WireGuardVpnManager(app)
                val preferences = VaultPreferences(app)
                val accountRepo = AccountRepository(localDb.accountProfileDao(), sessionManager)
                val cloudRepo = CloudVaultRepository(firestore)
                val deviceHash = DeviceSecurityUtil.getDeviceHash(app)
                VaultViewModel(
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    deviceHash = deviceHash,
                    repository = accountRepo,
                    cloudRepository = cloudRepo,
                    vpnDao = localDb.vpnProfileDao(),
                    vpnManager = vpnManager,
                    sessionManager = sessionManager,
                    preferences = preferences
                )
            }
        }
    )

    val userProfileState by vm.userProfileState.collectAsStateWithLifecycle()
    val isPremium by vm.isPremiumOrAdmin.collectAsStateWithLifecycle()
    val maxAccountQuota by vm.maxAccountQuota.collectAsStateWithLifecycle()
    val isRegisteringProfile by vm.isRegisteringProfile.collectAsStateWithLifecycle()
    val onboardingError by vm.onboardingError.collectAsStateWithLifecycle()
    val antiCheatLockedByUsername by vm.antiCheatLockedByUsername.collectAsStateWithLifecycle()

    val storeConfig by vm.storeConfig.collectAsStateWithLifecycle()
    val userOrders by vm.userOrders.collectAsStateWithLifecycle()
    val isCreatingOrder by vm.isCreatingOrder.collectAsStateWithLifecycle()

    val adminConfig by vm.adminConfig.collectAsStateWithLifecycle()
    val adminAllUsers by vm.adminAllUsers.collectAsStateWithLifecycle()
    val adminAllOrders by vm.adminAllOrders.collectAsStateWithLifecycle()
    val adminDeviceLocks by vm.adminDeviceLocks.collectAsStateWithLifecycle()
    val isAdminPanelUnlocked by vm.isAdminPanelUnlocked.collectAsStateWithLifecycle()

    val profiles by vm.filteredProfiles.collectAsStateWithLifecycle()
    val allProfiles by vm.allProfiles.collectAsStateWithLifecycle()
    val totalCount by vm.totalAccountCount.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val platformFilter by vm.platformFilter.collectAsStateWithLifecycle()
    val activeProfile by vm.activeProfile.collectAsStateWithLifecycle()
    val isBrowserOpen by vm.isBrowserOpen.collectAsStateWithLifecycle()
    val defaultUsHub by vm.defaultUsHub.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()
    val ipTelemetry by vm.ipTelemetry.collectAsStateWithLifecycle()
    val isMultiProfileSupported by vm.isMultiProfileSupported.collectAsStateWithLifecycle()
    val vpnState by vm.vpnState.collectAsStateWithLifecycle()
    val vpnProfiles by vm.vpnProfiles.collectAsStateWithLifecycle()
    val globalProxyAddress by vm.globalProxyAddress.collectAsStateWithLifecycle()
    val vpnAppOnlyScope by vm.vpnAppOnlyScope.collectAsStateWithLifecycle()
    val cloudSyncState by vm.cloudSyncState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<AccountProfileEntity?>(null) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showUsLockInspector by remember { mutableStateOf(false) }
    var showVpnManager by remember { mutableStateOf(false) }
    var showPremiumUpgrade by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.onVpnPermissionGranted()
        }
    }

    val doSignOut: () -> Unit = {
        signOutFromVault(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    when (val profileUi = userProfileState) {
        UiState.Loading -> {
            Surface(color = VaultBg, modifier = Modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = CobaltBright)
                        Text(
                            text = "Memeriksa profil & proteksi perangkat…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            return
        }

        is UiState.Error -> {
            Surface(color = VaultBg, modifier = Modifier.fillMaxSize()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Gagal Memuat Profil Vault",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = profileUi.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = doSignOut) {
                            Text("Keluar Akun Google")
                        }
                    }
                }
            }
            return
        }

        is UiState.Success -> {
            val registeredProfile = profileUi.data
            if (registeredProfile == null) {
                ProfileOnboardingScreen(
                    userEmail = userEmail,
                    deviceHash = vm.deviceHash,
                    isAdminUser = vm.isAdminUser,
                    isSubmitting = isRegisteringProfile,
                    errorMessage = onboardingError,
                    antiCheatLockedByUsername = antiCheatLockedByUsername,
                    onRegisterUsername = vm::registerVaultUsername,
                    onSignOutClick = doSignOut
                )
                return
            }

            val remainingSlots = (maxAccountQuota - totalCount).coerceAtLeast(0)

            val handleCreateClick: () -> Unit = {
                if (!isPremium && totalCount >= maxAccountQuota) {
                    showPremiumUpgrade = true
                } else {
                    showCreateDialog = true
                }
            }

            val handleBatchClick: () -> Unit = {
                if (!isPremium) {
                    showPremiumUpgrade = true
                } else {
                    showBatchDialog = true
                }
            }

            if (isBrowserOpen && activeProfile != null) {
                IsolatedBrowserScreen(
                    profile = activeProfile!!,
                    totalAccountsCount = totalCount,
                    isPremium = isPremium,
                    sessionManager = vm.sessionManager,
                    vpnState = vpnState,
                    globalProxyAddress = globalProxyAddress,
                    statusMessage = statusMessage,
                    onClearStatusMessage = vm::clearStatusMessage,
                    onBackToVault = vm::closeBrowserToVault,
                    onOpenAccountSwitcher = { showAccountSwitcher = true },
                    onOpenUsLockInspector = { showUsLockInspector = true },
                    onOpenVpnManager = { showVpnManager = true },
                    onNavigationChanged = vm::updateNavigationState,
                    onSaveFallbackCookies = vm::saveFallbackCookies,
                    onToggleDesktopMode = {
                        if (!isPremium) showPremiumUpgrade = true
                        else vm.toggleDesktopMode(activeProfile!!)
                    },
                    onEditProfile = { editingProfile = activeProfile },
                    onClearSession = { vm.clearProfileSession(activeProfile!!) }
                )
            } else {
                VaultDashboardScreen(
                    profiles = profiles,
                    totalCount = totalCount,
                    maxAccountQuota = maxAccountQuota,
                    username = registeredProfile.username,
                    isPremium = isPremium,
                    isAdminUser = vm.isAdminUser,
                    searchQuery = searchQuery,
                    platformFilter = platformFilter,
                    activeProfile = activeProfile,
                    defaultUsHub = defaultUsHub,
                    isMultiProfileSupported = isMultiProfileSupported,
                    vpnState = vpnState,
                    globalProxyAddress = globalProxyAddress,
                    userEmail = userEmail,
                    cloudSyncState = cloudSyncState,
                    statusMessage = statusMessage,
                    onClearStatusMessage = vm::clearStatusMessage,
                    onSearchQueryChange = vm::setSearchQuery,
                    onPlatformFilterChange = vm::setPlatformFilter,
                    onOpenAccount = vm::openProfileInBrowser,
                    onCreateSingleClick = handleCreateClick,
                    onBatchCreateClick = handleBatchClick,
                    onOpenUsLockInspector = { showUsLockInspector = true },
                    onOpenVpnManager = { showVpnManager = true },
                    onOpenPremiumUpgrade = { showPremiumUpgrade = true },
                    onOpenAdminPanel = { if (vm.isAdminUser) showAdminPanel = true },
                    onExportVault = {
                        val exportText = vm.buildVaultExportText()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "USVault Account Backup")
                            putExtra(Intent.EXTRA_TEXT, exportText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Ekspor Cadangan Akun USVault"))
                        }
                    },
                    onTogglePin = vm::togglePin,
                    onEditProfile = { editingProfile = it },
                    onClearSession = vm::clearProfileSession,
                    onDeleteProfile = vm::deleteProfile,
                    onSignOutClick = doSignOut
                )
            }

            if (showCreateDialog) {
                CreateAccountDialog(
                    defaultUsHub = defaultUsHub,
                    remainingSlots = remainingSlots,
                    maxAccountQuota = maxAccountQuota,
                    isPremium = isPremium,
                    onRequireUpgrade = {
                        showCreateDialog = false
                        showPremiumUpgrade = true
                    },
                    onDismiss = { showCreateDialog = false },
                    onCreate = { name, platform, hint, url, hub, proxy, openNow ->
                        showCreateDialog = false
                        vm.createSingleAccount(
                            name = name,
                            platformTag = platform,
                            usernameHint = hint,
                            startUrl = url,
                            usHub = hub,
                            proxyAddress = proxy,
                            openImmediately = openNow
                        )
                    }
                )
            }

            if (showBatchDialog) {
                BatchCreateDialog(
                    defaultUsHub = defaultUsHub,
                    remainingSlots = remainingSlots,
                    onDismiss = { showBatchDialog = false },
                    onBatchCreate = { count, prefix, platform, url, hub ->
                        showBatchDialog = false
                        vm.batchCreateAccounts(
                            count = count,
                            prefix = prefix,
                            platformTag = platform,
                            startUrl = url,
                            usHub = hub
                        )
                    }
                )
            }

            editingProfile?.let { target ->
                EditAccountDialog(
                    profile = target,
                    isPremium = isPremium,
                    onRequireUpgrade = {
                        editingProfile = null
                        showPremiumUpgrade = true
                    },
                    onDismiss = { editingProfile = null },
                    onSave = { name, hint, hub, proxy ->
                        editingProfile = null
                        vm.updateProfileDetails(target, name, hint, hub, proxy)
                    }
                )
            }

            if (showAccountSwitcher) {
                QuickAccountSwitcherSheet(
                    profiles = allProfiles,
                    activeProfileId = activeProfile?.id,
                    maxAccountQuota = maxAccountQuota,
                    onSelectProfile = { selected ->
                        showAccountSwitcher = false
                        vm.switchProfileInBrowser(selected)
                    },
                    onCreateNew = {
                        showAccountSwitcher = false
                        handleCreateClick()
                    },
                    onDismiss = { showAccountSwitcher = false }
                )
            }

            if (showVpnManager) {
                VpnManagerSheet(
                    vpnState = vpnState,
                    vpnProfiles = vpnProfiles,
                    appOnlyScope = vpnAppOnlyScope,
                    globalProxyAddress = globalProxyAddress,
                    isPremium = isPremium,
                    ipTelemetry = ipTelemetry,
                    onToggleAppOnlyScope = vm::setVpnAppOnlyScope,
                    onSaveVpnConfig = vm::saveVpnConfig,
                    onConnectVpn = { vpnProfile ->
                        vm.requestConnectVpn(vpnProfile) { intent ->
                            vpnPermissionLauncher.launch(intent)
                        }
                    },
                    onDisconnectVpn = vm::disconnectVpn,
                    onDeleteVpnProfile = vm::deleteVpnProfile,
                    onSaveGlobalProxy = vm::saveGlobalProxy,
                    onRequireUpgrade = {
                        showVpnManager = false
                        showPremiumUpgrade = true
                    },
                    onCheckNetworkIp = vm::checkPublicIpTelemetry,
                    onDismiss = { showVpnManager = false }
                )
            }

            if (showUsLockInspector) {
                UsLockInspectorSheet(
                    activeHub = activeProfile?.let { UsHub.fromId(it.usHubId) } ?: defaultUsHub,
                    isMultiProfileSupported = isMultiProfileSupported,
                    isPremium = isPremium,
                    ipTelemetry = ipTelemetry,
                    onSelectUsHub = { selectedHub ->
                        val current = activeProfile
                        if (isBrowserOpen && current != null) {
                            vm.updateProfileDetails(
                                profile = current,
                                newName = current.name,
                                newHint = current.usernameHint,
                                newHub = selectedHub,
                                newProxy = current.proxyAddress
                            )
                        } else {
                            vm.setGlobalUsHub(selectedHub)
                        }
                    },
                    onRequireUpgrade = {
                        showUsLockInspector = false
                        showPremiumUpgrade = true
                    },
                    onCheckNetworkIp = vm::checkPublicIpTelemetry,
                    onDismiss = { showUsLockInspector = false }
                )
            }

            if (showPremiumUpgrade) {
                PremiumUpgradeSheet(
                    isPremium = isPremium,
                    username = registeredProfile.username,
                    storeConfig = storeConfig,
                    userOrders = userOrders,
                    isCreatingOrder = isCreatingOrder,
                    onCreateOrder = { note -> vm.submitPremiumOrder(note) },
                    onCheckGatewayStatus = vm::checkGatewayStatus,
                    onDismiss = { showPremiumUpgrade = false }
                )
            }

            if (showAdminPanel && vm.isAdminUser) {
                AdminPanelSheet(
                    adminConfig = adminConfig,
                    storeConfig = storeConfig,
                    allUsers = adminAllUsers,
                    allOrders = adminAllOrders,
                    deviceLocks = adminDeviceLocks,
                    isUnlocked = isAdminPanelUnlocked,
                    onSetupPasscode = vm::setupAdminPasscode,
                    onUnlock = vm::verifyAndUnlockAdminPanel,
                    onLock = vm::lockAdminPanel,
                    onSaveGateway = vm::saveGatewaySettings,
                    onApproveOrder = vm::approveOrder,
                    onRejectOrder = { order -> vm.rejectOrder(order) },
                    onSetUserTier = vm::setUserPlanTier,
                    onResetDeviceLock = vm::resetDeviceLock,
                    onDismiss = { showAdminPanel = false }
                )
            }
        }
    }
}
