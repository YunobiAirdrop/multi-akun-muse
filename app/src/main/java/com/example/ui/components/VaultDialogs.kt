package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountProfileEntity
import com.example.data.AccountRepository
import com.example.data.PlatformPresets
import com.example.ui.IpTelemetryState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock

@Composable
fun CreateAccountDialog(
    defaultUsHub: UsHub,
    remainingSlots: Int,
    maxAccountQuota: Int,
    isPremium: Boolean,
    onRequireUpgrade: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        platformTag: String,
        usernameHint: String,
        startUrl: String,
        usHub: UsHub,
        proxyAddress: String,
        openNow: Boolean
    ) -> Unit
) {
    var selectedPlatform by remember { mutableStateOf(PlatformPresets.all.first()) }
    var name by remember { mutableStateOf("") }
    var usernameHint by remember { mutableStateOf("") }
    var startUrl by remember { mutableStateOf(PlatformPresets.all.first().defaultUrl) }
    var selectedHub by remember { mutableStateOf(if (isPremium) defaultUsHub else UsHub.NEW_YORK) }
    var proxyAddress by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, contentDescription = null, tint = CobaltPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Buat Sesi Akun Baru", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sisa kuota vault: $remainingSlots dari $maxAccountQuota akun",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (remainingSlots > 0) EmeraldSession else AmberAccent
                )

                Text("Platform", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformPresets.all.forEach { preset ->
                        FilterChip(
                            selected = selectedPlatform.tag == preset.tag,
                            onClick = {
                                selectedPlatform = preset
                                startUrl = preset.defaultUrl
                            },
                            label = { Text(preset.tag) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Profil Akun") },
                    placeholder = { Text("Contoh: FB Bisnis US 01") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_account_name_input")
                )

                OutlinedTextField(
                    value = usernameHint,
                    onValueChange = { usernameHint = it },
                    label = { Text("Catatan Email / ID (Opsional)") },
                    placeholder = { Text("contoh@email.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = startUrl,
                    onValueChange = { startUrl = it },
                    label = { Text("URL Awal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (isPremium) "Kota Lokasi Amerika (US Only 🔒)" else "Kota Lokasi Amerika (Free: New York • Kota lain PRO)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsHub.entries.forEach { hub ->
                        val unlocked = isPremium || hub == UsHub.NEW_YORK
                        FilterChip(
                            selected = selectedHub == hub,
                            onClick = {
                                if (unlocked) selectedHub = hub else onRequireUpgrade()
                            },
                            label = {
                                Text(
                                    if (unlocked) "${hub.city}, ${hub.stateCode}"
                                    else "${hub.city} (PRO)"
                                )
                            }
                        )
                    }
                }

                if (isPremium) {
                    OutlinedTextField(
                        value = proxyAddress,
                        onValueChange = { proxyAddress = it },
                        label = { Text("Proxy US Opsional (host:port)") },
                        placeholder = { Text("192.0.2.10:8080 (kosongkan jika langsung)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedButton(
                        onClick = onRequireUpgrade,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Proxy US Khusus Akun & 5 Hub Kota (Premium)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name,
                        selectedPlatform.tag,
                        usernameHint,
                        startUrl,
                        selectedHub,
                        proxyAddress,
                        true
                    )
                },
                modifier = Modifier.testTag("confirm_create_account_button")
            ) {
                Text("Buat & Buka")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
                TextButton(
                    onClick = {
                        onCreate(
                            name,
                            selectedPlatform.tag,
                            usernameHint,
                            startUrl,
                            selectedHub,
                            proxyAddress,
                            false
                        )
                    }
                ) {
                    Text("Simpan Saja")
                }
            }
        }
    )
}

@Composable
fun BatchCreateDialog(
    defaultUsHub: UsHub,
    remainingSlots: Int,
    onDismiss: () -> Unit,
    onBatchCreate: (count: Int, prefix: String, platformTag: String, startUrl: String, usHub: UsHub) -> Unit
) {
    var selectedCount by remember { mutableIntStateOf(10.coerceAtMost(remainingSlots.coerceAtLeast(1))) }
    var customCountText by remember { mutableStateOf("10") }
    var selectedPlatform by remember { mutableStateOf(PlatformPresets.all.first()) }
    var prefix by remember { mutableStateOf("FB US") }
    var selectedHub by remember { mutableStateOf(defaultUsHub) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = AmberAccent)
                Spacer(Modifier.width(8.dp))
                Text("Buat Banyak Akun (Hingga 5.000)")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Setiap akun mendapat profil browser & penyimpanan cookie terpisah secara otomatis. Sisa kuota: $remainingSlots.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Jumlah Akun Sekaligus", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(10, 50, 100, 500, 1000).forEach { qty ->
                        val clamped = qty.coerceAtMost(remainingSlots.coerceAtLeast(1))
                        FilterChip(
                            selected = selectedCount == qty,
                            onClick = {
                                selectedCount = clamped
                                customCountText = clamped.toString()
                            },
                            label = { Text("+$qty") }
                        )
                    }
                }

                OutlinedTextField(
                    value = customCountText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        customCountText = digits
                        val parsed = digits.toIntOrNull()
                        if (parsed != null) {
                            selectedCount = parsed.coerceIn(1, remainingSlots.coerceAtLeast(1))
                        }
                    },
                    label = { Text("Jumlah Kustom (Maks $remainingSlots)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_count_input")
                )

                Text("Platform Target", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformPresets.all.forEach { preset ->
                        FilterChip(
                            selected = selectedPlatform.tag == preset.tag,
                            onClick = {
                                selectedPlatform = preset
                                prefix = "${preset.tag} US"
                            },
                            label = { Text(preset.tag) }
                        )
                    }
                }

                OutlinedTextField(
                    value = prefix,
                    onValueChange = { prefix = it },
                    label = { Text("Awalan Nama Akun") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Lokasi US Default", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsHub.entries.forEach { hub ->
                        FilterChip(
                            selected = selectedHub == hub,
                            onClick = { selectedHub = hub },
                            label = { Text("${hub.city}, ${hub.stateCode}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = remainingSlots > 0,
                onClick = {
                    val finalCount = (customCountText.toIntOrNull() ?: selectedCount)
                        .coerceIn(1, remainingSlots.coerceAtLeast(1))
                    onBatchCreate(
                        finalCount,
                        prefix,
                        selectedPlatform.tag,
                        selectedPlatform.defaultUrl,
                        selectedHub
                    )
                },
                modifier = Modifier.testTag("confirm_batch_create_button")
            ) {
                Text("Buat $selectedCount Akun")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun EditAccountDialog(
    profile: AccountProfileEntity,
    isPremium: Boolean,
    onRequireUpgrade: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (name: String, hint: String, hub: UsHub, proxy: String) -> Unit
) {
    var name by remember { mutableStateOf(profile.name) }
    var hint by remember { mutableStateOf(profile.usernameHint) }
    var hub by remember { mutableStateOf(UsHub.fromId(profile.usHubId)) }
    var proxy by remember { mutableStateOf(profile.proxyAddress) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Akun #${profile.slotNumber.toString().padStart(4, '0')}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Akun") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hint,
                    onValueChange = { hint = it },
                    label = { Text("Catatan Email / ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Lokasi US (Amerika Only 🔒)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsHub.entries.forEach { item ->
                        val unlocked = isPremium || item == UsHub.NEW_YORK
                        FilterChip(
                            selected = hub == item,
                            onClick = { if (unlocked) hub = item else onRequireUpgrade() },
                            label = {
                                Text(
                                    if (unlocked) "${item.city}, ${item.stateCode}"
                                    else "${item.city} (PRO)"
                                )
                            }
                        )
                    }
                }
                if (isPremium) {
                    OutlinedTextField(
                        value = proxy,
                        onValueChange = { proxy = it },
                        label = { Text("Proxy US Khusus Akun Ini (host:port)") },
                        placeholder = { Text("Kosongkan untuk koneksi langsung") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedButton(
                        onClick = onRequireUpgrade,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Proxy US Khusus Akun (Khusus Premium)")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, hint, hub, proxy) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAccountSwitcherSheet(
    profiles: List<AccountProfileEntity>,
    activeProfileId: Long?,
    maxAccountQuota: Int,
    onSelectProfile: (AccountProfileEntity) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(profiles, query) {
        if (query.isBlank()) {
            profiles
        } else {
            val q = query.trim().lowercase()
            profiles.filter {
                it.name.lowercase().contains(q) ||
                    it.platformTag.lowercase().contains(q) ||
                    it.usernameHint.lowercase().contains(q) ||
                    it.slotNumber.toString().contains(q)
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
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Ganti Sesi Akun Instan",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${profiles.size} dari $maxAccountQuota akun tersimpan tanpa logout",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onCreateNew) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah akun baru")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari slot # atau nama akun…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    val isCurrent = item.id == activeProfileId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) CobaltPrimary.copy(alpha = 0.16f) else VaultSurfaceElevated,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) CobaltPrimary else VaultBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProfile(item) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(item.accentColorHex).copy(alpha = 0.22f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "#${item.slotNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(item.accentColorHex),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.platformTag} • ${UsHub.fromId(item.usHubId).city}, US",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isCurrent) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldSession.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "AKTIF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSession,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsLockInspectorSheet(
    activeHub: UsHub,
    isMultiProfileSupported: Boolean,
    isPremium: Boolean,
    ipTelemetry: IpTelemetryState,
    onSelectUsHub: (UsHub) -> Unit,
    onRequireUpgrade: () -> Unit,
    onCheckNetworkIp: () -> Unit,
    onDismiss: () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = UsCrimson.copy(alpha = 0.18f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = UsCrimson)
                    }
                }
                Column {
                    Text(
                        text = "Kunci Lokasi Amerika (US Only)",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Negara dikunci permanen ke United States",
                        style = MaterialTheme.typography.bodyMedium,
                        color = UsCrimson
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LockRowItem("Negara Terkunci", "United States (US) — Permanen")
                    LockRowItem("Locale APK & Browser", "en-US (Accept-Language: en-US,en;q=0.9)")
                    LockRowItem("Zona Waktu Browser", "${activeHub.timeZoneId} (${activeHub.utcLabel})")
                    LockRowItem(
                        "Koordinat GPS Browser",
                        "${activeHub.latitude}, ${activeHub.longitude} (${activeHub.city}, ${activeHub.stateCode})"
                    )
                    LockRowItem(
                        "Mesin Multi-Akun",
                        if (isMultiProfileSupported) "WebKit ProfileStore Terisolasi" else "Cookie Vault Terisolasi"
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isPremium) "Pilih Hub Kota di Amerika Serikat (Non-US Diblokir)"
                    else "Hub Kota US (Free: New York • Kota lain PRO)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsHub.entries.forEach { hub ->
                        val unlocked = isPremium || hub == UsHub.NEW_YORK
                        FilterChip(
                            selected = activeHub == hub,
                            onClick = { if (unlocked) onSelectUsHub(hub) else onRequireUpgrade() },
                            label = {
                                Text(
                                    if (unlocked) "${hub.city}, ${hub.stateCode}"
                                    else "${hub.city} (PRO)"
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CobaltPrimary.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = VaultBorder)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Verifikasi IP Jaringan Saat Ini",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Browser dan APK sudah terkunci penuh ke Amerika (Locale, Timezone, GPS, Header). Untuk alamat IP publik Amerika, gunakan koneksi VPN US atau isi Proxy US di pengaturan akun.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onCheckNetworkIp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cek IP & Lokasi Jaringan Sekarang")
                }

                when (ipTelemetry) {
                    IpTelemetryState.Idle -> Unit
                    IpTelemetryState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Memeriksa IP publik…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is IpTelemetryState.Loaded -> {
                        val isUsIp = ipTelemetry.countryCode.equals("US", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isUsIp) EmeraldSession.copy(alpha = 0.14f) else AmberAccent.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (isUsIp) EmeraldSession else AmberAccent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "IP Publik: ${ipTelemetry.ip}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = MonoFontFamily
                                )
                                Text(
                                    text = "Lokasi IP: ${ipTelemetry.city}, ${ipTelemetry.country} (${ipTelemetry.countryCode})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (!isUsIp) {
                                    Text(
                                        text = "Catatan: IP jaringan Anda bukan US. Lingkungan browser tetap terkunci US, namun situs yang memeriksa IP tetap melihat ${ipTelemetry.countryCode} kecuali memakai Proxy US.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmberAccent
                                    )
                                }
                            }
                        }
                    }
                    is IpTelemetryState.Error -> {
                        Text(
                            text = ipTelemetry.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = UsCrimson
                        )
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tutup")
            }
        }
    }
}

@Composable
private fun LockRowItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
