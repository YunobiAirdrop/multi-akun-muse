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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.authStateFlow
import com.example.auth.signOutFromVault
import com.example.browser.MuseAutomationBridge
import com.example.data.AccountProfileEntity
import com.example.data.AccountRepository
import com.example.data.AppDatabase
import com.example.data.CloudVaultRepository
import com.example.data.DeviceSecurityUtil
import com.example.data.ProfileSessionManager
import com.example.data.UiState
import com.example.data.VaultPreferences
import com.example.ui.AuthScreen
import com.example.ui.DashboardTab
import com.example.ui.IsolatedBrowserScreen
import com.example.ui.ProfileOnboardingScreen
import com.example.ui.VaultDashboardScreen
import com.example.ui.VaultViewModel
import com.example.ui.components.ActivityHistorySheet
import com.example.ui.components.AdminPanelSheet
import com.example.ui.components.BatchCreateDialog
import com.example.ui.components.BroadcastPromptSheet
import com.example.ui.components.ConnectAgentSheet
import com.example.ui.components.CreateAccountDialog
import com.example.ui.components.EditAccountDialog
import com.example.ui.components.ImportBackupDialog
import com.example.ui.components.KontrolHpAutoFillSheet
import com.example.ui.components.ManageAgentRolesSheet
import com.example.ui.components.MuseOtpOnboardingSheet
import com.example.ui.components.PremiumUpgradeSheet
import com.example.ui.components.QuickAccountSwitcherSheet
import com.example.ui.components.QuickControlDrawerSheet
import com.example.ui.components.TasksAndReportsSheet
import com.example.ui.components.TempMailSheet
import com.example.ui.components.UsLockInspectorSheet
import com.example.ui.components.VpnManagerSheet
import com.example.tempmail.TempMailManager
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.USVaultTheme
import com.example.ui.theme.VaultBg
import com.example.ui.theme.VaultSurfaceElevated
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
        configureAppCheck(this, intent)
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

