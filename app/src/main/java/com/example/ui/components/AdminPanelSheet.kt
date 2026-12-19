package com.example.ui.components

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminGatewayConfig
import com.example.data.DeviceLock
import com.example.data.PaymentOrder
import com.example.data.PlanTier
import com.example.data.StorePublicConfig
import com.example.data.UserVaultProfile
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelSheet(
    adminConfig: AdminGatewayConfig?,
    storeConfig: StorePublicConfig?,
    allUsers: List<UserVaultProfile>,
    allOrders: List<PaymentOrder>,
    deviceLocks: List<DeviceLock>,
    isUnlocked: Boolean,
    onSetupPasscode: (username: String, passcode: String) -> Unit,
    onUnlock: (username: String, passcode: String) -> Boolean,
    onLock: () -> Unit,
    onSaveGateway: (
        adminUsername: String,
        provider: String,
        apiEndpointUrl: String,
        merchantId: String,
        gatewayApiToken: String,
        webhookVerifyUrl: String,
        clientKey: String,
        checkoutUrl: String,
        qrisOrBankInfo: String,
        premiumPriceIdr: Long,
        gatewayEnabled: Boolean
    ) -> Unit,
    onApproveOrder: (PaymentOrder) -> Unit,
    onRejectOrder: (PaymentOrder) -> Unit,
    onSetUserTier: (userId: String, tier: PlanTier) -> Unit,
    onResetDeviceLock: (deviceHash: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isFirstSetup = adminConfig == null || adminConfig.passcodeHash.isBlank()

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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AmberAccent.copy(alpha = 0.2f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmberAccent)
                        }
                    }
                    Column {
                        Text("Panel Admin Multi Akun", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (isFirstSetup) "Setup Keamanan Pertama Kali"
                            else if (isUnlocked) "Terbuka • @${adminConfig?.adminUsername ?: "yunobi"}"
                            else "Terkunci • Verifikasi Kredensial",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUnlocked) EmeraldSession else AmberAccent
                        )
                    }
                }
                if (isUnlocked) {
                    IconButton(onClick = onLock) {
                        Icon(Icons.Default.Lock, contentDescription = "Kunci Panel", tint = AmberAccent)
                    }
                }
            }

            if (isFirstSetup) {
                AdminFirstSetupCard(onSetupPasscode = onSetupPasscode)
            } else if (!isUnlocked) {
                AdminUnlockCard(
                    defaultUsername = adminConfig?.adminUsername?.ifBlank { "yunobi" } ?: "yunobi",
                    onUnlock = onUnlock
                )
            } else {
                var selectedTab by remember { mutableIntStateOf(0) }
                val pendingCount = allOrders.count { it.status == "PENDING" }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Gateway", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                if (pendingCount > 0) "Order ($pendingCount)" else "Order",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("User (${allUsers.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                when (selectedTab) {
                    0 -> AdminGatewayConfigTab(
                        adminConfig = adminConfig!!,
                        storeConfig = storeConfig,
                        onSaveGateway = onSaveGateway
                    )
                    1 -> AdminOrdersTab(
                        orders = allOrders,
                        onApproveOrder = onApproveOrder,
                        onRejectOrder = onRejectOrder
                    )
                    2 -> AdminUsersAndLocksTab(
                        users = allUsers,
                        deviceLocks = deviceLocks,
                        onSetUserTier = onSetUserTier,
                        onResetDeviceLock = onResetDeviceLock
                    )
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tutup Panel Admin")
            }
        }
    }
}

