package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tempmail.TempMailManager
import com.example.tempmail.TempMailMessage
import com.example.tempmail.TempMailNotificationHelper
import com.example.tempmail.TempMailProvider
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TempMailSheet(
    tempMailManager: TempMailManager,
    hasActiveBrowser: Boolean,
    onInjectOtpToBrowser: ((String) -> Unit)? = null,
    onUseForMuseSignup: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val provider by tempMailManager.preferredProvider.collectAsStateWithLifecycle()
    val account by tempMailManager.account.collectAsStateWithLifecycle()
    val messages by tempMailManager.messages.collectAsStateWithLifecycle()
    val selectedMessage by tempMailManager.selectedMessage.collectAsStateWithLifecycle()
    val latestOtp by tempMailManager.latestOtp.collectAsStateWithLifecycle()
    val isLoading by tempMailManager.isLoading.collectAsStateWithLifecycle()
    val isPolling by tempMailManager.isPolling.collectAsStateWithLifecycle()
    val errorMessage by tempMailManager.errorMessage.collectAsStateWithLifecycle()
    val statusMessage by tempMailManager.statusMessage.collectAsStateWithLifecycle()

    var hasNotifPermission by remember {
        mutableStateOf(TempMailNotificationHelper.hasPermission(context))
    }
    var copyFeedback by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    LaunchedEffect(Unit) {
        tempMailManager.markAllRead()
        if (tempMailManager.account.value == null) {
            tempMailManager.generateNewAddress()
        } else {
            tempMailManager.startPolling()
            tempMailManager.refreshNow()
        }
    }

    val copyText: (String, String) -> Unit = { label, text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        copyFeedback = "$label disalin: $text"
    }

    ModalBottomSheet(
        onDismissRequest = {
            tempMailManager.closeMessageDetail()
            onDismiss()
        },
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
            // Header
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
                        color = EmeraldSession.copy(alpha = 0.18f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldSession)
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Temp Mail Built-In",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldSession.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "GRATIS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSession,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isPolling) {
                                "Auto-cek OTP setiap 4 detik • Aktif"
                            } else {
                                "Email sementara asli (Mail.tm & Mail.gw)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isPolling) EmeraldSession else TextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = { tempMailManager.refreshNow() },
                    enabled = !isLoading && account != null,
                    modifier = Modifier.testTag("tempmail_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = CobaltBright)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Segarkan inbox", tint = CobaltBright)
                    }
                }
            }

            // Notification Permission Banner (Android 13+)
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AmberAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aktifkan Notifikasi OTP",
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Izinkan notifikasi agar kode OTP langsung muncul di bar atas HP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Button(
                            onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = Color.Black),
                            modifier = Modifier.testTag("tempmail_enable_notif_button")
                        ) {
                            Text("Izinkan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Feedback / Error banners
            AnimatedVisibility(visible = !copyFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldSession.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = copyFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSession,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = UsCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!statusMessage.isNullOrBlank() && copyFeedback.isNullOrBlank() && errorMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltBright
                )
            }

            // Active message detail view vs Main inbox view
            val detail = selectedMessage
            if (detail != null) {
                TempMailMessageDetailView(
                    message = detail,
                    hasActiveBrowser = hasActiveBrowser,
                    onBack = { tempMailManager.closeMessageDetail() },
                    onCopyOtp = { otp -> copyText("OTP", otp) },
                    onInjectOtp = onInjectOtpToBrowser,
                    onDelete = { tempMailManager.deleteMessage(detail.id) }
                )
            } else {
                // Provider Selector
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Provider:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    TempMailProvider.entries.forEach { item ->
                        FilterChip(
                            selected = provider == item,
                            onClick = { tempMailManager.setProvider(item) },
                            label = { Text(item.label) }
                        )
                    }
                }

                // Active Email Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VaultSurfaceElevated,
                    border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (account != null) {
                                "ALAMAT TEMP MAIL AKTIF (${account!!.provider.label})"
                            } else {
                                "MENYIAPKAN TEMP MAIL…"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = CobaltBright,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = account?.address ?: "Membuat alamat email…",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = MonoFontFamily,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = account != null,
                                onClick = { account?.let { copyText("Email", it.address) } },
                                modifier = Modifier.testTag("tempmail_copy_address_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin email", tint = EmeraldSession)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                enabled = !isLoading,
                                onClick = {
                                    copyFeedback = null
                                    tempMailManager.generateNewAddress()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tempmail_new_address_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Email Baru")
                            }

                            if (onUseForMuseSignup != null && account != null) {
                                Button(
                                    onClick = {
                                        val addr = account!!.address
                                        onDismiss()
                                        onUseForMuseSignup(addr)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tempmail_use_muse_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Daftar Muse", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Highlighted OTP Banner
                val otp = latestOtp
                if (!otp.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EmeraldSession.copy(alpha = 0.16f),
                        border = BorderStroke(1.5.dp, EmeraldSession),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, tint = EmeraldSession)
                                Text(
                                    text = "KODE OTP TERDETEKSI",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldSession,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = otp,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = MonoFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { copyText("OTP", otp) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Salin OTP")
                                }
                                if (hasActiveBrowser && onInjectOtpToBrowser != null) {
                                    Button(
                                        onClick = {
                                            onInjectOtpToBrowser(otp)
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Isi ke Web", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Inbox List
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kotak Masuk (${messages.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (isPolling) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldSession)
                            )
                            Text("Menunggu email…", style = MaterialTheme.typography.labelSmall, color = EmeraldSession)
                        }
                    }
                }

                if (messages.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VaultSurface,
                        border = BorderStroke(1.dp, VaultBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MarkEmailRead,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Inbox masih kosong",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = "Gunakan alamat di atas saat daftar Muse AI / Meta AI atau situs lain. Kode OTP akan otomatis muncul & berbunyi di notifikasi HP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        messages.forEach { msg ->
                            TempMailMessageCard(
                                message = msg,
                                onClick = { tempMailManager.openMessage(msg) },
                                onDelete = { tempMailManager.deleteMessage(msg.id) }
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    tempMailManager.closeMessageDetail()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tutup")
            }
        }
    }
}

@Composable
private fun TempMailMessageCard(
    message: TempMailMessage,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VaultSurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (!message.detectedOtp.isNullOrBlank()) EmeraldSession.copy(alpha = 0.6f) else VaultBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = message.fromName.ifBlank { message.fromAddress },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!message.detectedOtp.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EmeraldSession.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "OTP ${message.detectedOtp}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = EmeraldSession,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = message.subject,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (message.intro.isNotBlank()) {
                    Text(
                        text = message.intro,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Hapus email", tint = UsCrimson)
            }
        }
    }
}

@Composable
private fun TempMailMessageDetailView(
    message: TempMailMessage,
    hasActiveBrowser: Boolean,
    onBack: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onInjectOtp: ((String) -> Unit)?,
    onDelete: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Kembali ke Inbox")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Hapus email", tint = UsCrimson)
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
                Text(message.subject, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    text = "Dari: ${message.fromName} <${message.fromAddress}>",
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltBright
                )
                if (message.createdAt.isNotBlank()) {
                    Text(
                        text = message.createdAt.take(19).replace("T", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                if (!message.detectedOtp.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldSession.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, EmeraldSession),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("OTP Ditemukan", style = MaterialTheme.typography.labelSmall, color = EmeraldSession)
                                Text(
                                    text = message.detectedOtp,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = MonoFontFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { onCopyOtp(message.detectedOtp) }) {
                                    Text("Salin")
                                }
                                if (hasActiveBrowser && onInjectOtp != null) {
                                    Button(
                                        onClick = { onInjectOtp(message.detectedOtp) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black)
                                    ) {
                                        Text("Isi")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = VaultBorder)

                Text(
                    text = message.textBody.ifBlank { message.intro.ifBlank { "(Isi email kosong)" } },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
