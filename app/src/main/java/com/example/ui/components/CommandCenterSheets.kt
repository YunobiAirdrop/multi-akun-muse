package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.MuseAutomationBridge
import com.example.data.ActivityLogEntity
import com.example.data.AgentProfileEntity
import com.example.data.AgentProviderType
import com.example.data.AgentTaskEntity
import com.example.data.AgentTaskStatus
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickControlDrawerSheet(
    primaryAgent: AgentProfileEntity?,
    autoApproveGlobal: Boolean,
    popupNotifications: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onTogglePopupNotifications: (Boolean) -> Unit,
    onOpenGroupChat: () -> Unit,
    onOpenBroadcast: () -> Unit,
    onSyncQuota: () -> Unit,
    onOpenMonitoring: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenTasks: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(primaryAgent?.avatarColorHex ?: 0xFF2563EBL).copy(alpha = 0.25f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = (primaryAgent?.name ?: "SA").take(2).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column {
                        Text(
                            text = primaryAgent?.name ?: "SAKEN",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallBadge(primaryAgent?.roleBadge ?: "mandor", CobaltBright)
                            SmallBadge("AKTIF", EmeraldSession)
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${primaryAgent?.weeklyPercent ?: 0}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = CobaltBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Weekly", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Auto Approve", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "Otomatis teruskan langkah Tugas Berantai",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoApproveGlobal,
                            onCheckedChange = onToggleAutoApprove,
                            modifier = Modifier.testTag("drawer_auto_approve_switch")
                        )
                    }

                    HorizontalDivider(color = VaultBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Popup Notifikasi", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "Banner pesan / laporan agent masuk",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = popupNotifications,
                            onCheckedChange = onTogglePopupNotifications,
                            modifier = Modifier.testTag("drawer_popup_notif_switch")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DrawerTile(
                    title = "Group Chat",
                    icon = Icons.Default.Forum,
                    tint = Color(0xFF14B8A6),
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenGroupChat() }
                )
                DrawerTile(
                    title = "Tugas & Laporan",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    tint = CobaltPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenTasks() }
                )
                DrawerTile(
                    title = "Broadcast",
                    icon = Icons.AutoMirrored.Filled.Send,
                    tint = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenBroadcast() }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DrawerTile(
                    title = "Sync Kuota",
                    icon = Icons.Default.Sync,
                    tint = EmeraldSession,
                    modifier = Modifier.weight(1f),
                    onClick = { onSyncQuota(); onDismiss() }
                )
                DrawerTile(
                    title = "Monitoring",
                    icon = Icons.Default.MonitorHeart,
                    tint = CobaltBright,
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenMonitoring() }
                )
                DrawerTile(
                    title = "Daftar Akun",
                    icon = Icons.Default.People,
                    tint = AmberAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenAccounts() }
                )
            }
        }
    }
}

