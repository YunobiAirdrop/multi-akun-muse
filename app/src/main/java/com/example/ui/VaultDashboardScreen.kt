package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountProfileEntity
import com.example.data.AgentProfileEntity
import com.example.data.CloudAccountProfile
import com.example.data.GroupMessageEntity
import com.example.data.UiState
import com.example.ui.components.AccountsRosterTab
import com.example.ui.components.CommandCenterHomeTab
import com.example.ui.components.GroupChatTab
import com.example.ui.components.MonitoringTab
import com.example.ui.components.SettingsTab
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBg
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.uslock.UsHub
import com.example.vpn.VpnTunnelState

enum class DashboardTab {
    HOME,
    MONITORING,
    GROUP_CHAT,
    ACCOUNTS,
    SETTINGS
}

@Composable
fun VaultDashboardScreen(
    currentTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit,
    profiles: List<AccountProfileEntity>,
    agents: List<AgentProfileEntity>,
    groupMessages: List<GroupMessageEntity>,
    collisionMode: String,
    isAgentBusy: Boolean,
    streamingAgentText: Pair<String, String>?,
    latencySamples: List<Long>,
    freeDailyAiUsed: Int,
    freeDailyAiLimit: Int,
    popupAlert: PopupAlertBanner?,
    autoApproveGlobal: Boolean,
    popupNotifications: Boolean,
    totalCount: Int,
    maxAccountQuota: Int,
    username: String,
    isPremium: Boolean,
    isAdminUser: Boolean,
    searchQuery: String,
    platformFilter: String,
    activeProfile: AccountProfileEntity?,
    defaultUsHub: UsHub,
    vpnState: VpnTunnelState,
    globalProxyAddress: String,
    ipTelemetry: IpTelemetryState,
    userEmail: String?,
    cloudSyncState: UiState<List<CloudAccountProfile>>,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onDismissPopup: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPlatformFilterChange: (String) -> Unit,
    onOpenAccount: (AccountProfileEntity) -> Unit,
    onOpenLinkedAccountBrowser: (Long) -> Unit,
    onPlusCenterClick: () -> Unit,
    onOpenMuseOtpClick: () -> Unit,
    onBatchCreateClick: () -> Unit,
    onOpenImportBackup: () -> Unit,
    onExportVault: () -> Unit,
    onOpenQuickDrawer: () -> Unit,
    onOpenConnectAgent: () -> Unit,
    onOpenManageAgentRoles: () -> Unit,
    onOpenKontrolHp: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBroadcast: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTempMail: () -> Unit = {},
    tempMailUnreadCount: Int = 0,
    onSendGroupMessage: (String) -> Unit,
    onSyncQuota: () -> Unit,
    onCheckNetworkIp: () -> Unit,
    onToggleAutoApproveGlobal: (Boolean) -> Unit,
    onTogglePopupNotifications: (Boolean) -> Unit,
    onToggleProfileAutoApprove: (AccountProfileEntity) -> Unit,
    onInspectQuota: (AccountProfileEntity) -> Unit,
    onOpenUsLockInspector: () -> Unit,
    onOpenVpnManager: () -> Unit,
    onOpenPremiumUpgrade: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onTogglePin: (AccountProfileEntity) -> Unit,
    onEditProfile: (AccountProfileEntity) -> Unit,
    onClearSession: (AccountProfileEntity) -> Unit,
    onDeleteProfile: (AccountProfileEntity) -> Unit,
    onSignOutClick: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showAccountMenu by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    if (currentTab != DashboardTab.HOME) {
        BackHandler {
            onSelectTab(DashboardTab.HOME)
        }
    }

    Scaffold(
        containerColor = VaultBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            CommandCenterBottomBar(
                currentTab = currentTab,
                onSelectTab = onSelectTab,
                onPlusCenterClick = onPlusCenterClick
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp)
            ) {
                // Top Bar (hidden on Group Chat tab which has its own dedicated CHECK AGENT header)
                if (currentTab != DashboardTab.GROUP_CHAT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    onClick = onOpenPremiumUpgrade,
                                    shape = RoundedCornerShape(8.dp),
                                    color = (if (isPremium) EmeraldSession else AmberAccent).copy(alpha = 0.18f),
                                    border = BorderStroke(
                                        1.dp,
                                        (if (isPremium) EmeraldSession else AmberAccent).copy(alpha = 0.6f)
                                    )
                                ) {
                                    Text(
                                        text = if (isPremium) "PRO" else "FREE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPremium) EmeraldSession else AmberAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                if (isAdminUser) {
                                    Surface(
                                        onClick = onOpenAdminPanel,
                                        shape = RoundedCornerShape(8.dp),
                                        color = AmberAccent.copy(alpha = 0.2f),
                                        modifier = Modifier.testTag("dashboard_admin_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(13.dp))
                                            Text("ADMIN", style = MaterialTheme.typography.labelSmall, color = AmberAccent, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Multi-Agent Command Center • ${defaultUsHub.city}, US",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = onOpenHistory, modifier = Modifier.testTag("topbar_notif_bell")) {
                                Box {
                                    Icon(Icons.Default.Notifications, contentDescription = "Notifikasi & Riwayat", tint = Color.White)
                                    if (popupAlert != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(UsCrimson)
                                                .align(Alignment.TopEnd)
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = onOpenQuickDrawer, modifier = Modifier.testTag("topbar_quick_drawer")) {
                                Icon(Icons.Default.Menu, contentDescription = "Kontrol Cepat", tint = Color.White)
                            }

                            Box {
                                IconButton(
                                    onClick = { showAccountMenu = true },
                                    modifier = Modifier.testTag("account_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "Menu Akun & Paket",
                                        tint = CobaltBright,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAccountMenu,
                                    onDismissRequest = { showAccountMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = "@${username.ifBlank { "member" }} (${if (isPremium) "PRO" else "FREE"})",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                Text(
                                                    text = userEmail ?: "Akun Google Aktif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = when (cloudSyncState) {
                                                        is UiState.Loading -> "Menyinkronkan cloud…"
                                                        is UiState.Success -> "Cloud tersinkron (${cloudSyncState.data.size})"
                                                        is UiState.Error -> "Sync cloud bermasalah"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (cloudSyncState is UiState.Error) UsCrimson else EmeraldSession
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = when (cloudSyncState) {
                                                    is UiState.Loading -> Icons.Default.CloudSync
                                                    is UiState.Success -> Icons.Default.CloudDone
                                                    is UiState.Error -> Icons.Default.CloudOff
                                                },
                                                contentDescription = null,
                                                tint = if (cloudSyncState is UiState.Error) UsCrimson else EmeraldSession
                                            )
                                        },
                                        onClick = { showAccountMenu = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isPremium) "Status Paket Premium" else "Upgrade Premium Rp 50.000", color = AmberAccent) },
                                        leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, tint = AmberAccent) },
                                        onClick = { showAccountMenu = false; onOpenPremiumUpgrade() },
                                        modifier = Modifier.testTag("menu_upgrade_premium")
                                    )
                                    if (isAdminUser) {
                                        DropdownMenuItem(
                                            text = { Text("Panel Admin & Payment Gateway", color = AmberAccent) },
                                            leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmberAccent) },
                                            onClick = { showAccountMenu = false; onOpenAdminPanel() }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sign_out_google), color = UsCrimson) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = UsCrimson) },
                                        onClick = { showAccountMenu = false; onSignOutClick() },
                                        modifier = Modifier.testTag("sign_out_button")
                                    )
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (currentTab) {
                        DashboardTab.HOME -> CommandCenterHomeTab(
                            agents = agents,
                            activeProfile = activeProfile,
                            totalAccountCount = totalCount,
                            maxAccountQuota = maxAccountQuota,
                            isPremium = isPremium,
                            freeDailyAiUsed = freeDailyAiUsed,
                            freeDailyAiLimit = freeDailyAiLimit,
                            popupAlert = popupAlert,
                            onDismissPopup = onDismissPopup,
                            onOpenAccount = onOpenAccount,
                            onOpenMonitoring = { onSelectTab(DashboardTab.MONITORING) },
                            onOpenGroupChat = { onSelectTab(DashboardTab.GROUP_CHAT) },
                            onOpenKontrolHp = onOpenKontrolHp,
                            onOpenAccountsRoster = { onSelectTab(DashboardTab.ACCOUNTS) },
                            onOpenConnect = onOpenConnectAgent,
                            onOpenHistory = onOpenHistory,
                            onOpenSettings = { onSelectTab(DashboardTab.SETTINGS) },
                            onOpenBroadcast = onOpenBroadcast,
                            onOpenTasks = onOpenTasks,
                            onOpenTempMail = onOpenTempMail,
                            tempMailUnreadCount = tempMailUnreadCount,
                            onOpenPremiumUpgrade = onOpenPremiumUpgrade
                        )

                        DashboardTab.MONITORING -> MonitoringTab(
                            agents = agents,
                            latencySamples = latencySamples,
                            totalAccountCount = totalCount,
                            ipTelemetry = ipTelemetry,
                            onSyncQuota = onSyncQuota,
                            onCheckNetworkIp = onCheckNetworkIp,
                            onOpenQuickDrawer = onOpenQuickDrawer
                        )

                        DashboardTab.GROUP_CHAT -> GroupChatTab(
                            agents = agents,
                            messages = groupMessages,
                            collisionMode = collisionMode,
                            isAgentBusy = isAgentBusy,
                            streamingAgentText = streamingAgentText,
                            onBackHome = { onSelectTab(DashboardTab.HOME) },
                            onSendMessage = onSendGroupMessage,
                            onOpenManageAgentRoles = onOpenManageAgentRoles,
                            onOpenTasks = onOpenTasks,
                            onOpenBroadcast = onOpenBroadcast,
                            onSyncQuota = onSyncQuota,
                            onOpenLinkedAccountBrowser = onOpenLinkedAccountBrowser
                        )

                        DashboardTab.ACCOUNTS -> AccountsRosterTab(
                            profiles = profiles,
                            agents = agents,
                            activeProfile = activeProfile,
                            totalCount = totalCount,
                            maxAccountQuota = maxAccountQuota,
                            isPremium = isPremium,
                            searchQuery = searchQuery,
                            platformFilter = platformFilter,
                            onSearchQueryChange = onSearchQueryChange,
                            onPlatformFilterChange = onPlatformFilterChange,
                            onOpenAccount = onOpenAccount,
                            onCreateMuseOtpClick = onOpenMuseOtpClick,
                            onBatchCreateClick = onBatchCreateClick,
                            onOpenImportBackup = onOpenImportBackup,
                            onExportVault = onExportVault,
                            onOpenConnectAgent = onOpenConnectAgent,
                            onOpenManageAgentRoles = onOpenManageAgentRoles,
                            onToggleAutoApprove = onToggleProfileAutoApprove,
                            onInspectQuota = onInspectQuota,
                            onTogglePin = onTogglePin,
                            onEditProfile = onEditProfile,
                            onClearSession = onClearSession,
                            onDeleteProfile = onDeleteProfile
                        )

                        DashboardTab.SETTINGS -> SettingsTab(
                            username = username,
                            isPremium = isPremium,
                            isAdminUser = isAdminUser,
                            defaultUsHub = defaultUsHub,
                            vpnState = vpnState,
                            globalProxyAddress = globalProxyAddress,
                            autoApproveGlobal = autoApproveGlobal,
                            popupNotifications = popupNotifications,
                            onToggleAutoApprove = onToggleAutoApproveGlobal,
                            onTogglePopupNotifications = onTogglePopupNotifications,
                            onOpenPremiumUpgrade = onOpenPremiumUpgrade,
                            onOpenUsLockInspector = onOpenUsLockInspector,
                            onOpenVpnManager = onOpenVpnManager,
                            onOpenConnectAgents = onOpenConnectAgent,
                            onOpenManageAgentRoles = onOpenManageAgentRoles,
                            onOpenAdminPanel = onOpenAdminPanel,
                            onSignOutClick = onSignOutClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandCenterBottomBar(
    currentTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit,
    onPlusCenterClick: () -> Unit
) {
    Surface(
        color = VaultSurface,
        border = BorderStroke(1.dp, VaultBorder),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                icon = Icons.Default.Home,
                label = "Home",
                selected = currentTab == DashboardTab.HOME || currentTab == DashboardTab.ACCOUNTS,
                tag = "nav_home",
                onClick = { onSelectTab(DashboardTab.HOME) }
            )
            BottomNavItem(
                icon = Icons.Default.MonitorHeart,
                label = "Monitor",
                selected = currentTab == DashboardTab.MONITORING,
                tag = "nav_monitoring",
                onClick = { onSelectTab(DashboardTab.MONITORING) }
            )

            // Center Prominent + Button
            Surface(
                onClick = onPlusCenterClick,
                shape = CircleShape,
                color = CobaltPrimary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(54.dp)
                    .testTag("fab_add_account")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Akun Muse", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }

            BottomNavItem(
                icon = Icons.Default.Forum,
                label = "Grup AI",
                selected = currentTab == DashboardTab.GROUP_CHAT,
                tag = "nav_group_chat",
                onClick = { onSelectTab(DashboardTab.GROUP_CHAT) }
            )
            BottomNavItem(
                icon = Icons.Default.Settings,
                label = "Setelan",
                selected = currentTab == DashboardTab.SETTINGS,
                tag = "nav_settings",
                onClick = { onSelectTab(DashboardTab.SETTINGS) }
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) CobaltBright else TextSecondary,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) CobaltBright else TextSecondary,
            maxLines = 1
        )
    }
}
