package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceSecurityUtil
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

@Composable
fun ProfileOnboardingScreen(
    userEmail: String,
    deviceHash: String,
    isAdminUser: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    antiCheatLockedByUsername: String?,
    onRegisterUsername: (String) -> Unit,
    onSignOutClick: () -> Unit
) {
    var username by remember(userEmail, isAdminUser) {
        mutableStateOf(
            if (isAdminUser) "yunobi"
            else DeviceSecurityUtil.sanitizeSuggestedUsername(userEmail)
        )
    }
    val isUsernameValid = DeviceSecurityUtil.isValidUsername(username)

    Scaffold(
        containerColor = VaultBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = (if (antiCheatLockedByUsername != null) UsCrimson else CobaltPrimary).copy(alpha = 0.18f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (antiCheatLockedByUsername != null) Icons.Default.Block else Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = if (antiCheatLockedByUsername != null) UsCrimson else CobaltBright
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.onboarding_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = userEmail.ifBlank { "Akun Google Terautentikasi" },
                                style = MaterialTheme.typography.bodySmall,
                                color = CobaltBright
                            )
                        }
                    }

                    if (isAdminUser) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberAccent.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmberAccent)
                                Text(
                                    text = "Akun Owner Admin terverifikasi. Panel Admin & Payment Gateway otomatis tersedia setelah menyimpan username.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (antiCheatLockedByUsername != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = UsCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, UsCrimson),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("anti_cheat_blocked_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = UsCrimson)
                                    Text(
                                        text = "Perangkat Terkunci Anti-Cheat",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = UsCrimson,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "HP ini sudah terdaftar ke akun @$antiCheatLockedByUsername. Sistem 1-Perangkat Anti-Cheat mencegah pendaftaran akun gratis berulang pada perangkat yang sama.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Silakan masuk kembali dengan akun Google asli milik @$antiCheatLockedByUsername, atau hubungi Admin jika ingin mereset ikatan perangkat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.onboarding_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username Akun Vault") },
                            placeholder = { Text("contoh: yunobi_us") },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                            supportingText = {
                                Text("3–32 karakter: huruf, angka, titik (.), garis bawah (_), atau tanda hubung (-).")
                            },
                            isError = username.isNotEmpty() && !isUsernameValid,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_username_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VaultSurfaceElevated,
                            border = BorderStroke(1.dp, VaultBorder),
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
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = EmeraldSession,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Perlindungan 1-Perangkat Anti-Cheat",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldSession
                                    )
                                }
                                Text(
                                    text = "ID Perangkat Terenkripsi: ${deviceHash.take(14)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Paket Gratis: hingga 5 akun terisolasi (Hub New York)\n• Paket Premium Rp 50.000 sekali bayar: 5.000 akun, Buat Massal, 5 Hub US, WireGuard VPN & Ekspor Backup.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = UsCrimson.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFCA5A5),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { onRegisterUsername(username) },
                            enabled = isUsernameValid && !isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("onboarding_register_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Mengikat Perangkat & Menyimpan…")
                            } else {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Buat Akun & Masuk Vault", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOutClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_sign_out_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Ganti / Keluar Akun Google")
                    }
                }
            }
        }
    }
}