@OptIn(ExperimentalMaterial3Api::class)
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
                val tempMailManager = TempMailManager(app)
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
                    commandCenterDao = localDb.commandCenterDao(),
                    vpnManager = vpnManager,
                    sessionManager = sessionManager,
                    tempMailManager = tempMailManager,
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
    val vpnState by vm.vpnState.collectAsStateWithLifecycle()
    val vpnProfiles by vm.vpnProfiles.collectAsStateWithLifecycle()
    val globalProxyAddress by vm.globalProxyAddress.collectAsStateWithLifecycle()
    val vpnAppOnlyScope by vm.vpnAppOnlyScope.collectAsStateWithLifecycle()
    val cloudSyncState by vm.cloudSyncState.collectAsStateWithLifecycle()

    val agents by vm.agents.collectAsStateWithLifecycle()
    val groupMessages by vm.groupMessages.collectAsStateWithLifecycle()
    val agentTasks by vm.agentTasks.collectAsStateWithLifecycle()
    val activityLogs by vm.activityLogs.collectAsStateWithLifecycle()
    val autoApproveGlobal by vm.autoApproveGlobal.collectAsStateWithLifecycle()
    val popupNotifications by vm.popupNotificationsEnabled.collectAsStateWithLifecycle()
    val popupAlert by vm.popupAlert.collectAsStateWithLifecycle()
    val isAgentBusy by vm.isAgentBusy.collectAsStateWithLifecycle()
    val streamingAgentText by vm.streamingAgentText.collectAsStateWithLifecycle()
    val latencySamples by vm.latencySamples.collectAsStateWithLifecycle()
    val freeDailyAiUsed by vm.freeDailyAiUsed.collectAsStateWithLifecycle()
    val groupCollisionMode by vm.groupCollisionMode.collectAsStateWithLifecycle()

    val autoFillEmail by vm.transientAutoFillEmail.collectAsStateWithLifecycle()
    val autoFillPassword by vm.transientAutoFillPassword.collectAsStateWithLifecycle()
    val autoFillOtp by vm.transientAutoFillOtp.collectAsStateWithLifecycle()
    val autoFillName by vm.transientAutoFillName.collectAsStateWithLifecycle()
    val autoFillDob by vm.transientAutoFillDob.collectAsStateWithLifecycle()

    val tempMailUnreadCount by vm.tempMailManager.unreadCount.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(DashboardTab.HOME) }
    var pendingAutoFillScript by remember { mutableStateOf<String?>(null) }

    var showCreationChoiceSheet by remember { mutableStateOf(false) }
    var showMuseOtpWizard by remember { mutableStateOf(false) }
    var museWizardInitialEmail by remember { mutableStateOf("") }
    var showTempMailSheet by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<AccountProfileEntity?>(null) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showUsLockInspector by remember { mutableStateOf(false) }
    var showVpnManager by remember { mutableStateOf(false) }
    var showPremiumUpgrade by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }

    var showQuickDrawer by remember { mutableStateOf(false) }
    var showConnectAgentSheet by remember { mutableStateOf(false) }
    var showManageAgentRoles by remember { mutableStateOf(false) }
    var showBroadcastSheet by remember { mutableStateOf(false) }
    var showTasksSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showKontrolHpSheet by remember { mutableStateOf(false) }
    var showImportBackupDialog by remember { mutableStateOf(false) }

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
                        Text("Gagal Memuat Profil Vault", style = MaterialTheme.typography.titleLarge)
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

            val ensureHasSlotOrUpgrade: (() -> Unit) -> Unit = { action ->
                if (!isPremium && totalCount >= maxAccountQuota) {
                    showPremiumUpgrade = true
                } else {
                    action()
                }
            }

            val handleBatchClick: () -> Unit = {
                if (!isPremium) showPremiumUpgrade = true else showBatchDialog = true
            }

            if (isBrowserOpen && activeProfile != null) {
                val curProfile = activeProfile!!
                IsolatedBrowserScreen(
                    profile = curProfile,
                    totalAccountsCount = totalCount,
                    isPremium = isPremium,
                    sessionManager = vm.sessionManager,
                    vpnState = vpnState,
                    globalProxyAddress = globalProxyAddress,
                    statusMessage = statusMessage,
                    pendingAutoFillScript = pendingAutoFillScript,
                    onConsumeAutoFillScript = { pendingAutoFillScript = null },
                    onClearStatusMessage = vm::clearStatusMessage,
                    onBackToVault = vm::closeBrowserToVault,
                    onOpenAccountSwitcher = { showAccountSwitcher = true },
                    onOpenUsLockInspector = { showUsLockInspector = true },
                    onOpenVpnManager = { showVpnManager = true },
                    onOpenKontrolHp = { showKontrolHpSheet = true },
                    onOpenTempMail = { showTempMailSheet = true },
                    tempMailUnreadCount = tempMailUnreadCount,
                    onToggleAutoApprove = { vm.toggleProfileAutoApprove(curProfile) },
                    onQuotaDetected = { vmId, weekly ->
                        vm.updateProfileVmAndQuota(curProfile.id, vmId, weekly, "Browser Check")
                    },
                    onNavigationChanged = vm::updateNavigationState,
                    onSaveFallbackCookies = vm::saveFallbackCookies,
                    onToggleDesktopMode = { vm.toggleDesktopMode(curProfile) },
                    onEditProfile = { editingProfile = curProfile },
                    onClearSession = { vm.clearProfileSession(curProfile) }
                )
            } else {
                VaultDashboardScreen(
                    currentTab = currentTab,
                    onSelectTab = { currentTab = it },
                    profiles = profiles,
                    agents = agents,
                    groupMessages = groupMessages,
                    collisionMode = groupCollisionMode,
                    isAgentBusy = isAgentBusy,
                    streamingAgentText = streamingAgentText,
                    latencySamples = latencySamples,
                    freeDailyAiUsed = freeDailyAiUsed,
                    freeDailyAiLimit = VaultViewModel.FREE_DAILY_AI_LIMIT,
                    popupAlert = popupAlert,
                    autoApproveGlobal = autoApproveGlobal,
                    popupNotifications = popupNotifications,
                    totalCount = totalCount,
                    maxAccountQuota = maxAccountQuota,
                    username = registeredProfile.username,
                    isPremium = isPremium,
                    isAdminUser = vm.isAdminUser,
                    searchQuery = searchQuery,
                    platformFilter = platformFilter,
                    activeProfile = activeProfile,
                    defaultUsHub = defaultUsHub,
                    vpnState = vpnState,
                    globalProxyAddress = globalProxyAddress,
                    ipTelemetry = ipTelemetry,
                    userEmail = userEmail,
                    cloudSyncState = cloudSyncState,
                    statusMessage = statusMessage,
                    onClearStatusMessage = vm::clearStatusMessage,
                    onDismissPopup = vm::dismissPopupAlert,
                    onSearchQueryChange = vm::setSearchQuery,
                    onPlatformFilterChange = vm::setPlatformFilter,
                    onOpenAccount = vm::openProfileInBrowser,
                    onOpenLinkedAccountBrowser = vm::openLinkedAccountByProfileId,
                    onPlusCenterClick = { showCreationChoiceSheet = true },
                    onOpenMuseOtpClick = { ensureHasSlotOrUpgrade { showMuseOtpWizard = true } },
                    onBatchCreateClick = handleBatchClick,
                    onOpenImportBackup = { showImportBackupDialog = true },
                    onExportVault = {
                        val exportText = vm.buildVaultExportText()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Multi Akun Account Backup")
                            putExtra(Intent.EXTRA_TEXT, exportText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Ekspor Cadangan Akun Multi Akun"))
                        }
                    },
                    onOpenQuickDrawer = { showQuickDrawer = true },
                    onOpenConnectAgent = { showConnectAgentSheet = true },
                    onOpenManageAgentRoles = { showManageAgentRoles = true },
                    onOpenKontrolHp = { showKontrolHpSheet = true },
                    onOpenHistory = { showHistorySheet = true },
                    onOpenBroadcast = { showBroadcastSheet = true },
                    onOpenTasks = { showTasksSheet = true },
                    onOpenTempMail = { showTempMailSheet = true },
                    tempMailUnreadCount = tempMailUnreadCount,
                    onSendGroupMessage = vm::sendGroupChatMessage,
                    onSyncQuota = vm::syncAllAgentsQuota,
                    onCheckNetworkIp = vm::checkPublicIpTelemetry,
                    onToggleAutoApproveGlobal = vm::setAutoApproveGlobal,
                    onTogglePopupNotifications = vm::setPopupNotifications,
                    onToggleProfileAutoApprove = vm::toggleProfileAutoApprove,
                    onInspectQuota = { prof ->
                        vm.updateProfileVmAndQuota(prof.id, prof.vmId, prof.weeklyUsagePercent, "Sync Manual")
                    },
                    onOpenUsLockInspector = { showUsLockInspector = true },
                    onOpenVpnManager = { showVpnManager = true },
                    onOpenPremiumUpgrade = { showPremiumUpgrade = true },
                    onOpenAdminPanel = { if (vm.isAdminUser) showAdminPanel = true },
                    onTogglePin = vm::togglePin,
                    onEditProfile = { editingProfile = it },
                    onClearSession = vm::clearProfileSession,
                    onDeleteProfile = vm::deleteProfile,
                    onSignOutClick = doSignOut
                )
            }

            if (showCreationChoiceSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showCreationChoiceSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Buat Akun Terisolasi Baru", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Surface(
                            onClick = {
                                showCreationChoiceSheet = false
                                ensureHasSlotOrUpgrade { showMuseOtpWizard = true }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF6D28D9).copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color(0xFF8B5CF6)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFC4B5FD), modifier = Modifier.size(26.dp))
                                Column {
                                    Text("Daftar Instan + OTP (Muse / Meta AI)", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("Isi Gmail, OTP Email, Nama & Tgl Lahir di wizard tanpa repot.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                showCreationChoiceSheet = false
                                ensureHasSlotOrUpgrade { showCreateDialog = true }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = VaultSurfaceElevated,
                            border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = CobaltBright, modifier = Modifier.size(26.dp))
                                Column {
                                    Text("Buat 1 Akun Browser Manual", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("Pilih platform apa saja (Facebook, Muse, X, Google US).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                showCreationChoiceSheet = false
                                handleBatchClick()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = AmberAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.Bolt, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(26.dp))
                                Column {
                                    Text(if (isPremium) "Buat Massal (10–1.000 Akun)" else "Buat Massal (Khusus PRO)", style = MaterialTheme.typography.titleSmall, color = AmberAccent, fontWeight = FontWeight.Bold)
                                    Text("Bangun ratusan sesi browser US sekaligus dalam 1 klik.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                showCreationChoiceSheet = false
                                showTempMailSheet = true
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldSession.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldSession, modifier = Modifier.size(26.dp))
                                Column {
                                    Text("Temp Mail + Auto-OTP (Gratis)", style = MaterialTheme.typography.titleSmall, color = EmeraldSession, fontWeight = FontWeight.Bold)
                                    Text("Buat email sementara & terima notifikasi OTP langsung di dalam APK.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                                }
                            }
                        }
                    }
                }
            }

            if (showMuseOtpWizard) {
                MuseOtpOnboardingSheet(
                    defaultUsHub = defaultUsHub,
                    isPremium = isPremium,
                    remainingSlots = remainingSlots,
                    sessionManager = vm.sessionManager,
                    tempMailManager = vm.tempMailManager,
                    initialEmail = museWizardInitialEmail,
                    onOpenTempMail = { showTempMailSheet = true },
                    onCreateIsolatedProfile = { name, platform, email, url, hub, colorHex ->
                        vm.createAccountDirect(
                            name = name,
                            platformTag = platform,
                            usernameHint = email,
                            startUrl = url,
                            usHub = hub,
                            customColorHex = colorHex
                        )
                    },
                    onUpdateVmQuota = { profileId, vmId, pct, label ->
                        vm.updateProfileVmAndQuota(profileId, vmId, pct, label)
                    },
                    onSaveFallbackCookies = vm::saveFallbackCookies,
                    onOpenAccountInBrowser = vm::openProfileInBrowser,
                    onDismiss = {
                        showMuseOtpWizard = false
                        museWizardInitialEmail = ""
                    }
                )
            }

            if (showTempMailSheet) {
                TempMailSheet(
                    tempMailManager = vm.tempMailManager,
                    hasActiveBrowser = isBrowserOpen && activeProfile != null,
                    onInjectOtpToBrowser = if (isBrowserOpen && activeProfile != null) {
                        { otp ->
                            pendingAutoFillScript = MuseAutomationBridge.buildFillOtpAndSubmitScript(otp)
                        }
                    } else null,
                    onUseForMuseSignup = { addr ->
                        ensureHasSlotOrUpgrade {
                            museWizardInitialEmail = addr
                            showMuseOtpWizard = true
                        }
                    },
                    onDismiss = { showTempMailSheet = false }
                )
            }

            if (showQuickDrawer) {
                QuickControlDrawerSheet(
                    primaryAgent = agents.firstOrNull(),
                    autoApproveGlobal = autoApproveGlobal,
                    popupNotifications = popupNotifications,
                    onToggleAutoApprove = vm::setAutoApproveGlobal,
                    onTogglePopupNotifications = vm::setPopupNotifications,
                    onOpenGroupChat = { currentTab = DashboardTab.GROUP_CHAT },
                    onOpenBroadcast = { showBroadcastSheet = true },
                    onSyncQuota = vm::syncAllAgentsQuota,
                    onOpenMonitoring = { currentTab = DashboardTab.MONITORING },
                    onOpenAccounts = { currentTab = DashboardTab.ACCOUNTS },
                    onOpenTasks = { showTasksSheet = true },
                    onDismiss = { showQuickDrawer = false }
                )
            }

            if (showManageAgentRoles) {
                ManageAgentRolesSheet(
                    agents = agents,
                    collisionMode = groupCollisionMode,
                    onChangeCollisionMode = vm::setGroupCollisionMode,
                    onUpdateAgentCustomization = vm::updateAgentCustomization,
                    onDismiss = { showManageAgentRoles = false }
                )
            }

            if (showConnectAgentSheet) {
                ConnectAgentSheet(
                    isPremium = isPremium,
                    existingAgents = agents,
                    onRequireUpgrade = {
                        showConnectAgentSheet = false
                        showPremiumUpgrade = true
                    },
                    onConnectAgent = vm::addOrConnectAgent,
                    onDeleteAgent = vm::deleteAgent,
                    onDismiss = { showConnectAgentSheet = false }
                )
            }

            if (showBroadcastSheet) {
                BroadcastPromptSheet(
                    isPremium = isPremium,
                    activeAgentCount = agents.count { it.isConnected && it.groupParticipationEnabled },
                    onRequireUpgrade = { showPremiumUpgrade = true },
                    onSendBroadcast = { prompt ->
                        vm.broadcastPromptToAllAgents(prompt)
                        currentTab = DashboardTab.GROUP_CHAT
                    },
                    onDismiss = { showBroadcastSheet = false }
                )
            }

            if (showTasksSheet) {
                TasksAndReportsSheet(
                    isPremium = isPremium,
                    agents = agents,
                    tasks = agentTasks,
                    onRequireUpgrade = { showPremiumUpgrade = true },
                    onStartChainTask = { title, ids, prompt ->
                        vm.startExplicitChainTask(title, ids, prompt)
                        currentTab = DashboardTab.GROUP_CHAT
                    },
                    onApproveNextStep = vm::approvePendingTaskStep,
                    onDismiss = { showTasksSheet = false }
                )
            }

            if (showHistorySheet) {
                ActivityHistorySheet(
                    logs = activityLogs,
                    onDismiss = { showHistorySheet = false }
                )
            }

            if (showKontrolHpSheet) {
                KontrolHpAutoFillSheet(
                    isPremium = isPremium,
                    email = autoFillEmail,
                    passwordTransient = autoFillPassword,
                    otpCode = autoFillOtp,
                    fullName = autoFillName,
                    dobDdMmYyyy = autoFillDob,
                    hasActiveBrowser = isBrowserOpen && activeProfile != null,
                    onUpdateFields = { em, pw, otp, fn, dob ->
                        vm.updateTransientAutoFill(em, pw, otp, fn, dob)
                    },
                    onInjectIntoActiveBrowser = if (isBrowserOpen && activeProfile != null) {
                        {
                            pendingAutoFillScript = MuseAutomationBridge.buildGeneralAutoFillScript(
                                email = vm.transientAutoFillEmail.value,
                                passwordTransient = vm.transientAutoFillPassword.value,
                                otpCode = vm.transientAutoFillOtp.value,
                                fullName = vm.transientAutoFillName.value,
                                dobDdMmYyyy = vm.transientAutoFillDob.value
                            )
                        }
                    } else {
                        null
                    },
                    onOpenOtpWizard = { ensureHasSlotOrUpgrade { showMuseOtpWizard = true } },
                    onRequireUpgrade = { showPremiumUpgrade = true },
                    onDismiss = { showKontrolHpSheet = false }
                )
            }

            if (showImportBackupDialog) {
                ImportBackupDialog(
                    onDismiss = { showImportBackupDialog = false },
                    onImport = vm::importAccountsFromBackupText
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
                        ensureHasSlotOrUpgrade { showMuseOtpWizard = true }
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
                    isMultiProfileSupported = vm.isMultiProfileSupported.collectAsStateWithLifecycle().value,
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
