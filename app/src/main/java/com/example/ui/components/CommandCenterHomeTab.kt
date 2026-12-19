package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountProfileEntity
import com.example.data.AgentProfileEntity
import com.example.ui.PopupAlertBanner
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CommandCenterHomeTab(
    agents: List<AgentProfileEntity>,
    activeProfile: AccountProfileEntity?,
    totalAccountCount: Int,
    maxAccountQuota: Int,
    isPremium: Boolean,
    freeDailyAiUsed: Int,
    freeDailyAiLimit: Int,
    popupAlert: PopupAlertBanner?,
    onDismissPopup: () -> Unit,
    onOpenAccount: (AccountProfileEntity) -> Unit,
    onOpenMonitoring: () -> Unit,
    onOpenGroupChat: () -> Unit,
    onOpenKontrolHp: () -> Unit,
    onOpenAccountsRoster: () -> Unit,
    onOpenConnect: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBroadcast: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTempMail: () -> Unit = {},
    tempMailUnreadCount: Int = 0,
    onOpenPremiumUpgrade: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { agents.size.coerceAtLeast(1) })
    val timeFmt = SimpleDateFormat("dd MMM HH.mm", Locale.US)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (popupAlert != null) {
            item(key = "popup_banner") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = (if (popupAlert.isError) UsCrimson else CobaltPrimary).copy(alpha = 0.18f),
                    border = BorderStroke(
                        1.dp,
                        (if (popupAlert.isError) UsCrimson else CobaltBright).copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = if (popupAlert.isError) UsCrimson else CobaltBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(popupAlert.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = popupAlert.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onDismissPopup) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup notifikasi", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Status Agent Carousel
        item(key = "status_agent_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Status AI Muse & Agent",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${agents.count { it.isConnected }} aktif • $totalAccountCount/$maxAccountQuota akun",
                        style = MaterialTheme.typography.labelMedium,
                        color = CobaltBright
                    )
                }

                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val agent = agents.getOrNull(page)
                    val cardStart = if (page % 2 == 0) Color(0xFF1D4ED8) else Color(0xFF047857)
                    val cardEnd = if (page % 2 == 0) Color(0xFF1E3A8A) else Color(0xFF065F46)

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGroupChat() }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.linearGradient(listOf(cardStart, cardEnd)))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(agent?.avatarColorHex ?: 0xFFF59E0BL),
                                            border = BorderStroke(2.dp, Color.White.copy(alpha = 0.5f)),
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = (agent?.name ?: "AI").take(2).uppercase(),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = agent?.name ?: "Belum ada Agent",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                SmallBadge(agent?.roleBadge ?: "muse-ai", Color.White)
                                            }
                                            Text(
                                                text = agent?.customTaskInstruction?.takeIf { it.isNotBlank() }
                                                    ?: "Urutan #${agent?.priorityOrder ?: 1} • ${agent?.modelId ?: "gemini-4-hydrogen"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = EmeraldSession
                                        ) {
                                            Text(
                                                text = if (agent?.isConnected != false) "AKTIF" else "OFF",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Black,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = onOpenGroupChat,
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.16f),
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.NorthEast,
                                                    contentDescription = "Buka Grup Komando",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val weeklyPct = agent?.weeklyPercent ?: 0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Weekly terpakai", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
                                        Text(
                                            text = "$weeklyPct% • sisa ${100 - weeklyPct}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = MonoFontFamily,
                                            color = Color.White
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (weeklyPct / 100f).coerceIn(0.03f, 1f) },
                                        color = Color.White,
                                        trackColor = Color.White.copy(alpha = 0.24f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Token lokal: ${agent?.localTokensUsed ?: 0L}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = "Sync: ${timeFmt.format(Date(agent?.lastSyncAt ?: System.currentTimeMillis()))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Pager Dots
                if (agents.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(agents.size.coerceAtMost(8)) { idx ->
                            val selected = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (selected) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) CobaltBright else VaultBorder)
                            )
                        }
                    }
                }
            }
        }

        // 9-Tile MENU Grid
        item(key = "menu_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "MENU",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuGridTile("Monitoring", Icons.Default.MonitorHeart, CobaltPrimary, Modifier.weight(1f), "menu_monitoring", onOpenMonitoring)
                        MenuGridTile("Group Chat", Icons.Default.Forum, Color(0xFF0F766E), Modifier.weight(1f), "menu_group_chat", onOpenGroupChat)
                        MenuGridTile("Kontrol HP", Icons.Default.TouchApp, Color(0xFF7C3AED), Modifier.weight(1f), "menu_kontrol_hp", onOpenKontrolHp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuGridTile("Daftar Akun", Icons.Default.People, Color(0xFF6D28D9), Modifier.weight(1f), "menu_daftar_akun", onOpenAccountsRoster)
                        MenuGridTile("Connect", Icons.Default.Link, EmeraldSession, Modifier.weight(1f), "menu_connect", onOpenConnect)
                        MenuGridTile("Riwayat", Icons.Default.History, Color(0xFF475569), Modifier.weight(1f), "menu_riwayat", onOpenHistory)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuGridTile("Pengaturan", Icons.Default.Settings, Color(0xFF475569), Modifier.weight(1f), "menu_pengaturan", onOpenSettings)
                        MenuGridTile("Broadcast", Icons.AutoMirrored.Filled.Send, CobaltBright, Modifier.weight(1f), "menu_broadcast", onOpenBroadcast)
                        MenuGridTile("Tugas & Laporan", Icons.Default.Assignment, Color(0xFF2563EB), Modifier.weight(1f), "menu_tugas_laporan", onOpenTasks)
                    }
                }
            }
        }

        // Built-in Temp Mail + Auto-OTP quick card
        item(key = "tempmail_shortcut") {
            Surface(
                onClick = onOpenTempMail,
                shape = RoundedCornerShape(16.dp),
                color = EmeraldSession.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_tempmail_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = EmeraldSession.copy(alpha = 0.22f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldSession)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Temp Mail + Auto-OTP",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldSession.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = if (tempMailUnreadCount > 0) "$tempMailUnreadCount BARU" else "GRATIS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSession,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Email sementara Mail.tm / Mail.gw dengan notifikasi & isi OTP otomatis saat daftar Muse.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("BUKA", style = MaterialTheme.typography.labelLarge, color = EmeraldSession, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Browser Resume Banner
        if (activeProfile != null) {
            item(key = "active_browser_shortcut") {
                Surface(
                    onClick = { onOpenAccount(activeProfile) },
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldSession.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = EmeraldSession)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lanjutkan Sesi: #${activeProfile.slotNumber.toString().padStart(4, '0')} ${activeProfile.name}",
                                style = MaterialTheme.typography.titleSmall,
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
                        Text("BUKA", style = MaterialTheme.typography.labelLarge, color = EmeraldSession)
                    }
                }
            }
        }

        // Free vs Premium Card
        if (!isPremium) {
            item(key = "free_vs_pro_spotlight") {
                Surface(
                    onClick = onOpenPremiumUpgrade,
                    shape = RoundedCornerShape(18.dp),
                    color = AmberAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("home_upgrade_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Paket Gratis ($totalAccountCount/$maxAccountQuota Akun)",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Semua fitur (Temp Mail Auto-OTP, VPN/Proxy US, 5 Hub Kota, Mode Desktop, Auto-Fill & Multi-Agent AI) GRATIS! Upgrade Rp 50.000 sekali bayar hanya untuk buka kuota hingga 5.000 akun & Buat Massal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuGridTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = tint,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
