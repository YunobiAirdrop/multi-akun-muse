package com.example

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.ProfileSessionManager
import com.example.data.VaultPreferences
import com.example.ui.AuthScreen
import com.example.ui.IsolatedBrowserScreen
import com.example.ui.VaultDashboardScreen
import com.example.ui.VaultViewModel
import com.example.ui.components.BatchCreateDialog
import com.example.ui.components.CreateAccountDialog
import com.example.ui.components.EditAccountDialog
import com.example.ui.components.QuickAccountSwitcherSheet
import com.example.ui.components.UsLockInspectorSheet
import com.example.ui.components.VpnManagerSheet
import com.example.ui.theme.USVaultTheme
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
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedVaultApp(
    currentUserId: String,
    userEmail: String?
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
                VaultViewModel(
                    currentUserId = currentUserId,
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

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.onVpnPermissionGranted()
        }
    }

    val remainingSlots = (AccountRepository.MAX_ACCOUNTS - totalCount).coerceAtLeast(0)

    if (isBrowserOpen && activeProfile != null) {
        IsolatedBrowserScreen(
            profile = activeProfile!!,
            totalAccountsCount = totalCount,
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
            onToggleDesktopMode = { vm.toggleDesktopMode(activeProfile!!) },
            onEditProfile = { editingProfile = activeProfile },
            onClearSession = { vm.clearProfileSession(activeProfile!!) }
        )
    } else {
        VaultDashboardScreen(
            profiles = profiles,
            totalCount = totalCount,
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
            onCreateSingleClick = { showCreateDialog = true },
            onBatchCreateClick = { showBatchDialog = true },
            onOpenUsLockInspector = { showUsLockInspector = true },
            onOpenVpnManager = { showVpnManager = true },
            onTogglePin = vm::togglePin,
            onEditProfile = { editingProfile = it },
            onClearSession = vm::clearProfileSession,
            onDeleteProfile = vm::deleteProfile,
            onSignOutClick = {
                signOutFromVault(
                    credentialManager = credentialManager,
                    scope = scope
                )
            }
        )
    }

    if (showCreateDialog) {
        CreateAccountDialog(
            defaultUsHub = defaultUsHub,
            remainingSlots = remainingSlots,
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
            onSelectProfile = { selected ->
                showAccountSwitcher = false
                vm.switchProfileInBrowser(selected)
            },
            onCreateNew = {
                showAccountSwitcher = false
                showCreateDialog = true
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
            onCheckNetworkIp = vm::checkPublicIpTelemetry,
            onDismiss = { showVpnManager = false }
        )
    }

    if (showUsLockInspector) {
        UsLockInspectorSheet(
            activeHub = activeProfile?.let { UsHub.fromId(it.usHubId) } ?: defaultUsHub,
            isMultiProfileSupported = isMultiProfileSupported,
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
            onCheckNetworkIp = vm::checkPublicIpTelemetry,
            onDismiss = { showUsLockInspector = false }
        )
    }
}
