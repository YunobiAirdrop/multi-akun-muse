package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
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
import com.example.data.AgentProfileEntity
import com.example.data.VaultPreferences
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageAgentRolesSheet(
    agents: List<AgentProfileEntity>,
    collisionMode: String,
    onChangeCollisionMode: (String) -> Unit,
    onUpdateAgentCustomization: (
        agent: AgentProfileEntity,
        newName: String,
        newRoleBadge: String,
        newCustomTaskInstruction: String,
        newPriorityOrder: Int,
        groupParticipationEnabled: Boolean,
        strictMentionOnly: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var editingAgent by remember { mutableStateOf<AgentProfileEntity?>(null) }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = CobaltBright)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Atur Tugas AI Muse & Anti-Tabrakan",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Atur peran, tugas khusus, dan urutan giliran tiap akun Muse AI di grup komando sesuka Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Anti-Collision Mode Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldSession, modifier = Modifier.size(16.dp))
                        Text("Mode Anti-Tabrakan Grup", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = collisionMode == VaultPreferences.MODE_ANTI_COLLISION_QUEUE,
                            onClick = { onChangeCollisionMode(VaultPreferences.MODE_ANTI_COLLISION_QUEUE) },
                            label = { Text("Antrean Berurutan") },
                            modifier = Modifier.testTag("mode_anti_collision_chip")
                        )
                        FilterChip(
                            selected = collisionMode == VaultPreferences.MODE_STRICT_MENTION_ONLY,
                            onClick = { onChangeCollisionMode(VaultPreferences.MODE_STRICT_MENTION_ONLY) },
                            label = { Text("Khusus @Mention") },
                            modifier = Modifier.testTag("mode_strict_mention_chip")
                        )
                    }
                    Text(
                        text = if (collisionMode == VaultPreferences.MODE_ANTI_COLLISION_QUEUE) {
                            "Setiap akun Muse AI dieksekusi satu per satu sesuai nomor urutan (Mutex aktif) agar jawaban tidak saling menimpa."
                        } else {
                            "Hanya akun Muse AI yang di-@mention oleh BOS yang menjawab. Akun lain tetap diam agar tidak mengganggu."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = VaultBorder)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(agents, key = { it.id }) { agent ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (agent.groupParticipationEnabled) Color(agent.avatarColorHex).copy(alpha = 0.55f) else VaultBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color(agent.avatarColorHex).copy(alpha = 0.25f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#${agent.priorityOrder}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "@${agent.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        SmallBadge(agent.roleBadge, CobaltBright)
                                        if (agent.linkedAccountProfileId > 0L) {
                                            SmallBadge("MUSE", EmeraldSession)
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(if (agent.groupParticipationEnabled) "Aktif di Grup" else "Di-Mute")
                                            if (agent.strictMentionOnly) append(" • Hanya @Mention")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (agent.groupParticipationEnabled) EmeraldSession else AmberAccent
                                    )
                                }
                                IconButton(
                                    onClick = { editingAgent = agent },
                                    modifier = Modifier.testTag("edit_agent_role_${agent.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Atur tugas AI", tint = CobaltBright)
                                }
                            }

                            if (agent.customTaskInstruction.isNotBlank()) {
                                Text(
                                    text = "Tugas: ${agent.customTaskInstruction}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "Ketuk ikon pensil untuk mengatur tugas khusus akun ini agar tidak tabrakan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Selesai")
            }
        }
    }

    editingAgent?.let { target ->
        EditAgentRoleDialog(
            agent = target,
            onDismiss = { editingAgent = null },
            onSave = { name, role, task, order, enabled, mentionOnly ->
                editingAgent = null
                onUpdateAgentCustomization(target, name, role, task, order, enabled, mentionOnly)
            }
        )
    }
}

@Composable
private fun EditAgentRoleDialog(
    agent: AgentProfileEntity,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        roleBadge: String,
        customTaskInstruction: String,
        priorityOrder: Int,
        groupParticipationEnabled: Boolean,
        strictMentionOnly: Boolean
    ) -> Unit
) {
    var name by remember(agent.id) { mutableStateOf(agent.name) }
    var role by remember(agent.id) { mutableStateOf(agent.roleBadge) }
    var taskInstruction by remember(agent.id) { mutableStateOf(agent.customTaskInstruction) }
    var priorityText by remember(agent.id) { mutableStateOf(agent.priorityOrder.toString()) }
    var isParticipating by remember(agent.id) { mutableStateOf(agent.groupParticipationEnabled) }
    var isMentionOnly by remember(agent.id) { mutableStateOf(agent.strictMentionOnly) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Tugas @${agent.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama @Mention di Grup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("mandor", "riset", "writer", "coder", "tester", "muse-ai").forEach { preset ->
                        FilterChip(
                            selected = role == preset,
                            onClick = { role = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Label Peran (Bebas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = taskInstruction,
                    onValueChange = { taskInstruction = it },
                    label = { Text("Tugas Khusus Akun Ini") },
                    placeholder = { Text("Contoh: Hanya riset topik & kerangka; jangan membuat draf akhir.") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priorityText,
                    onValueChange = { priorityText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Urutan Giliran Anti-Tabrakan (#1, #2, ...)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Aktif di Grup Komando", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isParticipating, onCheckedChange = { isParticipating = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hanya Saat Di-@Mention", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Cegah AI ini nimbrung jika tidak dipanggil",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isMentionOnly, onCheckedChange = { isMentionOnly = it })
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                onClick = {
                    val order = priorityText.toIntOrNull()?.coerceIn(1, 999) ?: agent.priorityOrder
                    onSave(name, role, taskInstruction, order, isParticipating, isMentionOnly)
                }
            ) {
                Text("Simpan Tugas")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
