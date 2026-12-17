package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountProfileEntity
import com.example.data.CloudAccountProfile
import com.example.data.PlatformPresets
import com.example.data.UiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBg
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.uslock.UsHub
import com.example.vpn.VpnTunnelState

@Composable
fun VaultDashboardScreen(
    profiles: List<AccountProfileEntity>,
    totalCount: Int,
    maxAccountQuota: Int,
    username: String,
    isPremium: Boolean,
    isAdminUser: Boolean,
    searchQuery: String,
    platformFilter: String,
    activeProfile: AccountProfileEntity?,
    defaultUsHub: UsHub,
    isMultiProfileSupported: Boolean,
    vpnState: VpnTunnelState,
    globalProxyAddress: String,
    userEmail: String?,
    cloudSyncState: UiState<List<CloudAccountProfile>>,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPlatformFilterChange: (String) -> Unit,
    onOpenAccount: (AccountProfileEntity) -> Unit,
    onCreateSingleClick: () -> Unit,
    onBatchCreateClick: () -> Unit,
    onOpenUsLockInspector: () -> Unit,
    onOpenVpnManager: () -> Unit,
    onOpenPremiumUpgrade: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onExportVault: () -> Unit,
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

    Scaffold(
        containerColor = VaultBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateSingleClick,
                containerColor = CobaltPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_account")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_account))
            }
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
                    .widthIn(max = 760.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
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
                        }
                        Text(
                            text = "@${username.ifBlank { "member" }} • ${defaultUsHub.city}, US",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    val isVpnOn = vpnState is VpnTunnelState.Connected || globalProxyAddress.isNotBlank()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isAdminUser) {
                            Surface(
                                onClick = onOpenAdminPanel,
                                shape = RoundedCornerShape(50),
                                color = AmberAccent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("dashboard_admin_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = "Panel Admin",
                                        tint = AmberAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "ADMIN",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AmberAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = onOpenVpnManager,
                            shape = RoundedCornerShape(50),
                            color = (if (isVpnOn) EmeraldSession else CobaltPrimary).copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                (if (isVpnOn) EmeraldSession else CobaltPrimary).copy(alpha = 0.65f)
                            ),
                            modifier = Modifier.testTag("dashboard_vpn_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VpnKey,
                                    contentDescription = "VPN US Built-In",
                                    tint = if (isVpnOn) EmeraldSession else CobaltBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (vpnState is VpnTunnelState.Connected) "VPN ON"
                                    else if (globalProxyAddress.isNotBlank()) "PROXY"
                                    else "VPN",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            onClick = onOpenUsLockInspector,
                            shape = RoundedCornerShape(50),
                            color = UsCrimson.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("us_lock_badge_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "US Lock Status",
                                    tint = UsCrimson,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "US•${defaultUsHub.stateCode}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
                                                text = "@${username.ifBlank { "member" }} (${if (isPremium) "PREMIUM" else "FREE"})",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = userEmail ?: "Akun Google Aktif",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = when (cloudSyncState) {
                                                    is UiState.Loading -> "Menyinkronkan cloud…"
                                                    is UiState.Success -> "Cloud Firestore tersinkron (${cloudSyncState.data.size})"
                                                    is UiState.Error -> "Sync cloud bermasalah"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when (cloudSyncState) {
                                                    is UiState.Error -> UsCrimson
                                                    else -> EmeraldSession
                                                }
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
                                            tint = when (cloudSyncState) {
                                                is UiState.Error -> UsCrimson
                                                else -> EmeraldSession
                                            }
                                        )
                                    },
                                    onClick = { showAccountMenu = false }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isPremium) "Status Paket Premium"
                                            else "Upgrade Premium Rp 50.000",
                                            color = AmberAccent
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = AmberAccent)
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        onOpenPremiumUpgrade()
                                    },
                                    modifier = Modifier.testTag("menu_upgrade_premium")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isPremium) "Ekspor Cadangan Akun"
                                            else "Ekspor Cadangan Akun (PRO)"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.FileDownload, contentDescription = null)
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        if (isPremium) onExportVault() else onOpenPremiumUpgrade()
                                    }
                                )
                                if (isAdminUser) {
                                    DropdownMenuItem(
                                        text = { Text("Panel Admin & Payment Gateway", color = AmberAccent) },
                                        leadingIcon = {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmberAccent)
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            onOpenAdminPanel()
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.sign_out_google),
                                            color = UsCrimson
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = null,
                                            tint = UsCrimson
                                        )
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        onSignOutClick()
                                    },
                                    modifier = Modifier.testTag("sign_out_button")
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Hero Capacity & US-Lock Card
                    item(key = "hero_card") {
                        VaultHeroCard(
                            totalCount = totalCount,
                            maxAccountQuota = maxAccountQuota,
                            isPremium = isPremium,
                            defaultUsHub = defaultUsHub,
                            isMultiProfileSupported = isMultiProfileSupported,
                            onCreateSingleClick = onCreateSingleClick,
                            onBatchCreateClick = onBatchCreateClick,
                            onInspectLockClick = onOpenUsLockInspector
                        )
                    }

                    // Premium Upgrade Promo Banner for Free tier
                    if (!isPremium) {
                        item(key = "upgrade_banner") {
                            Surface(
                                onClick = onOpenPremiumUpgrade,
                                shape = RoundedCornerShape(18.dp),
                                color = AmberAccent.copy(alpha = 0.13f),
                                border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("premium_upgrade_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = AmberAccent.copy(alpha = 0.22f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = AmberAccent)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Upgrade Premium • Rp 50.000 Sekali Bayar",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = AmberAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Buka 5.000 akun, Buat Massal, 5 Hub US, WireGuard VPN & Ekspor Backup.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active session banner if minimized
                    if (activeProfile != null) {
                        item(key = "active_banner") {
                            Surface(
                                onClick = { onOpenAccount(activeProfile) },
                                shape = RoundedCornerShape(16.dp),
                                color = EmeraldSession.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("resume_active_browser_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        tint = EmeraldSession
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Lanjutkan Sesi: #${activeProfile.slotNumber.toString().padStart(4, '0')} ${activeProfile.name}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = activeProfile.lastUrl,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSession,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "BUKA",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldSession
                                    )
                                }
                            }
                        }
                    }

                    // Search & Platform Filter Bar
                    item(key = "search_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = { Text(stringResource(R.string.search_accounts_hint)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "Bersihkan")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = VaultSurface,
                                    unfocusedContainerColor = VaultSurface,
                                    focusedBorderColor = CobaltPrimary,
                                    unfocusedBorderColor = VaultBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_accounts_input")
                            )

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val tags = listOf("ALL") + PlatformPresets.all.map { it.tag }
                                tags.forEach { tag ->
                                    val selected = platformFilter == tag
                                    val label = if (tag == "ALL") "Semua ($totalCount)" else tag
                                    Surface(
                                        onClick = { onPlatformFilterChange(tag) },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) CobaltPrimary else VaultSurfaceElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) CobaltBright else VaultBorder
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (profiles.isEmpty()) {
                        item(key = "empty_state") {
                            EmptyVaultCard(
                                hasSearch = searchQuery.isNotBlank() || platformFilter != "ALL",
                                isPremium = isPremium,
                                onCreateSingleClick = onCreateSingleClick,
                                onBatchCreateClick = onBatchCreateClick
                            )
                        }
                    } else {
                        items(profiles, key = { it.id }) { profile ->
                            AccountProfileCard(
                                profile = profile,
                                isActive = profile.id == activeProfile?.id,
                                onOpen = { onOpenAccount(profile) },
                                onTogglePin = { onTogglePin(profile) },
                                onEdit = { onEditProfile(profile) },
                                onClearSession = { onClearSession(profile) },
                                onDelete = { onDeleteProfile(profile) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultHeroCard(
    totalCount: Int,
    maxAccountQuota: Int,
    isPremium: Boolean,
    defaultUsHub: UsHub,
    isMultiProfileSupported: Boolean,
    onCreateSingleClick: () -> Unit,
    onBatchCreateClick: () -> Unit,
    onInspectLockClick: () -> Unit
) {
    val progress = (totalCount.toFloat() / maxAccountQuota.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val quotaLabel = if (isPremium) "5.000" else maxAccountQuota.toString()

    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, VaultBorder),
        color = VaultSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_us_vault_hero_1797522148650),
                contentDescription = "USVault Multi-Session Architecture",
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                VaultBg.copy(alpha = 0.72f),
                                VaultSurface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isPremium) "Paket Premium Lifetime" else "Paket Gratis (Maks 5 Akun)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isPremium) EmeraldSession else AmberAccent
                        )
                        Text(
                            text = "$totalCount / $quotaLabel Akun",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            fontFamily = MonoFontFamily
                        )
                    }

                    Surface(
                        onClick = onInspectLockClick,
                        shape = RoundedCornerShape(12.dp),
                        color = CobaltPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = CobaltBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Amerika Only",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { progress.coerceAtLeast(0.02f) },
                    color = if (isPremium) EmeraldSession else CobaltPrimary,
                    trackColor = VaultSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )

                Text(
                    text = "Lokasi APK & Browser: ${defaultUsHub.displayName} • ${
                        if (isMultiProfileSupported) "Isolasi ProfileStore Aktif" else "Cookie Vault Aktif"
                    }",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateSingleClick,
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_add_account_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.add_account))
                    }

                    OutlinedButton(
                        onClick = onBatchCreateClick,
                        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberAccent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_batch_create_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPremium) stringResource(R.string.batch_create) else "Massal (PRO)")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountProfileCard(
    profile: AccountProfileEntity,
    isActive: Boolean,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onClearSession: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hub = remember(profile.usHubId) { UsHub.fromId(profile.usHubId) }
    val accent = Color(profile.accentColorHex)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) CobaltPrimary.copy(alpha = 0.12f) else VaultSurface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) CobaltPrimary else VaultBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("account_card_${profile.slotNumber}")
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#${profile.slotNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile.hasActiveSession) {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldSession,
                            modifier = Modifier.size(8.dp)
                        ) {}
                    }
                }

                if (profile.usernameHint.isNotBlank()) {
                    Text(
                        text = profile.usernameHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CobaltBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${profile.platformTag} • ${hub.city}, US",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.proxyAddress.isNotBlank()) {
                        Text(
                            text = "• Proxy",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberAccent
                        )
                    }
                }
            }

            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (profile.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (profile.isPinned) "Lepas sematan" else "Sematkan akun",
                    tint = if (profile.isPinned) AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Opsi akun",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Buka di Browser") },
                        leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Akun & Proxy US") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.clear_session)) },
                        leadingIcon = { Icon(Icons.Default.CleaningServices, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onClearSession()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_account), color = UsCrimson) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = UsCrimson) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultCard(
    hasSearch: Boolean,
    isPremium: Boolean,
    onCreateSingleClick: () -> Unit,
    onBatchCreateClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = VaultSurface,
        border = BorderStroke(1.dp, VaultBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = CobaltPrimary.copy(alpha = 0.14f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = CobaltBright,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = if (hasSearch) "Akun Tidak Ditemukan" else stringResource(R.string.no_accounts_title),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Text(
                text = if (hasSearch) {
                    "Coba kata kunci atau filter platform lain."
                } else {
                    stringResource(R.string.no_accounts_desc)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnimatedVisibility(visible = !hasSearch) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCreateSingleClick,
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_create_first_button")
                    ) {
                        Text(stringResource(R.string.create_first_account))
                    }
                    OutlinedButton(
                        onClick = onBatchCreateClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_batch_create_button")
                    ) {
                        Text(
                            if (isPremium) "Buat 10 Akun Sekaligus"
                            else stringResource(R.string.create_10_accounts)
                        )
                    }
                }
            }
        }
    }
}
