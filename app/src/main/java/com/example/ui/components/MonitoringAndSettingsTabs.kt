package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentProfileEntity
import com.example.ui.IpTelemetryState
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
import com.example.vpn.VpnTunnelState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonitoringTab(
    agents: List<AgentProfileEntity>,
    latencySamples: List<Long>,
    totalAccountCount: Int,
    ipTelemetry: IpTelemetryState,
    onSyncQuota: () -> Unit,
    onCheckNetworkIp: () -> Unit,
    onOpenQuickDrawer: () -> Unit
) {
    var selectedIdx by remember(agents.size) { mutableIntStateOf(0) }
    val selectedAgent = agents.getOrNull(selectedIdx.coerceIn(0, (agents.size - 1).coerceAtLeast(0)))
    val fmt = remember { SimpleDateFormat("dd MMM HH.mm", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (agents.isNotEmpty()) {
            item(key = "agent_selector") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    agents.forEachIndexed { idx, ag ->
                        FilterChip(
                            selected = idx == selectedIdx,
                            onClick = { selectedIdx = idx },
                            label = { Text("@${ag.name}") }
                        )
                    }
                }
            }
        }

        // Usage Card
        item(key = "usage_card") {
            val weeklyPct = selectedAgent?.weeklyPercent ?: 0
            val tokenPct = (((selectedAgent?.localTokensUsed ?: 0L) % 1000L) / 10L).toInt().coerceIn(0, 100)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("USAGE • ${selectedAgent?.name ?: "Belum ada Agent"}", style = MaterialTheme.typography.labelMedium, color = CobaltBright)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Weekly terpakai", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "$weeklyPct% • sisa ${100 - weeklyPct}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = MonoFontFamily,
                                color = CobaltBright
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (weeklyPct / 100f).coerceIn(0.03f, 1f) },
                            color = CobaltPrimary,
                            trackColor = VaultSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }

                    // 10-Segment Token Bar
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Token tambahan", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "$tokenPct% terpakai",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSession
                            )
                        }
                        val filledSegments = ((tokenPct / 10).coerceAtLeast(if ((selectedAgent?.localTokensUsed ?: 0L) > 0) 1 else 0)).coerceIn(0, 10)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            repeat(10) { idx ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (idx < filledSegments) EmeraldSession else VaultSurfaceElevated)
                                )
                            }
                        }
                        Text(
                            text = "Total token lokal: ${selectedAgent?.localTokensUsed ?: 0L} • Role: ${selectedAgent?.roleBadge ?: "-"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Status & Sync Cards
        item(key = "status_sync_row") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VaultSurface,
                    border = BorderStroke(1.dp, VaultBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("STATUS", style = MaterialTheme.typography.labelSmall, color = CobaltBright)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Badge", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (selectedAgent?.isConnected != false) "AKTIF" else "OFF",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSession,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Urutan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("#${selectedAgent?.priorityOrder ?: 1}", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Akun Muse", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$totalAccountCount", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VaultSurface,
                    border = BorderStroke(1.dp, VaultBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SYNC & JARINGAN", style = MaterialTheme.typography.labelSmall, color = CobaltBright)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sync", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = fmt.format(Date(selectedAgent?.lastSyncAt ?: System.currentTimeMillis())),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Latensi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${selectedAgent?.lastLatencyMs ?: latencySamples.lastOrNull() ?: 0L} ms",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoFontFamily,
                                color = EmeraldSession
                            )
                        }
                        val ipBadge = when (ipTelemetry) {
                            is IpTelemetryState.Loaded -> "${ipTelemetry.city}, ${ipTelemetry.countryCode}"
                            IpTelemetryState.Loading -> "Mengecek…"
                            is IpTelemetryState.Error -> "Gagal Cek"
                            IpTelemetryState.Idle -> "Belum dicek"
                        }
                        val ipColor = when (ipTelemetry) {
                            is IpTelemetryState.Loaded -> if (ipTelemetry.countryCode.equals("US", true)) EmeraldSession else AmberAccent
                            is IpTelemetryState.Error -> UsCrimson
                            else -> CobaltBright
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("IP Publik", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(ipBadge, style = MaterialTheme.typography.labelSmall, color = ipColor)
                        }
                    }
                }
            }
        }

        // Latency Sparkline Chart
        item(key = "latency_chart") {
            val latest = latencySamples.lastOrNull() ?: 0L
            val peak = latencySamples.maxOrNull() ?: 0L
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Grafik Latensi Jaringan", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            text = "Terbaru $latest ms • Puncak $peak ms",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = CobaltBright
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(VaultSurfaceElevated, RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        val pts = if (latencySamples.size >= 2) latencySamples else listOf(220L, 260L, 240L)
                        val maxVal = (pts.maxOrNull() ?: 400L).coerceAtLeast(100L).toFloat()
                        val minVal = 0f
                        val stepX = size.width / (pts.size - 1).coerceAtLeast(1)

                        val linePath = Path()
                        pts.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val norm = ((v.toFloat() - minVal) / (maxVal - minVal)).coerceIn(0.05f, 0.95f)
                            val y = size.height * (1f - norm)
                            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                            drawCircle(color = CobaltBright, radius = 5f, center = Offset(x, y))
                        }
                        drawPath(
                            path = linePath,
                            color = CobaltPrimary,
                            style = Stroke(width = 4f, cap = StrokeCap.Round)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onSyncQuota, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Kuota")
                        }
                        OutlinedButton(onClick = onCheckNetworkIp, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cek IP Asli")
                        }
                    }

                    Button(
                        onClick = onOpenQuickDrawer,
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buka Kontrol Cepat Agent")
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTab(
    username: String,
    isPremium: Boolean,
    isAdminUser: Boolean,
    defaultUsHub: UsHub,
    vpnState: VpnTunnelState,
    globalProxyAddress: String,
    autoApproveGlobal: Boolean,
    popupNotifications: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onTogglePopupNotifications: (Boolean) -> Unit,
    onOpenPremiumUpgrade: () -> Unit,
    onOpenUsLockInspector: () -> Unit,
    onOpenVpnManager: () -> Unit,
    onOpenConnectAgents: () -> Unit,
    onOpenManageAgentRoles: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSignOutClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "tier_card") {
            Surface(
                onClick = onOpenPremiumUpgrade,
                shape = RoundedCornerShape(18.dp),
                color = (if (isPremium) EmeraldSession else AmberAccent).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, (if (isPremium) EmeraldSession else AmberAccent).copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = if (isPremium) EmeraldSession else AmberAccent,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPremium) "Multi Akun PRO Lifetime (@$username)" else "Paket Gratis (@$username)",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isPremium) {
                                "Kuota 5.000 Akun • Buat Massal • Semua Fitur Gratis Terbuka"
                            } else {
                                "Maks. 5 Akun • Semua Fitur Lain Gratis • Ketuk untuk Upgrade 5.000 Akun"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isPremium) EmeraldSession else AmberAccent
                        )
                    }
                }
            }
        }

        item(key = "command_controls") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Kontrol Command Center", style = MaterialTheme.typography.titleSmall, color = CobaltBright)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Approve Global", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                            Text(
                                text = "Otomatis jalankan langkah lanjutan tanpa konfirmasi manual",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = autoApproveGlobal, onCheckedChange = onToggleAutoApprove)
                    }
                    HorizontalDivider(color = VaultBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Popup Notifikasi", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                            Text(
                                text = "Tampilkan banner laporan AI Muse di Beranda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = popupNotifications, onCheckedChange = onTogglePopupNotifications)
                    }
                    HorizontalDivider(color = VaultBorder)
                    OutlinedButton(onClick = onOpenManageAgentRoles, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Atur Tugas AI Muse & Anti-Tabrakan")
                    }
                    OutlinedButton(onClick = onOpenConnectAgents, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Agent Gemini & OpenAI API")
                    }
                }
            }
        }

        item(key = "us_network_controls") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lokasi Amerika & Jaringan", style = MaterialTheme.typography.titleSmall, color = CobaltBright)
                    OutlinedButton(onClick = onOpenUsLockInspector, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = UsCrimson, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Hub US Terkunci: ${defaultUsHub.displayName}")
                    }
                    val vpnSummary = when {
                        vpnState is VpnTunnelState.Connected -> "Terhubung: ${vpnState.profileName}"
                        globalProxyAddress.isNotBlank() -> "Proxy Global: $globalProxyAddress"
                        else -> "Siap (Konfigurasi WireGuard US / Proxy)"
                    }
                    OutlinedButton(onClick = onOpenVpnManager, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.VpnKey, contentDescription = null, tint = CobaltBright, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("VPN & Proxy US: $vpnSummary")
                    }
                }
            }
        }

        if (isAdminUser) {
            item(key = "admin_shortcut") {
                Button(
                    onClick = onOpenAdminPanel,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().testTag("settings_admin_panel_button")
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buka Panel Admin & Payment Gateway", fontWeight = FontWeight.Bold)
                }
            }
        }

        item(key = "sign_out_card") {
            OutlinedButton(
                onClick = onSignOutClick,
                border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = UsCrimson),
                modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Keluar Akun Google")
            }
        }
    }
}