@Composable
private fun DrawerTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectAgentSheet(
    isPremium: Boolean,
    existingAgents: List<AgentProfileEntity>,
    onRequireUpgrade: () -> Unit,
    onConnectAgent: (
        name: String,
        roleBadge: String,
        providerType: String,
        modelId: String,
        endpointUrl: String,
        apiKey: String,
        persona: String,
        colorHex: Long
    ) -> Unit,
    onDeleteAgent: (AgentProfileEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var roleBadge by remember { mutableStateOf("agent") }
    var providerType by remember { mutableStateOf(AgentProviderType.GEMINI_BUILTIN) }
    var modelId by remember { mutableStateOf("gemini-4-hydrogen") }
    var endpointUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var persona by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(0xFF3B82F6L) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Link, contentDescription = null, tint = EmeraldSession)
                Column {
                    Text("Connect Agent AI & API", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = if (isPremium) "Unlimited Multi-Agent (Gemini + OpenAI-Compatible API)"
                        else "Gratis: 1 Agent Gemini aktif • Multi-Agent & API 3P butuh PRO",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isPremium) EmeraldSession else AmberAccent
                    )
                }
            }

            if (existingAgents.isNotEmpty()) {
                Text("Agent Terpasang (${existingAgents.size})", style = MaterialTheme.typography.labelLarge)
                existingAgents.forEach { ag ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, VaultBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("@${ag.name} (${ag.roleBadge})", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text(
                                    text = "${ag.modelId} • ${if (ag.providerType == AgentProviderType.GEMINI_BUILTIN) "Gemini Bawaan" else "OpenAI API"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CobaltBright
                                )
                            }
                            if (existingAgents.size > 1) {
                                IconButton(onClick = { onDeleteAgent(ag) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus Agent", tint = UsCrimson)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = VaultBorder)
            Text("Tambah Agent Baru", style = MaterialTheme.typography.titleMedium, color = Color.White)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = providerType == AgentProviderType.GEMINI_BUILTIN,
                    onClick = {
                        providerType = AgentProviderType.GEMINI_BUILTIN
                        modelId = "gemini-4-hydrogen"
                    },
                    label = { Text("Gemini (Tanpa Key)") }
                )
                FilterChip(
                    selected = providerType == AgentProviderType.OPENAI_COMPATIBLE,
                    onClick = {
                        if (!isPremium) {
                            onRequireUpgrade()
                        } else {
                            providerType = AgentProviderType.OPENAI_COMPATIBLE
                            modelId = "gpt-4o-mini"
                        }
                    },
                    label = { Text(if (isPremium) "OpenAI-Compatible API" else "API Eksternal (PRO)") }
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Agent (contoh: SAKE / XIN)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("connect_agent_name_input")
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("agent", "mandor", "tester", "researcher", "editor").forEach { role ->
                    FilterChip(
                        selected = roleBadge == role,
                        onClick = { roleBadge = role },
                        label = { Text(role) }
                    )
                }
            }

            if (providerType == AgentProviderType.GEMINI_BUILTIN) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash").forEach { m ->
                        FilterChip(
                            selected = modelId == m,
                            onClick = { modelId = m },
                            label = { Text(m, maxLines = 1) }
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("Base URL API (HTTPS OpenAI-compatible)") },
                    placeholder = { Text("https://api.openai.com/v1 atau https://api.deepseek.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID (gpt-4o-mini / deepseek-chat / dll)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key Anda (disimpan lokal di perangkat)") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Tampilkan API Key"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = persona,
                onValueChange = { persona = it },
                label = { Text("Instruksi Peran / Persona (Opsional)") },
                placeholder = { Text("Contoh: Spesialis copywriting iklan US & review konten") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(0xFF2563EBL, 0xFF10B981L, 0xFF8B5CF6L, 0xFFEC4899L, 0xFFF59E0BL).forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .then(if (selectedColor == hex) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                            .clickable { selectedColor = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedColor == hex) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Button(
                enabled = name.isNotBlank() && (providerType == AgentProviderType.GEMINI_BUILTIN || (endpointUrl.startsWith("https://") && apiKey.isNotBlank())),
                onClick = {
                    if (!isPremium && existingAgents.isNotEmpty()) {
                        onRequireUpgrade()
                    } else {
                        onConnectAgent(name, roleBadge, providerType, modelId, endpointUrl, apiKey, persona, selectedColor)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().testTag("save_connect_agent_button")
            ) {
                Text(
                    text = if (!isPremium && existingAgents.isNotEmpty()) "Upgrade PRO untuk Tambah Agent" else "Hubungkan Agent Sekarang",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastPromptSheet(
    isPremium: Boolean,
    activeAgentCount: Int,
    onRequireUpgrade: () -> Unit,
    onSendBroadcast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Broadcast ke Semua Agent ($activeAgentCount)", style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(
                text = "Kirim satu instruksi serentak ke seluruh agent aktif (Gemini & OpenAI API) dan bandingkan jawabannya di Group Chat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Instruksi Broadcast") },
                placeholder = { Text("Contoh: Beri 3 ide hook viral untuk konten hari ini!") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("broadcast_prompt_input")
            )
            Button(
                enabled = !isPremium || prompt.isNotBlank(),
                onClick = {
                    if (!isPremium) {
                        onDismiss()
                        onRequireUpgrade()
                    } else {
                        onSendBroadcast(prompt)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                modifier = Modifier.fillMaxWidth().testTag("send_broadcast_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isPremium) "Kirim Broadcast Sekarang" else "Broadcast (Khusus Premium Rp 50k)")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksAndReportsSheet(
    isPremium: Boolean,
    agents: List<AgentProfileEntity>,
    tasks: List<AgentTaskEntity>,
    onRequireUpgrade: () -> Unit,
    onStartChainTask: (title: String, agentIds: List<Long>, prompt: String) -> Unit,
    onApproveNextStep: (AgentTaskEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedOrder = remember { mutableStateListOf<Long>() }
    var prompt by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Tugas Berantai & Laporan", style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(
                text = "Rangkai tugas berurutan antar Agent (misal: SAKEN buat draf -> Sakura edit & laporkan ke BOS).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Buat Rantai Baru", style = MaterialTheme.typography.titleSmall, color = CobaltBright)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        agents.forEach { ag ->
                            val idx = selectedOrder.indexOf(ag.id)
                            FilterChip(
                                selected = idx >= 0,
                                onClick = {
                                    if (idx >= 0) selectedOrder.remove(ag.id) else selectedOrder.add(ag.id)
                                },
                                label = {
                                    Text(if (idx >= 0) "${idx + 1}. @${ag.name}" else "+ @${ag.name}")
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Instruksi Awal Rantai") },
                        placeholder = { Text("Contoh: Buat konsep konten lalu poles menjadi caption siap posting") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !isPremium || (selectedOrder.isNotEmpty() && prompt.isNotBlank()),
                        onClick = {
                            if (!isPremium) {
                                onDismiss()
                                onRequireUpgrade()
                            } else {
                                onStartChainTask(prompt.take(60), selectedOrder.toList(), prompt)
                                prompt = ""
                                selectedOrder.clear()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPremium) "Jalankan Rantai Tugas" else "Tugas Berantai (PRO)")
                    }
                }
            }

            HorizontalDivider(color = VaultBorder)
            Text("Riwayat Tugas (${tasks.size})", style = MaterialTheme.typography.labelLarge)

            if (tasks.isEmpty()) {
                Text(
                    text = "Belum ada tugas berantai. Mention 2 agent di Group Chat atau buat rantai di atas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                tasks.take(15).forEach { task ->
                    val statusColor = when (task.status) {
                        AgentTaskStatus.COMPLETED -> EmeraldSession
                        AgentTaskStatus.FAILED -> UsCrimson
                        AgentTaskStatus.AWAITING_APPROVAL -> AmberAccent
                        else -> CobaltBright
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = task.chainSummary,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                SmallBadge("${task.status} (${task.currentStep}/${task.totalSteps})", statusColor)
                            }
                            Text(task.title, style = MaterialTheme.typography.bodySmall, color = CobaltBright)
                            if (task.resultSummary.isNotBlank()) {
                                Text(
                                    text = task.resultSummary.take(260),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (task.status == AgentTaskStatus.AWAITING_APPROVAL) {
                                Button(
                                    onClick = { onApproveNextStep(task) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Setujui & Lanjutkan Langkah ${task.currentStep}/${task.totalSteps}", fontWeight = FontWeight.Bold)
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
fun ActivityHistorySheet(
    logs: List<ActivityLogEntity>,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = CobaltBright)
                Text("Riwayat Aktivitas & Sinkronisasi", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            if (logs.isEmpty()) {
                Text("Belum ada log aktivitas.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs, key = { it.id }) { log ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VaultSurfaceElevated,
                            border = BorderStroke(1.dp, VaultBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.title, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (log.latencyMs > 0) "${log.latencyMs} ms" else fmt.format(Date(log.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = EmeraldSession
                                    )
                                }
                                Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Tutup")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KontrolHpAutoFillSheet(
    isPremium: Boolean,
    email: String,
    passwordTransient: String,
    otpCode: String,
    fullName: String,
    dobDdMmYyyy: String,
    hasActiveBrowser: Boolean,
    onUpdateFields: (email: String, password: String, otp: String, fullName: String, dob: String) -> Unit,
    onInjectIntoActiveBrowser: (() -> Unit)?,
    onOpenOtpWizard: () -> Unit,
    onRequireUpgrade: () -> Unit,
    onDismiss: () -> Unit
) {
    var localEmail by remember(email) { mutableStateOf(email) }
    var localPass by remember(passwordTransient) { mutableStateOf(passwordTransient) }
    var localOtp by remember(otpCode) { mutableStateOf(otpCode) }
    var localName by remember(fullName) { mutableStateOf(fullName) }
    var localDob by remember(dobDdMmYyyy) { mutableStateOf(dobDdMmYyyy) }
    var showPass by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.TouchApp, contentDescription = null, tint = Color(0xFF8B5CF6))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kontrol HP • Smart Auto-Fill", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = "Isi Gmail, Sandi (hanya di RAM), OTP & Identitas US ke browser dalam 1 ketukan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        val s = MuseAutomationBridge.randomUsPersona()
                        localName = "${s.firstName} ${s.lastName}"
                        localDob = s.dobDdMmYyyy
                    }
                ) {
                    Text("Acak US")
                }
            }

            OutlinedTextField(
                value = localEmail,
                onValueChange = { localEmail = it },
                label = { Text("Gmail / Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = localPass,
                onValueChange = { localPass = it },
                label = { Text("Password (Disimpan Hanya di RAM)") },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Tampilkan password")
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = localOtp,
                onValueChange = { localOtp = it.filter { c -> c.isDigit() || c.isLetter() }.take(8) },
                label = { Text("Kode Verifikasi / OTP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = localName,
                    onValueChange = { localName = it },
                    label = { Text("Nama Lengkap US") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = localDob,
                    onValueChange = { localDob = it },
                    label = { Text("Tgl Lahir") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            if (hasActiveBrowser && onInjectIntoActiveBrowser != null) {
                Button(
                    onClick = {
                        if (!isPremium) {
                            onDismiss()
                            onRequireUpgrade()
                        } else {
                            onUpdateFields(localEmail, localPass, localOtp, localName, localDob)
                            onInjectIntoActiveBrowser()
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("kontrol_hp_inject_button")
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPremium) "Isi Otomatis ke Halaman Browser Aktif" else "Auto-Fill Kontrol HP (PRO)")
                }
            } else {
                Button(
                    onClick = {
                        onUpdateFields(localEmail, localPass, localOtp, localName, localDob)
                        onDismiss()
                        onOpenOtpWizard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buka Daftar Instan Muse AI + OTP", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Tutup")
            }
        }
    }
}

@Composable
fun ImportBackupDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Backup Akun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tempel teks hasil Ekspor Cadangan USVault untuk memulihkan slot akun Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text("#0001 | Muse AI | Udin Galon | email@gmail.com | NEW_YORK | https://muse.ai") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = rawText.isNotBlank(),
                onClick = { onImport(rawText); onDismiss() }
            ) {
                Text("Impor Sekarang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun SmallBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
