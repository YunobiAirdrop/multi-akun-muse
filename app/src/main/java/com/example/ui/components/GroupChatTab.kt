package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AgentProfileEntity
import com.example.data.GroupMessageEntity
import com.example.data.VaultPreferences
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GroupChatTab(
    agents: List<AgentProfileEntity>,
    messages: List<GroupMessageEntity>,
    collisionMode: String,
    isAgentBusy: Boolean,
    streamingAgentText: Pair<String, String>?,
    onBackHome: () -> Unit,
    onSendMessage: (String) -> Unit,
    onOpenManageAgentRoles: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenBroadcast: () -> Unit,
    onSyncQuota: () -> Unit,
    onOpenLinkedAccountBrowser: (Long) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val timeFmt = remember { SimpleDateFormat("HH.mm", Locale.US) }
    val activeRoster = remember(agents) { agents.filter { it.groupParticipationEnabled && it.isConnected } }

    LaunchedEffect(messages.size, streamingAgentText) {
        val lastIdx = (messages.size - 1).coerceAtLeast(0)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header CHECK AGENT • Live
        Surface(
            color = VaultSurface,
            border = BorderStroke(1.dp, VaultBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Beranda", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "KOMANDO AI MUSE",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldSession)
                            )
                            Text(
                                text = "Live • ${activeRoster.size} AI Muse aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSession
                            )
                        }
                    }

                    IconButton(onClick = onOpenManageAgentRoles, modifier = Modifier.testTag("group_manage_roles_button")) {
                        Icon(Icons.Default.Tune, contentDescription = "Atur Tugas AI & Anti-Tabrakan", tint = CobaltBright)
                    }
                    IconButton(onClick = onOpenTasks, modifier = Modifier.testTag("group_tasks_button")) {
                        Icon(Icons.Default.Assignment, contentDescription = "Tugas & Laporan", tint = Color.White)
                    }
                    IconButton(onClick = onSyncQuota) {
                        Icon(Icons.Default.Sync, contentDescription = "Sync Kuota", tint = Color.White)
                    }
                }

                // Anti-Collision Mode + Quick @mention Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isQueue = collisionMode == VaultPreferences.MODE_ANTI_COLLISION_QUEUE
                    Surface(
                        onClick = onOpenManageAgentRoles,
                        shape = RoundedCornerShape(50),
                        color = (if (isQueue) EmeraldSession else AmberAccent).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, (if (isQueue) EmeraldSession else AmberAccent).copy(alpha = 0.5f)),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = if (isQueue) EmeraldSession else AmberAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isQueue) "Anti-Tabrakan: Urut" else "Ketat: @Mention",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isQueue) EmeraldSession else AmberAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    activeRoster.forEach { ag ->
                        Surface(
                            onClick = {
                                val mention = "@${ag.name} "
                                draft = if (draft.contains(mention)) draft else "$draft$mention".trimStart()
                            },
                            shape = RoundedCornerShape(50),
                            color = VaultSurfaceElevated,
                            border = BorderStroke(1.dp, Color(ag.avatarColorHex).copy(alpha = 0.6f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "#${ag.priorityOrder} @${ag.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = ag.roleBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CobaltBright
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chat Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                when {
                    msg.isUser -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                                color = CobaltPrimary,
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("BOS", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold)
                                        Text(timeFmt.format(Date(msg.timestamp)), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                    }
                                    Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                }
                            }
                        }
                    }

                    msg.isSystem -> {
                        Surface(
                            onClick = onOpenTasks,
                            shape = RoundedCornerShape(14.dp),
                            color = VaultSurfaceElevated,
                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SmallBadge("SISTEM", AmberAccent)
                                    Text(timeFmt.format(Date(msg.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(msg.content, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
                            }
                        }
                    }

                    else -> {
                        val linkedProfileId = agents.firstOrNull {
                            it.name.equals(msg.senderName, ignoreCase = true)
                        }?.linkedAccountProfileId ?: 0L
                        val avatarColor = agents.firstOrNull {
                            it.name.equals(msg.senderName, ignoreCase = true)
                        }?.avatarColorHex ?: 0xFF10B981L

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                                color = VaultSurfaceElevated,
                                border = BorderStroke(1.dp, Color(avatarColor).copy(alpha = 0.45f)),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color(avatarColor)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = msg.senderName.take(1).uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "@${msg.senderName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        SmallBadge(msg.senderRole, CobaltBright)
                                        if (msg.latencyMs > 0L) {
                                            Text(
                                                text = "${msg.latencyMs}ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoFontFamily,
                                                color = EmeraldSession
                                            )
                                        }
                                    }
                                    Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.95f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = timeFmt.format(Date(msg.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (linkedProfileId > 0L) {
                                            Surface(
                                                onClick = { onOpenLinkedAccountBrowser(linkedProfileId) },
                                                shape = RoundedCornerShape(8.dp),
                                                color = CobaltPrimary.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.5f)),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = CobaltBright, modifier = Modifier.size(13.dp))
                                                    Text("Buka Akun Muse", style = MaterialTheme.typography.labelSmall, color = CobaltBright)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (streamingAgentText != null) {
                item(key = "streaming_bubble") {
                    val (speaker, partial) = streamingAgentText
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.55f)),
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = EmeraldSession)
                                Text("@$speaker sedang mengerjakan tugas…", style = MaterialTheme.typography.labelMedium, color = EmeraldSession)
                            }
                            Text(partial, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                }
            }
        }

        // Composer Bar
        Surface(
            color = VaultSurface,
            border = BorderStroke(1.dp, VaultBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onOpenBroadcast, modifier = Modifier.testTag("chat_broadcast_button")) {
                    Icon(Icons.Default.Campaign, contentDescription = "Broadcast ke semua AI Muse", tint = CobaltBright)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Perintah ke @AkunMuse…") },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VaultSurfaceElevated,
                        unfocusedContainerColor = VaultSurfaceElevated,
                        focusedBorderColor = CobaltPrimary,
                        unfocusedBorderColor = VaultBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("group_chat_input")
                )
                Surface(
                    onClick = {
                        if (!isAgentBusy && draft.isNotBlank()) {
                            onSendMessage(draft)
                            draft = ""
                        }
                    },
                    shape = CircleShape,
                    color = if (draft.isNotBlank() && !isAgentBusy) CobaltPrimary else VaultSurfaceElevated,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("group_chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isAgentBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim perintah", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