@Composable
private fun AdminFirstSetupCard(
    onSetupPasscode: (username: String, passcode: String) -> Unit
) {
    var adminUser by remember { mutableStateOf("yunobi") }
    var passcode by remember { mutableStateOf("") }
    var confirmPasscode by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    val valid = adminUser.trim().length >= 3 &&
        passcode.length >= 6 &&
        passcode == confirmPasscode

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VaultSurfaceElevated,
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Buat Username & Password Panel Admin",
                style = MaterialTheme.typography.titleMedium,
                color = AmberAccent
            )
            Text(
                text = "Password disimpan sebagai hash SHA-256 terenkripsi di Firestore (khusus akun Owner Admin). Anda dapat menempel API Payment Gateway setelah ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = adminUser,
                onValueChange = { adminUser = it },
                label = { Text("Username Admin") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_setup_username_input")
            )
            OutlinedTextField(
                value = passcode,
                onValueChange = { passcode = it },
                label = { Text("Password Panel Admin (min 6 karakter)") },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(
                            imageVector = if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Tampilkan password"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_setup_passcode_input")
            )
            OutlinedTextField(
                value = confirmPasscode,
                onValueChange = { confirmPasscode = it },
                label = { Text("Ulangi Password Admin") },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                isError = confirmPasscode.isNotEmpty() && confirmPasscode != passcode,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSetupPasscode(adminUser, passcode) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_setup_save_button")
            ) {
                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan & Buka Panel Admin")
            }
        }
    }
}

@Composable
private fun AdminUnlockCard(
    defaultUsername: String,
    onUnlock: (username: String, passcode: String) -> Boolean
) {
    var username by remember(defaultUsername) { mutableStateOf(defaultUsername) }
    var passcode by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VaultSurfaceElevated,
        border = BorderStroke(1.dp, VaultBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Masuk Panel Admin", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username Admin") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_login_username_input")
            )
            OutlinedTextField(
                value = passcode,
                onValueChange = { passcode = it },
                label = { Text("Password Admin") },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(
                            imageVector = if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Tampilkan password"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_login_passcode_input")
            )
            Button(
                onClick = { onUnlock(username, passcode) },
                enabled = username.isNotBlank() && passcode.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_unlock_button")
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Buka Panel Admin")
            }
        }
    }
}

