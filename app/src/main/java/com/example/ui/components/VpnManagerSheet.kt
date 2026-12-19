package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.VpnProfileEntity
import com.example.ui.IpTelemetryState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated
import com.example.uslock.UsHub
import com.example.vpn.VpnTunnelState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpnManagerSheet(
    vpnState: VpnTunnelState,
    vpnProfiles: List<VpnProfileEntity>,
    appOnlyScope: Boolean,
    globalProxyAddress: String,
    isPremium: Boolean,
    ipTelemetry: IpTelemetryState,
    onToggleAppOnlyScope: (Boolean) -> Unit,
    onSaveVpnConfig: (name: String, usHub: UsHub, rawConfig: String) -> Unit,
    onConnectVpn: (VpnProfileEntity) -> Unit,
    onDisconnectVpn: () -> Unit,
    onDeleteVpnProfile: (VpnProfileEntity) -> Unit,
    onSaveGlobalProxy: (String) -> Unit,
    onRequireUpgrade: () -> Unit,
    onCheckNetworkIp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showAddForm by remember { mutableStateOf(false) }
    var showVpnBookHelper by remember { mutableStateOf(false) }
    var configName by remember { mutableStateOf("US WireGuard 01") }
    var selectedHub by remember { mutableStateOf(UsHub.NEW_YORK) }
    var rawConfigText by remember { mutableStateOf("") }
    var proxyInput by remember(globalProxyAddress) { mutableStateOf(globalProxyAddress) }

    val confFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                if (content.isNotBlank()) {
                    rawConfigText = content
                    showAddForm = true
                }
            } catch (_: Exception) {
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val isConnected = vpnState is VpnTunnelState.Connected
                Surface(
                    shape = CircleShape,
                    color = (if (isConnected) EmeraldSession else CobaltPrimary).copy(alpha = 0.18f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = null,
                            tint = if (isConnected) EmeraldSession else CobaltBright
                        )
                    }
                }
                Column {
                    Text(
                        text = "VPN Built-In (WireGuard US)",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Tunnel langsung di dalam APK untuk daftar Muse AI / Meta AI",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldSession.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Impor WireGuard VPN & Proxy US GRATIS untuk semua akun. Batas paket Gratis hanya pada kuota pembuatan akun (maks. 5 akun).",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSession,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Live Tunnel Status Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = when (vpnState) {
                    is VpnTunnelState.Connected -> EmeraldSession.copy(alpha = 0.14f)
                    is VpnTunnelState.Error -> UsCrimson.copy(alpha = 0.14f)
                    else -> VaultSurfaceElevated
                },
                border = BorderStroke(
                    1.dp,
                    when (vpnState) {
                        is VpnTunnelState.Connected -> EmeraldSession
                        is VpnTunnelState.Error -> UsCrimson
                        else -> VaultBorder
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (vpnState) {
                        VpnTunnelState.Disconnected -> {
                            Text(
                                text = "Status VPN: OFF (Belum Terhubung)",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberAccent
                            )
                            Text(
                                text = "Multi Akun tidak menyertakan server VPN bawaan. Selama belum ada file .conf WireGuard US atau Proxy US yang terhubung, IP publik Anda tetap memakai jaringan asli (mis. Indonesia). Impor .conf WireGuard US milik Anda lalu ketuk Hubungkan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is VpnTunnelState.Connecting -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Menghubungkan ${vpnState.profileName}…",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                        is VpnTunnelState.Connected -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "TERHUBUNG • ${vpnState.profileName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldSession
                                    )
                                    Text(
                                        text = "Endpoint: ${vpnState.endpoint}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = MonoFontFamily
                                    )
                                    Text(
                                        text = "RX ${formatTrafficBytes(vpnState.rxBytes)} • TX ${formatTrafficBytes(vpnState.txBytes)} • ${
                                            if (vpnState.appOnlyScope) "Multi Akun Saja" else "Seluruh HP"
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = onDisconnectVpn,
                                    colors = ButtonDefaults.buttonColors(containerColor = UsCrimson),
                                    modifier = Modifier.testTag("vpn_disconnect_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Putus")
                                }
                            }
                        }
                        is VpnTunnelState.Error -> {
                            Text(
                                text = "Gagal Terhubung",
                                style = MaterialTheme.typography.titleMedium,
                                color = UsCrimson
                            )
                            Text(
                                text = vpnState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Scope Switch
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tunnel Khusus Aplikasi Multi Akun",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "Hanya browser Multi Akun yang lewat VPN (aplikasi lain tetap normal)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = appOnlyScope,
                        onCheckedChange = onToggleAppOnlyScope
                    )
                }
            }

            // Built-in VPNBook US auto-import helper (no signup, auto-catches .conf download)
            Button(
                onClick = { showVpnBookHelper = true },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vpn_open_vpnbook_button")
            ) {
                Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ambil WireGuard US Gratis (6 Provider)", fontWeight = FontWeight.Bold)
            }

            // Import / Add Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { confFileLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vpn_import_conf_button")
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Impor .conf")
                }

                Button(
                    onClick = { showAddForm = !showAddForm },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vpn_paste_conf_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (showAddForm) "Tutup Form" else "Tempel Config")
                }
            }

            AnimatedVisibility(visible = showAddForm) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VaultSurfaceElevated,
                    border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Tambah Profil WireGuard US", style = MaterialTheme.typography.titleMedium)

                        OutlinedTextField(
                            value = configName,
                            onValueChange = { configName = it },
                            label = { Text("Nama Server VPN US") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            UsHub.entries.forEach { hub ->
                                FilterChip(
                                    selected = selectedHub == hub,
                                    onClick = { selectedHub = hub },
                                    label = { Text("${hub.city}, ${hub.stateCode}") }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = rawConfigText,
                            onValueChange = { rawConfigText = it },
                            label = { Text("Isi Config WireGuard (.conf)") },
                            placeholder = {
                                Text(
                                    "[Interface]\nPrivateKey = ...\nAddress = 10.0.0.2/32\nDNS = 1.1.1.1\n\n[Peer]\nPublicKey = ...\nEndpoint = us-node:51820\nAllowedIPs = 0.0.0.0/0"
                                )
                            },
                            minLines = 5,
                            maxLines = 9,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vpn_config_textarea")
                        )

                        Button(
                            enabled = rawConfigText.isNotBlank(),
                            onClick = {
                                onSaveVpnConfig(configName, selectedHub, rawConfigText)
                                rawConfigText = ""
                                showAddForm = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vpn_save_config_button")
                        ) {
                            Text("Simpan Config VPN US")
                        }
                    }
                }
            }

            // Saved VPN Configs
            if (vpnProfiles.isNotEmpty()) {
                Text("Daftar Config WireGuard Tersimpan", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vpnProfiles.forEach { item ->
                        val isThisConnected = (vpnState as? VpnTunnelState.Connected)?.profileId == item.id
                        val hub = UsHub.fromId(item.usHubId)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isThisConnected) EmeraldSession.copy(alpha = 0.14f) else VaultSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isThisConnected) EmeraldSession else VaultBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.name} (${hub.stateCode})",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.endpointHost,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isThisConnected) {
                                    TextButton(onClick = onDisconnectVpn) {
                                        Text("Putus", color = UsCrimson)
                                    }
                                } else {
                                    Button(
                                        onClick = { onConnectVpn(item) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hubungkan")
                                    }
                                }

                                IconButton(onClick = { onDeleteVpnProfile(item) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Hapus VPN",
                                        tint = UsCrimson
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = VaultBorder)

            // Global US Proxy Tunnel Fallback (HTTP/HTTPS/SOCKS5)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Alternatif: Proxy US Global untuk Browser",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Jika memakai proxy US (HTTP/HTTPS/SOCKS5) alih-alih WireGuard, masukkan alamatnya di sini agar semua sesi akun otomatis lewat proxy US.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = proxyInput,
                        onValueChange = { proxyInput = it },
                        label = { Text("Proxy US Global (host:port)") },
                        placeholder = { Text("socks5://us-ip:1080 atau ip:port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSaveGlobalProxy(proxyInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary)
                    ) {
                        Text("Terapkan")
                    }
                }
            }

            // Live Public IP Check
            OutlinedButton(
                onClick = onCheckNetworkIp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Verifikasi IP Publik Sekarang (Harus US untuk Muse AI)")
            }

            when (ipTelemetry) {
                IpTelemetryState.Idle -> Unit
                IpTelemetryState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Mengecek IP jaringan…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is IpTelemetryState.Loaded -> {
                    val isUs = ipTelemetry.countryCode.equals("US", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isUs) EmeraldSession.copy(alpha = 0.14f) else AmberAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (isUs) EmeraldSession else AmberAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "IP: ${ipTelemetry.ip} • ${ipTelemetry.city}, ${ipTelemetry.country} (${ipTelemetry.countryCode})",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoFontFamily
                            )
                            if (ipTelemetry.isp.isNotBlank()) {
                                Text(
                                    text = ipTelemetry.isp,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (isUs) {
                                    "Siap! IP publik terdeteksi dari Amerika Serikat."
                                } else {
                                    "IP masih di ${ipTelemetry.countryCode} (${ipTelemetry.country}). Untuk IP US, hubungkan server WireGuard US (.conf) atau masukkan Proxy US asli di atas."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUs) EmeraldSession else AmberAccent
                            )
                        }
                    }
                }
                is IpTelemetryState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = UsCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ipTelemetry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }

    if (showVpnBookHelper) {
        VpnConfigBrowserSheet(
            onConfigImported = { providerLabel, rawConf ->
                onSaveVpnConfig(providerLabel, UsHub.NEW_YORK, rawConf)
                showVpnBookHelper = false
            },
            onDismiss = { showVpnBookHelper = false }
        )
    }
}

private fun formatTrafficBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
