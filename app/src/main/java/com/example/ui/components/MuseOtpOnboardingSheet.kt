package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.browser.MuseAutomationBridge
import com.example.browser.MuseDomStage
import com.example.data.AccountProfileEntity
import com.example.data.ProfileSessionManager
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class OtpWizardStep {
    INFO,
    OTP,
    PROFILE,
    ACCEPTANCE,
    PREPARING_VM
}

private val CARD_COLOR_PALETTE = listOf(
    0xFF10B981L,
    0xFF14B8A6L,
    0xFF22C55EL,
    0xFFF59E0BL,
    0xFF3B82F6L,
    0xFF6366F1L,
    0xFF0EA5E9L,
    0xFFEF4444L,
    0xFFEC4899L,
    0xFF8B5CF6L
)

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuseOtpOnboardingSheet(
    defaultUsHub: UsHub,
    isPremium: Boolean,
    remainingSlots: Int,
    sessionManager: ProfileSessionManager,
    onCreateIsolatedProfile: suspend (
        name: String,
        platformTag: String,
        email: String,
        startUrl: String,
        usHub: UsHub,
        colorHex: Long
    ) -> Result<AccountProfileEntity>,
    onUpdateVmQuota: (profileId: Long, vmId: String, weeklyPercent: Int, extraLabel: String) -> Unit,
    onOpenAccountInBrowser: (AccountProfileEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(OtpWizardStep.INFO) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var optionalPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var selectedColorHex by remember { mutableLongStateOf(CARD_COLOR_PALETTE[0]) }
    var targetPlatform by remember { mutableStateOf("Muse AI") }

    var otpCode by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var dobText by remember { mutableStateOf("17-08-1996") }

    var createdProfile by remember { mutableStateOf<AccountProfileEntity?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showLiveBrowser by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var detectedVmId by remember { mutableStateOf("") }
    var detectedStage by remember { mutableStateOf(MuseDomStage.LOADING) }
    var pollTick by remember { mutableIntStateOf(0) }

    // Background DOM watcher when profile WebView is active
    LaunchedEffect(createdProfile?.id, step, pollTick) {
        val wv = webViewRef ?: return@LaunchedEffect
        val prof = createdProfile ?: return@LaunchedEffect
        if (step == OtpWizardStep.INFO) return@LaunchedEffect

        delay(1600L)
        wv.evaluateJavascript(MuseAutomationBridge.buildInspectDomStateScript()) { raw ->
            val snap = MuseAutomationBridge.parseDomSnapshot(raw ?: "")
            detectedStage = snap.stage
            if (snap.vmId.isNotBlank()) {
                detectedVmId = snap.vmId
            }
            if (snap.stage == MuseDomStage.HUMAN_CHECK_NEEDED) {
                showLiveBrowser = true
                errorMessage = "Verifikasi manusia terdeteksi di situs. Selesaikan langsung di browser di bawah lalu lanjutkan."
            } else if (step == OtpWizardStep.PREPARING_VM) {
                if (snap.stage == MuseDomStage.CHAT_READY) {
                    statusText = "VM & Chat siap!"
                    sessionManager.flushProfileCookies(prof.profileKey)
                    onUpdateVmQuota(
                        prof.id,
                        detectedVmId.ifBlank { snap.vmId },
                        snap.weeklyPercent ?: 0,
                        "Aktif"
                    )
                    onOpenAccountInBrowser(prof)
                    onDismiss()
                } else {
                    wv.evaluateJavascript(MuseAutomationBridge.buildClickContinueVmScript(), null)
                }
            }
            pollTick++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tambah Akun + OTP Instan",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Login Email + OTP langsung di profil terisolasi. Sisa kuota: $remainingSlots akun.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (createdProfile != null) {
                    TextButton(onClick = { showLiveBrowser = !showLiveBrowser }) {
                        Text(if (showLiveBrowser) "Sembunyikan Web" else "Lihat Browser")
                    }
                }
            }

            // Embedded Isolated WebView (tiny 1.dp when hidden, full height when inspected / human verification needed)
            createdProfile?.let { profile ->
                val hub = remember(profile.usHubId) { UsHub.fromId(profile.usHubId) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (showLiveBrowser) CobaltPrimary else Color.Transparent
                    ),
                    modifier = if (showLiveBrowser) {
                        Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                    }
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = { ctx ->
                            UsRegionLock.enforceAppUsEnvironment(hub)
                            val wv = WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                            sessionManager.attachIsolatedProfile(wv, profile)
                            wv.settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                userAgentString = UsRegionLock.MOBILE_US_USER_AGENT
                            }
                            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                WebViewCompat.addDocumentStartJavaScript(
                                    wv,
                                    UsRegionLock.buildUsLockScript(hub),
                                    setOf("*")
                                )
                            }
                            wv.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean = false

                                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                    view.evaluateJavascript(UsRegionLock.buildUsLockScript(hub), null)
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    view.evaluateJavascript(UsRegionLock.buildUsLockScript(hub), null)
                                    sessionManager.flushProfileCookies(profile.profileKey)
                                    if (step == OtpWizardStep.OTP && email.isNotBlank()) {
                                        view.evaluateJavascript(
                                            MuseAutomationBridge.buildFillEmailAndSubmitScript(email),
                                            null
                                        )
                                    }
                                }
                            }
                            webViewRef = wv
                            val startUrl = if (targetPlatform == "Meta AI") "https://www.meta.ai" else "https://muse.ai"
                            wv.loadUrl(startUrl, UsRegionLock.buildUsHeaders())
                            wv
                        }
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = UsCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = UsCrimson,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            when (step) {
                OtpWizardStep.INFO -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Muse AI", "Meta AI").forEach { plat ->
                            val selected = targetPlatform == plat
                            Surface(
                                onClick = { targetPlatform = plat },
                                shape = RoundedCornerShape(50),
                                color = if (selected) CobaltPrimary else VaultSurfaceElevated,
                                border = BorderStroke(1.dp, if (selected) CobaltBright else VaultBorder)
                            ) {
                                Text(
                                    text = plat,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("NAMA TAMPILAN (OPSIONAL)") },
                        placeholder = { Text("Contoh: Udin Galon") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_display_name_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("EMAIL / GMAIL") },
                        placeholder = { Text("email@gmail.com") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_email_input")
                    )

                    OutlinedTextField(
                        value = optionalPassword,
                        onValueChange = { optionalPassword = it },
                        label = { Text("PASSWORD OPSIONAL (HANYA DI RAM)") },
                        placeholder = { Text("Kosongkan jika pakai OTP penuh") },
                        leadingIcon = { Icon(Icons.Default.Password, contentDescription = null) },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Tampilkan password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("WARNA KARTU", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CARD_COLOR_PALETTE.forEach { hex ->
                            val isChosen = selectedColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isChosen) Modifier.border(3.dp, Color.White, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isChosen) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Dipilih",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        enabled = !isWorking && email.contains("@"),
                        onClick = {
                            scope.launch {
                                isWorking = true
                                errorMessage = null
                                val hub = if (isPremium) defaultUsHub else UsHub.NEW_YORK
                                val startUrl = if (targetPlatform == "Meta AI") "https://www.meta.ai" else "https://muse.ai"
                                val cleanDisplay = displayName.trim().ifEmpty { email.substringBefore("@") }
                                val res = onCreateIsolatedProfile(
                                    cleanDisplay,
                                    targetPlatform,
                                    email.trim(),
                                    startUrl,
                                    hub,
                                    selectedColorHex
                                )
                                res.onSuccess { prof ->
                                    createdProfile = prof
                                    statusText = "Mengirim OTP ke ${email.trim()}…"
                                    step = OtpWizardStep.OTP
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Gagal membuat sesi terisolasi"
                                }
                                isWorking = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("send_otp_button")
                    ) {
                        if (isWorking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Mengirim OTP…")
                        } else {
                            Text("Kirim OTP (Send OTP)", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                OtpWizardStep.OTP -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldSession.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "OTP dikirim ke ${email.trim()}. Cek kotak masuk atau folder spam email Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSession,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.filter { ch -> ch.isDigit() || ch.isLetter() }.take(8) },
                        label = { Text("KODE OTP (DARI EMAIL)") },
                        placeholder = { Text("123456") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    Button(
                        enabled = !isWorking && otpCode.trim().length >= 4,
                        onClick = {
                            scope.launch {
                                isWorking = true
                                errorMessage = null
                                webViewRef?.evaluateJavascript(
                                    MuseAutomationBridge.buildFillOtpAndSubmitScript(otpCode),
                                    null
                                )
                                delay(2200L)
                                webViewRef?.evaluateJavascript(
                                    MuseAutomationBridge.buildInspectDomStateScript()
                                ) { raw ->
                                    val snap = MuseAutomationBridge.parseDomSnapshot(raw ?: "")
                                    when (snap.stage) {
                                        MuseDomStage.CHAT_READY -> {
                                            detectedVmId = snap.vmId
                                            step = OtpWizardStep.ACCEPTANCE
                                        }
                                        MuseDomStage.PREPARING_VM -> {
                                            step = OtpWizardStep.PREPARING_VM
                                        }
                                        else -> {
                                            // Pre-fill first/last name suggestion from Display Name
                                            val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                                            if (firstName.isBlank()) firstName = parts.firstOrNull().orEmpty()
                                            if (lastName.isBlank()) lastName = parts.drop(1).joinToString(" ")
                                            step = OtpWizardStep.PROFILE
                                        }
                                    }
                                    isWorking = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("verify_otp_button")
                    ) {
                        if (isWorking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Memverifikasi…")
                        } else {
                            Text("Verifikasi & Simpan Akun", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                webViewRef?.evaluateJavascript(
                                    MuseAutomationBridge.buildFillEmailAndSubmitScript(email),
                                    null
                                )
                                statusText = "Mengirim ulang OTP ke ${email.trim()}…"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kirim Ulang OTP")
                        }
                        OutlinedButton(
                            onClick = { step = OtpWizardStep.PROFILE },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Lanjut Isi Profil")
                        }
                    }
                }

                OtpWizardStep.PROFILE -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CobaltPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Lengkapi Nama & Tanggal Lahir (jika diminta server Muse/Meta).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val sample = MuseAutomationBridge.randomUsPersona()
                                    firstName = sample.firstName
                                    lastName = sample.lastName
                                    dobText = sample.dobDdMmYyyy
                                }
                            ) {
                                Text("Acak US")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("FIRST NAME (NAMA DEPAN)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("LAST NAME (NAMA BELAKANG)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dobText,
                        onValueChange = { dobText = it },
                        label = { Text("DATE OF BIRTH (DD-MM-YYYY)") },
                        placeholder = { Text("17-08-1996") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = !isWorking && firstName.isNotBlank(),
                        onClick = {
                            scope.launch {
                                isWorking = true
                                webViewRef?.evaluateJavascript(
                                    MuseAutomationBridge.buildFillProfileAndSubmitScript(
                                        firstName = firstName.trim(),
                                        lastName = lastName.trim(),
                                        dobDdMmYyyy = dobText.trim(),
                                        passwordOptional = optionalPassword
                                    ),
                                    null
                                )
                                delay(1600L)
                                isWorking = false
                                step = OtpWizardStep.ACCEPTANCE
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("complete_profile_button")
                    ) {
                        Text("Lengkapi & Simpan Akun", fontWeight = FontWeight.Bold)
                    }
                }

                OtpWizardStep.ACCEPTANCE -> {
                    val prof = createdProfile
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CobaltPrimary.copy(alpha = 0.2f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSession)
                                }
                            }
                            Text("Registrasi Diterima", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(
                                text = "Akun '${prof?.name ?: displayName}' (${email.trim()}) tersimpan di sesi terisolasi #${prof?.slotNumber ?: 1}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (detectedVmId.isNotBlank()) {
                                Text(
                                    text = "VM ID: $detectedVmId",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = EmeraldSession
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            webViewRef?.evaluateJavascript(MuseAutomationBridge.buildClickContinueVmScript(), null)
                            statusText = "Menyiapkan VM & membuka chat…"
                            step = OtpWizardStep.PREPARING_VM
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_vm_and_open_chat_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Proses Registrasi & Buka Chat", fontWeight = FontWeight.Bold)
                    }

                    if (prof != null) {
                        Button(
                            onClick = {
                                sessionManager.flushProfileCookies(prof.profileKey)
                                onOpenAccountInBrowser(prof)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Buka Langsung di Browser Terisolasi")
                        }
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simpan Saja (Nanti)")
                    }
                }

                OtpWizardStep.PREPARING_VM -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = CobaltBright)
                        Text(
                            text = if (detectedStage == MuseDomStage.CHAT_READY) "Registered Successfully ✓"
                            else "Preparing VM & Memproses Registrasi…",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = statusText.ifBlank { "Mengklik Continue otomatis & menyiapkan sesi terisolasi…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        createdProfile?.let { prof ->
                            OutlinedButton(
                                onClick = {
                                    sessionManager.flushProfileCookies(prof.profileKey)
                                    onOpenAccountInBrowser(prof)
                                    onDismiss()
                                }
                            ) {
                                Text("Buka Browser Sekarang")
                            }
                        }
                    }
                }
            }

            if (step != OtpWizardStep.PREPARING_VM) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tutup")
                }
            }
        }
    }
}
