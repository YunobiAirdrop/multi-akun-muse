package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountProfileEntity
import com.example.data.AgentProfileEntity
import com.example.data.AgentProviderType
import com.example.data.PlatformPresets
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.uslock.UsHub

@Composable
fun AccountsRosterTab(
    profiles: List<AccountProfileEntity>,
    agents: List<AgentProfileEntity>,
    activeProfile: AccountProfileEntity?,
    totalCount: Int,
    maxAccountQuota: Int,
    isPremium: Boolean,
    searchQuery: String,
    platformFilter: String,
    onSearchQueryChange: (String) -> Unit,
    onPlatformFilterChange: (String) -> Unit,
    onOpenAccount: (AccountProfileEntity) -> Unit,
    onCreateMuseOtpClick: () -> Unit,
    onBatchCreateClick: () -> Unit,
    onOpenImportBackup: () -> Unit,
    onExportVault: () -> Unit,
    onOpenConnectAgent: () -> Unit,
    onOpenManageAgentRoles: () -> Unit,
    onToggleAutoApprove: (AccountProfileEntity) -> Unit,
    onInspectQuota: (AccountProfileEntity) -> Unit,
    onTogglePin: (AccountProfileEntity) -> Unit,
    onEditProfile: (AccountProfileEntity) -> Unit,
    onClearSession: (AccountProfileEntity) -> Unit,
    onDeleteProfile: (AccountProfileEntity) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { profiles.size.coerceAtLeast(1) })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quota + Backup Bar
        item(key = "accounts_header_bar") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Daftar Akun Muse ($totalCount / $maxAccountQuota)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("Ketuk 2x kartu di bawah untuk cek kuota & VM ID", style = MaterialTheme.typography.labelSmall, color = CobaltBright)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                onClick = onOpenImportBackup,
                                shape = RoundedCornerShape(10.dp),
                                color = VaultSurfaceElevated,
                                border = BorderStroke(1.dp, VaultBorder),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.FileUpload, contentDescription = null, tint = CobaltBright, modifier = Modifier.size(14.dp))
                                    Text("Import", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                            Surface(
                                onClick = onExportVault,
                                shape = RoundedCornerShape(10.dp),
                                color = VaultSurfaceElevated,
                                border = BorderStroke(1.dp, VaultBorder),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = EmeraldSession, modifier = Modifier.size(14.dp))
                                    Text("Ekspor", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onCreateMuseOtpClick,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D28D9)),
                            modifier = Modifier.weight(1f).testTag("roster_add_muse_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tambah Akun Muse", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onBatchCreateClick,
                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberAccent),
                            modifier = Modifier.weight(0.85f).testTag("roster_batch_button")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPremium) "Massal" else "Massal PRO")
                        }
                    }
                }
            }
        }

        // Featured Arc Muse Carousel (Double Tap to Check Quota)
        if (profiles.isNotEmpty()) {
            item(key = "arc_muse_carousel") {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val item = profiles[page]
                    val cardAccent = Color(item.accentColorHex)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(item.id) {
                                detectTapGestures(
                                    onTap = { onOpenAccount(item) },
                                    onDoubleTap = { onInspectQuota(item) }
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(cardAccent.copy(alpha = 0.85f), Color(0xFF0F172A))
                                    )
                                )
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.name} • #${item.slotNumber.toString().padStart(4, '0')}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.usernameHint.ifBlank { item.platformTag },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        onClick = { onToggleAutoApprove(item) },
                                        shape = RoundedCornerShape(50),
                                        color = (if (item.autoApprove) EmeraldSession else AmberAccent).copy(alpha = 0.25f),
                                        border = BorderStroke(1.dp, if (item.autoApprove) EmeraldSession else AmberAccent),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = if (item.autoApprove) "AUTO-APPROVE" else "MANUAL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "VM ID: ${item.vmId.ifBlank { "Siap di-provisioning" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = "${item.weeklyUsagePercent}% • Weekly",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = Color.White
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { (item.weeklyUsagePercent / 100f).coerceIn(0.03f, 1f) },
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter
        item(key = "roster_search_filter") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    modifier = Modifier.fillMaxWidth().testTag("search_accounts_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tags = listOf("ALL") + PlatformPresets.all.map { it.tag }
                    tags.forEach { tag ->
                        val selected = platformFilter == tag
                        Surface(
                            onClick = { onPlatformFilterChange(tag) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) CobaltPrimary else VaultSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) CobaltBright else VaultBorder),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (tag == "ALL") "Semua ($totalCount)" else tag,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // ALL CARDS List
        item(key = "all_cards_header") {
            Text("ALL CARDS", style = MaterialTheme.typography.labelLarge, color = CobaltBright)
        }

        if (profiles.isEmpty()) {
            item(key = "empty_roster") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VaultSurface,
                    border = BorderStroke(1.dp, VaultBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Belum Ada Akun Terdaftar", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            text = "Tap Tambah Akun Muse untuk membuat akun dengan Email + OTP tanpa ribet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(profiles, key = { it.id }) { profile ->
                RosterAccountRow(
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

        // Agent API Section (Matching Screenshot 1)
        item(key = "agent_api_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = VaultBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Agent API & Grup AI Muse", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Surface(
                        onClick = onOpenManageAgentRoles,
                        shape = RoundedCornerShape(10.dp),
                        color = CobaltPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.5f)),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = CobaltBright, modifier = Modifier.size(14.dp))
                            Text("Atur Tugas", style = MaterialTheme.typography.labelSmall, color = CobaltBright)
                        }
                    }
                }

                agents.forEach { ag ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VaultSurface,
                        border = BorderStroke(1.dp, VaultBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(ag.avatarColorHex).copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(ag.name.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(ag.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    SmallBadge(ag.roleBadge, CobaltBright)
                                    SmallBadge("#${ag.priorityOrder}", AmberAccent)
                                }
                                Text(
                                    text = "${if (ag.providerType == AgentProviderType.GEMINI_BUILTIN) "Gemini Bawaan" else "OpenAI-compatible"} • ${ag.modelId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Terhubung: ${if (ag.isConnected) "OK" else "Error"} • Token lokal: ${ag.localTokensUsed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = if (ag.isConnected) EmeraldSession else UsCrimson
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenConnectAgent,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().testTag("roster_connect_api_button")
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Agent API di Connect", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RosterAccountRow(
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
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) CobaltPrimary.copy(alpha = 0.12f) else VaultSurface,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) CobaltPrimary else VaultBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("account_card_${profile.slotNumber}")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("#${profile.slotNumber}", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(profile.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (profile.usernameHint.isNotBlank()) {
                    Text(profile.usernameHint, style = MaterialTheme.typography.bodySmall, color = CobaltBright, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = "${profile.platformTag} • ${hub.city}, US • ${profile.weeklyUsagePercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (profile.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (profile.isPinned) "Lepas sematan" else "Sematkan akun",
                    tint = if (profile.isPinned) AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opsi akun", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Buka di Browser") },
                        leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Akun & Proxy") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { menuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset Sesi & Cookie") },
                        leadingIcon = { Icon(Icons.Default.CleaningServices, contentDescription = null) },
                        onClick = { menuExpanded = false; onClearSession() }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Hapus Akun", color = UsCrimson) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = UsCrimson) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}
