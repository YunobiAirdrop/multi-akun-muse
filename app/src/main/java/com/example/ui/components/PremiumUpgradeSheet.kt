package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.PaymentOrder
import com.example.data.PlanTier
import com.example.data.StorePublicConfig
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumUpgradeSheet(
    isPremium: Boolean,
    username: String,
    storeConfig: StorePublicConfig?,
    userOrders: List<PaymentOrder>,
    isCreatingOrder: Boolean,
    onCreateOrder: (paymentNote: String) -> Unit,
    onCheckGatewayStatus: (PaymentOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var paymentNote by remember { mutableStateOf("") }
    val priceIdr = storeConfig?.premiumPriceIdr ?: PlanTier.PREMIUM_PRICE_IDR
    val formattedPrice = remember(priceIdr) {
        NumberFormat.getNumberInstance(Locale("id", "ID")).format(priceIdr)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AmberAccent.copy(alpha = 0.2f),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = AmberAccent)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPremium) "Status: PREMIUM LIFETIME" else "Upgrade USVault Premium",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isPremium) EmeraldSession else Color.White
                    )
                    Text(
                        text = "Rp $formattedPrice • Sekali Bayar (Aktif Selamanya) • @$username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Premium Perks Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Gratis vs Premium Rp $formattedPrice (Sekali Bayar)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberAccent
                    )
                    PremiumPerkRow("Multi-Akun Browser Terisolasi hingga 5.000 profil (Gratis 5 akun)")
                    PremiumPerkRow("Grup Komando AI Muse Unlimited & Anti-Tabrakan Berurutan")
                    PremiumPerkRow("Koneksi API Eksternal (OpenAI / DeepSeek / OpenRouter)")
                    PremiumPerkRow("Tugas Berantai (@Akun1 -> @Akun2) & Broadcast serentak")
                    PremiumPerkRow("Kontrol HP Smart Auto-Fill 1-Ketuk (Gmail, Sandi RAM, OTP, Tgl Lahir)")
                    PremiumPerkRow("Buat Massal 10–1.000 akun + 5 Hub Kota US + WireGuard VPN Built-In")
                }
            }

            if (!isPremium) {
                val cfg = storeConfig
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, tint = CobaltBright)
                            Text(
                                text = "Gateway: ${cfg?.gatewayProvider?.ifBlank { "Menunggu Konfigurasi Admin" } ?: "Manual / Admin"}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = cfg?.qrisOrBankInfo?.ifBlank {
                                "Buat pesanan di bawah lalu lakukan pembayaran Rp $formattedPrice. Admin atau webhook gateway akan mengaktifkan Premium Anda secara real-time."
                            } ?: "Buat pesanan upgrade Rp $formattedPrice di bawah agar Admin / sistem pembayaran dapat mengaktifkan fitur Premium Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = paymentNote,
                    onValueChange = { paymentNote = it },
                    label = { Text("Catatan / Nama Pengirim / No. Referensi (Opsional)") },
                    placeholder = { Text("Contoh: Dana a.n. Budi / Trf BCA 50rb") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("premium_payment_note_input")
                )

                Button(
                    onClick = { onCreateOrder(paymentNote) },
                    enabled = !isCreatingOrder,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = Color.Black),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_premium_order_button")
                ) {
                    if (isCreatingOrder) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                        Spacer(Modifier.width(8.dp))
                        Text("Membuat Pesanan…")
                    } else {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buat Pesanan Upgrade (Rp $formattedPrice)", fontWeight = FontWeight.Bold)
                    }
                }

                val checkoutUrl = cfg?.checkoutUrl.orEmpty().trim()
                if (cfg?.gatewayEnabled == true && checkoutUrl.startsWith("https://")) {
                    val latestOrder = userOrders.firstOrNull()
                    OutlinedButton(
                        onClick = {
                            val sep = if (checkoutUrl.contains("?")) "&" else "?"
                            val fullUrl = if (latestOrder != null) {
                                "$checkoutUrl${sep}ref=${latestOrder.referenceCode}&uid=${latestOrder.userId}"
                            } else {
                                checkoutUrl
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_gateway_checkout_button")
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bayar via Gateway (${cfg.gatewayProvider})")
                    }
                }
            }

            if (userOrders.isNotEmpty()) {
                HorizontalDivider(color = VaultBorder)
                Text("Riwayat Pesanan Upgrade Anda", style = MaterialTheme.typography.labelLarge)
                userOrders.take(5).forEach { order ->
                    val statusColor = when (order.status) {
                        "PAID" -> EmeraldSession
                        "REJECTED" -> UsCrimson
                        else -> AmberAccent
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = order.referenceCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = MonoFontFamily,
                                    color = Color.White
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = order.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (order.paymentNote.isNotBlank()) {
                                Text(
                                    text = order.paymentNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (order.status == "PENDING") {
                                OutlinedButton(
                                    onClick = { onCheckGatewayStatus(order) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cek Status Pembayaran")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tutup")
            }
        }
    }
}

@Composable
private fun PremiumPerkRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = EmeraldSession,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White
        )
    }
}