@Composable
private fun AdminGatewayConfigTab(
    adminConfig: AdminGatewayConfig,
    storeConfig: StorePublicConfig?,
    onSaveGateway: (
        adminUsername: String,
        provider: String,
        apiEndpointUrl: String,
        merchantId: String,
        gatewayApiToken: String,
        webhookVerifyUrl: String,
        clientKey: String,
        checkoutUrl: String,
        qrisOrBankInfo: String,
        premiumPriceIdr: Long,
        gatewayEnabled: Boolean
    ) -> Unit
) {
    var provider by remember(adminConfig) { mutableStateOf(adminConfig.gatewayProvider) }
    var merchantId by remember(adminConfig) { mutableStateOf(adminConfig.merchantId) }
    var apiEndpoint by remember(adminConfig) { mutableStateOf(adminConfig.apiEndpointUrl) }
    var apiToken by remember(adminConfig) { mutableStateOf(adminConfig.gatewayApiToken) }
    var webhookUrl by remember(adminConfig) { mutableStateOf(adminConfig.webhookVerifyUrl) }
    var clientKey by remember(storeConfig) { mutableStateOf(storeConfig?.clientKey.orEmpty()) }
    var checkoutUrl by remember(storeConfig) { mutableStateOf(storeConfig?.checkoutUrl.orEmpty()) }
    var qrisNote by remember(storeConfig) {
        mutableStateOf(
            storeConfig?.qrisOrBankInfo ?: "Transfer Rp 50.000 via QRIS / Gateway lalu klik Cek Status Pembayaran."
        )
    }
    var priceText by remember(storeConfig) {
        mutableStateOf((storeConfig?.premiumPriceIdr ?: PlanTier.PREMIUM_PRICE_IDR).toString())
    }
    var gatewayEnabled by remember(storeConfig) { mutableStateOf(storeConfig?.gatewayEnabled ?: true) }
    var showToken by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Konfigurasi API Payment Gateway (Rp 50.000 Sekali Bayar)",
            style = MaterialTheme.typography.titleMedium,
            color = AmberAccent
        )
        Text(
            text = "Token API privat tersimpan khusus di /admin_config/settings (hanya terbaca Admin). Link Checkout & Info QRIS dibagikan ke user.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Aktifkan Tombol Checkout Gateway", style = MaterialTheme.typography.labelLarge)
            Switch(checked = gatewayEnabled, onCheckedChange = { gatewayEnabled = it })
        }

        OutlinedTextField(
            value = provider,
            onValueChange = { provider = it },
            label = { Text("Nama Provider (Midtrans / Tripay / Xendit / Duitku)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = merchantId,
            onValueChange = { merchantId = it },
            label = { Text("Merchant ID / Kode Toko") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = apiEndpoint,
            onValueChange = { apiEndpoint = it },
            label = { Text("API Endpoint Gateway (https://...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = apiToken,
            onValueChange = { apiToken = it },
            label = { Text("Tempel API Key / Server Secret Gateway") },
            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showToken = !showToken }) {
                    Icon(
                        imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Tampilkan API key"
                    )
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_gateway_api_token_input")
        )
        OutlinedTextField(
            value = clientKey,
            onValueChange = { clientKey = it },
            label = { Text("Public Client Key (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = checkoutUrl,
            onValueChange = { checkoutUrl = it },
            label = { Text("URL Link Pembayaran / Checkout (https://...)") },
            placeholder = { Text("https://pay.domainanda.com/usvault-50k") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_gateway_checkout_url_input")
        )
        OutlinedTextField(
            value = webhookUrl,
            onValueChange = { webhookUrl = it },
            label = { Text("URL Webhook / Verifikasi Otomatis (https://...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = qrisNote,
            onValueChange = { qrisNote = it },
            label = { Text("Instruksi QRIS / Bank untuk Pembeli") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Harga Paket Premium (IDR)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onSaveGateway(
                    adminConfig.adminUsername,
                    provider,
                    apiEndpoint,
                    merchantId,
                    apiToken,
                    webhookUrl,
                    clientKey,
                    checkoutUrl,
                    qrisNote,
                    priceText.toLongOrNull() ?: PlanTier.PREMIUM_PRICE_IDR,
                    gatewayEnabled
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_save_gateway_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Simpan Pengaturan Gateway", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdminOrdersTab(
    orders: List<PaymentOrder>,
    onApproveOrder: (PaymentOrder) -> Unit,
    onRejectOrder: (PaymentOrder) -> Unit
) {
    if (orders.isEmpty()) {
        Text(
            text = "Belum ada pesanan upgrade Premium masuk.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        orders.forEach { order ->
            val badgeColor = when (order.status) {
                "PAID" -> EmeraldSession
                "REJECTED" -> UsCrimson
                else -> AmberAccent
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${order.referenceCode} • @${order.username}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = MonoFontFamily,
                                color = Color.White
                            )
                            Text(
                                text = order.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = CobaltBright
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = order.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "Rp ${order.amountIdr} • ${order.gatewayProvider} • ${order.paymentNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (order.status == "PENDING") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onApproveOrder(order) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Aktifkan Premium")
                            }
                            OutlinedButton(
                                onClick = { onRejectOrder(order) },
                                modifier = Modifier.weight(0.6f)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = UsCrimson)
                                Spacer(Modifier.width(4.dp))
                                Text("Tolak", color = UsCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersAndLocksTab(
    users: List<UserVaultProfile>,
    deviceLocks: List<DeviceLock>,
    onSetUserTier: (userId: String, tier: PlanTier) -> Unit,
    onResetDeviceLock: (deviceHash: String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daftar Pengguna Terdaftar (${users.size})", style = MaterialTheme.typography.titleMedium)
        users.forEach { user ->
            val isPrem = user.isPremium
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${user.username} (${user.planTier})",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isPrem) AmberAccent else Color.White
                        )
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = CobaltBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Device: ${user.deviceHash.take(12)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onSetUserTier(
                                user.userId,
                                if (isPrem) PlanTier.FREE else PlanTier.PREMIUM
                            )
                        }
                    ) {
                        Text(if (isPrem) "Set Free" else "Set Premium")
                    }
                }
            }
        }

        HorizontalDivider(color = VaultBorder)
        Text("Kunci Anti-Cheat Perangkat (${deviceLocks.size})", style = MaterialTheme.typography.titleMedium)
        deviceLocks.forEach { lock ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("@${lock.ownerUsername}", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = lock.deviceHash.take(18) + "…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onResetDeviceLock(lock.deviceHash) }) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = "Reset kunci perangkat",
                            tint = UsCrimson
                        )
                    }
                }
            }
        }
    }
}
