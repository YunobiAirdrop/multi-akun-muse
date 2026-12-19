package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.browser.MuseAutomationBridge
import com.example.browser.MuseDomStage
import com.example.data.AccountProfileEntity
import com.example.data.ProfileSessionManager
import com.example.tempmail.TempMailManager
import com.example.tempmail.TempMailNotificationHelper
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
    AUTOMATING,
    SUCCESS
}

private enum class BrowserPreviewMode {
    COMPACT,
    EXPANDED,
    HIDDEN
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
    tempMailManager: TempMailManager,
    initialEmail: String = "",
    onOpenTempMail: () -> Unit = {},
    onCreateIsolatedProfile: suspend (
        name: String,
        platformTag: String,
        email: String,
        startUrl: String,
        usHub: UsHub,
        colorHex: Long
    ) -> Result<AccountProfileEntity>,
    onUpdateVmQuota: (profileId: Long, vmId: String, weeklyPercent: Int, extraLabel: String) -> Unit,
    onSaveFallbackCookies: (profileId: Long, cookiesJson: String) -> Unit = { _, _ -> },
    onOpenAccountInBrowser: (AccountProfileEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tempAccount by tempMailManager.account.collectAsStateWithLifecycle()
    val tempLatestOtp by tempMailManager.latestOtp.collectAsStateWithLifecycle()
    val tempIsLoading by tempMailManager.isLoading.collectAsStateWithLifecycle()

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    var step by remember { mutableStateOf(OtpWizardStep.INFO) }
    var targetPlatform by remember { mutableStateOf("Muse AI") }
    var displayName by remember { mutableStateOf("") }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var dobText by remember { mutableStateOf("17-08-1996") }
    var optionalPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var selectedColorHex by remember { mutableLongStateOf(CARD_COLOR_PALETTE[0]) }

    var otpCode by remember { mutableStateOf("") }
    var lastAutoSubmittedOtp by remember { mutableStateOf<String?>(null) }
    var autoOtpAppliedMessage by remember { mutableStateOf<String?>(null) }
    var createdProfile by remember { mutableStateOf<AccountProfileEntity?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var previewMode by remember { mutableStateOf(BrowserPreviewMode.COMPACT) }

    var isWorking by remember { mutableStateOf(false) }
    var isSubmittingOtp by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Menyiapkan profil terisolasi…") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var detectedVmId by remember { mutableStateOf("") }
    var detectedStage by remember { mutableStateOf(MuseDomStage.LOADING) }
    var pageLoadedOnce by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf("") }

    var landingAttempts by remember { mutableIntStateOf(0) }
    var emailAttempts by remember { mutableIntStateOf(0) }
    var profileAttempts by remember { mutableIntStateOf(0) }
    var vmAttempts by remember { mutableIntStateOf(0) }
    var lastActionAtMs by remember { mutableLongStateOf(0L) }
    var pollTick by remember { mutableIntStateOf(0) }

    val persistSession: (AccountProfileEntity) -> Unit = { prof ->
        sessionManager.flushProfileCookies(prof.profileKey)
        if (!sessionManager.isMultiProfileSupported) {
            val wv = webViewRef
            if (wv != null) {
                val snap = sessionManager.snapshotFallbackCookiesIfNeeded(
                    wv,
                    listOf(
                        currentUrl,
                        prof.lastUrl,
                        "https://muse.ai",
                        "https://www.meta.ai",
                        "https://auth.meta.com"
                    )
                )
                if (snap.isNotBlank() && snap != "{}") {
                    onSaveFallbackCookies(prof.id, snap)
                }
            }
        }
    }

    val isUsingTempMail = tempAccount != null && email.trim().equals(tempAccount!!.address, ignoreCase = true)

    // Real auto-fill & auto-submit when Temp Mail receives an OTP while on OTP_STEP
    LaunchedEffect(tempLatestOtp, detectedStage, step, isUsingTempMail) {
        val code = tempLatestOtp
        if (step == OtpWizardStep.AUTOMATING &&
            detectedStage == MuseDomStage.OTP_STEP &&
            isUsingTempMail &&
            !code.isNullOrBlank() &&
            code != lastAutoSubmittedOtp &&
            !isSubmittingOtp
        ) {
            val wv = webViewRef ?: return@LaunchedEffect
            lastAutoSubmittedOtp = code
            otpCode = code
            autoOtpAppliedMessage = "OTP $code masuk otomatis dari Temp Mail!"
            isSubmittingOtp = true
            errorMessage = null
            statusText = "OTP $code dari Temp Mail terdeteksi — mengisi & menekan Confirm otomatis…"
            wv.evaluateJavascript(MuseAutomationBridge.buildFillOtpAndSubmitScript(code)) { res ->
                val clean = res?.trim()?.removeSurrounding("\"") ?: ""
                if (clean == "NO_OTP_INPUT") {
                    previewMode = BrowserPreviewMode.EXPANDED
                    errorMessage = "OTP $code sudah masuk dari Temp Mail, tapi kotak OTP belum terdeteksi otomatis. Ketuk kotak di browser bawah."
                    isSubmittingOtp = false
                }
            }
            delay(2800L)
            wv.evaluateJavascript(MuseAutomationBridge.buildInspectDomStateScript()) { raw ->
                val snap = MuseAutomationBridge.parseDomSnapshot(raw ?: "")
                detectedStage = snap.stage
                if (snap.errorText.isNotBlank()) {
                    errorMessage = "Dari situs: ${snap.errorText}"
                } else if (snap.stage == MuseDomStage.CHAT_READY) {
                    createdProfile?.let { prof ->
                        persistSession(prof)
                        onUpdateVmQuota(
                            prof.id,
                            snap.vmId.ifBlank { detectedVmId },
                            snap.weeklyPercent ?: 0,
                            "Terdaftar"
                        )
                    }
                    step = OtpWizardStep.SUCCESS
                } else if (snap.stage == MuseDomStage.OTP_STEP) {
                    statusText = "OTP $code sudah diisi. Jika belum lanjut, ketuk Confirm di browser bawah."
                } else {
                    statusText = "OTP $code diterima! Melanjutkan ke ${stageLabelId(snap.stage)}…"
                }
                isSubmittingOtp = false
            }
        }
    }

    // Real DOM-driven automation loop while AUTOMATING
    LaunchedEffect(createdProfile?.id, step, pollTick, pageLoadedOnce) {
        val wv = webViewRef ?: return@LaunchedEffect
        val prof = createdProfile ?: return@LaunchedEffect
        if (step != OtpWizardStep.AUTOMATING || !pageLoadedOnce) return@LaunchedEffect

        delay(1200L)
        wv.evaluateJavascript(MuseAutomationBridge.buildInspectDomStateScript()) { raw ->
            val snap = MuseAutomationBridge.parseDomSnapshot(raw ?: "")
            detectedStage = snap.stage
            if (snap.url.isNotBlank()) currentUrl = snap.url
            if (snap.vmId.isNotBlank()) detectedVmId = snap.vmId
            if (snap.errorText.isNotBlank()) {
                errorMessage = "Dari situs: ${snap.errorText}"
            }

            val now = System.currentTimeMillis()
            val canAct = (now - lastActionAtMs) >= 2200L

            when (snap.stage) {
                MuseDomStage.HUMAN_CHECK_NEEDED -> {
                    previewMode = BrowserPreviewMode.EXPANDED
                    statusText = "Verifikasi keamanan (CAPTCHA) terdeteksi."
                    errorMessage = "Selesaikan verifikasi manusia langsung di preview browser di bawah — bot akan otomatis lanjut setelah selesai."
                }

                MuseDomStage.CHAT_READY -> {
                    persistSession(prof)
                    onUpdateVmQuota(
                        prof.id,
                        detectedVmId.ifBlank { snap.vmId },
                        snap.weeklyPercent ?: 0,
                        "Terdaftar"
                    )
                    statusText = "Akun berhasil terdaftar & login di $targetPlatform!"
                    errorMessage = null
                    step = OtpWizardStep.SUCCESS
                    return@evaluateJavascript
                }

                MuseDomStage.LANDING_CHOICE -> {
                    if (canAct && landingAttempts < 4) {
                        lastActionAtMs = now
                        landingAttempts++
                        statusText = "Membuka pendaftaran baru (Create new account)…"
                        wv.evaluateJavascript(MuseAutomationBridge.buildClickCreateNewAccountScript()) { res ->
                            val clean = res?.trim()?.removeSurrounding("\"") ?: ""
                            if (clean == "NO_LANDING_BUTTON" && landingAttempts >= 2) {
                                previewMode = BrowserPreviewMode.EXPANDED
                                errorMessage = "Ketuk 'Create new account' atau 'Use another account' pada browser di bawah."
                            }
                        }
                    } else if (landingAttempts >= 4) {
                        previewMode = BrowserPreviewMode.EXPANDED
                        statusText = "Ketuk 'Create new account' di browser bawah untuk melanjutkan."
                    }
                }

                MuseDomStage.EMAIL_STEP -> {
                    if (canAct && emailAttempts < 3 && email.isNotBlank()) {
                        lastActionAtMs = now
                        emailAttempts++
                        statusText = "Mengisi Gmail ${email.trim()} & mengirim…"
                        errorMessage = null
                        wv.evaluateJavascript(MuseAutomationBridge.buildFillEmailAndSubmitScript(email)) { res ->
                            val clean = res?.trim()?.removeSurrounding("\"") ?: ""
                            if (clean == "NO_EMAIL_INPUT") {
                                previewMode = BrowserPreviewMode.EXPANDED
                                errorMessage = "Kolom email tidak terdeteksi otomatis. Isi langsung di browser di bawah."
                            }
                        }
                    } else if (emailAttempts >= 3) {
                        statusText = "Menunggu konfirmasi email di browser…"
                    }
                }

                MuseDomStage.PROFILE_STEP -> {
                    if (snap.profileFillState == "NEED_DOB_MANUAL" || snap.profileFillState == "NEED_CONFIRM_MANUAL") {
                        previewMode = BrowserPreviewMode.EXPANDED
                        statusText = "Pilih Month / Day / Year lalu tekan Confirm di bawah."
                        errorMessage = "Nama sudah diisi otomatis. Jika dropdown tanggal lahir belum terpilih, pilih langsung di browser bawah lalu ketuk Confirm — bot lanjut otomatis ke OTP."
                    } else if (canAct && profileAttempts < 2 && firstName.isNotBlank() && snap.profileFillState != "RUNNING") {
                        lastActionAtMs = now
                        profileAttempts++
                        statusText = "Mengisi Nama & Tanggal Lahir (${dobText.trim()})…"
                        wv.evaluateJavascript(
                            MuseAutomationBridge.buildFillProfileAndSubmitScript(
                                firstName = firstName.trim(),
                                lastName = lastName.trim(),
                                dobDdMmYyyy = dobText.trim(),
                                passwordOptional = optionalPassword
                            )
                        ) { res ->
                            val clean = res?.trim()?.removeSurrounding("\"") ?: ""
                            if (clean.contains("SELECTING_DOB")) {
                                statusText = "Memilih Month, Day, Year & menekan Confirm…"
                            }
                        }
                    } else if (profileAttempts >= 2 && snap.profileFillState != "SUBMITTED") {
                        previewMode = BrowserPreviewMode.EXPANDED
                        statusText = "Lengkapi tanggal lahir & tekan Confirm di browser bawah."
                    }
                }

                MuseDomStage.OTP_STEP -> {
                    if (!isSubmittingOtp) {
                        statusText = "Halaman kode OTP siap! Cek Gmail (${email.trim()}) & masukkan 6 digit di atas."
                    }
                }

                MuseDomStage.PREPARING_VM -> {
                    statusText = "Menyiapkan VM & workspace $targetPlatform…"
                    if (canAct && vmAttempts < 8) {
                        lastActionAtMs = now
                        vmAttempts++
                        wv.evaluateJavascript(MuseAutomationBridge.buildClickContinueVmScript(), null)
                    }
                }

                MuseDomStage.LOADING, MuseDomStage.UNKNOWN -> {
                    if (statusText.startsWith("Menyiapkan profil")) {
                        statusText = "Memuat halaman $targetPlatform…"
                    }
                    // On initial Muse workspace screens that have a Continue/Get started button
                    if (canAct && currentUrl.contains("muse.ai") && !currentUrl.contains("aymh")) {
                        lastActionAtMs = now
                        wv.evaluateJavascript(MuseAutomationBridge.buildClickContinueVmScript(), null)
                    }
                }
            }
            pollTick++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            createdProfile?.let { prof ->
                if (webViewRef != null) persistSession(prof)
            }
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            createdProfile?.let { prof -> if (webViewRef != null) persistSession(prof) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (step) {
                            OtpWizardStep.INFO -> "Daftar Otomatis $targetPlatform"
                            OtpWizardStep.AUTOMATING -> "Bot Pendaftaran Berjalan"
                            OtpWizardStep.SUCCESS -> "Berhasil Terdaftar!"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = when (step) {
                            OtpWizardStep.INFO -> "Isi data sekali — bot jalankan daftar & isi formulir otomatis. Sisa kuota: $remainingSlots akun."
                            OtpWizardStep.AUTOMATING -> statusText
                            OtpWizardStep.SUCCESS -> "Akun sudah login di sesi terisolasi. Tidak perlu daftar ulang."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (createdProfile != null && step == OtpWizardStep.AUTOMATING) {
                    TextButton(
                        onClick = {
                            previewMode = when (previewMode) {
                                BrowserPreviewMode.COMPACT -> BrowserPreviewMode.EXPANDED
                                BrowserPreviewMode.EXPANDED -> BrowserPreviewMode.HIDDEN
                                BrowserPreviewMode.HIDDEN -> BrowserPreviewMode.COMPACT
                            }
                        }
                    ) {
                        Text(
                            when (previewMode) {
                                BrowserPreviewMode.COMPACT -> "Perbesar"
                                BrowserPreviewMode.EXPANDED -> "Sembunyi"
                                BrowserPreviewMode.HIDDEN -> "Lihat Web"
                            }
                        )
                    }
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
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            when (step) {
                OtpWizardStep.INFO -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                        TextButton(
                            onClick = {
                                val sample = MuseAutomationBridge.randomUsPersona()
                                firstName = sample.firstName
                                lastName = sample.lastName
                                dobText = sample.dobDdMmYyyy
                                if (displayName.isBlank()) displayName = "${sample.firstName} ${sample.lastName}"
                            }
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Acak US")
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("EMAIL / TEMP MAIL (WAJIB)") },
                        placeholder = { Text("email@gmail.com atau pakai Temp Mail") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_email_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            enabled = !tempIsLoading,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !TempMailNotificationHelper.hasPermission(context)
                                ) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                scope.launch {
                                    errorMessage = null
                                    val res = tempMailManager.ensureAccountReady()
                                    res.onSuccess { acc ->
                                        email = acc.address
                                        lastAutoSubmittedOtp = null
                                        tempMailManager.startPolling()
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Gagal membuat Temp Mail"
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("otp_use_tempmail_button")
                        ) {
                            if (tempIsLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (tempAccount != null) "Pakai Temp Mail" else "Buat Temp Mail")
                        }
                        if (tempAccount != null) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        val res = tempMailManager.generateNewAddressSuspend()
                                        res.onSuccess { acc ->
                                            email = acc.address
                                            lastAutoSubmittedOtp = null
                                        }
                                    }
                                },
                                enabled = !tempIsLoading
                            ) {
                                Text("Ganti Baru")
                            }
                        }
                    }
                    if (isUsingTempMail) {
                        Text(
                            text = "Mode Temp Mail Aktif (${tempAccount!!.provider.label}): kode OTP akan diberi notifikasi & diisi otomatis.",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSession
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("FIRST NAME") },
                            placeholder = { Text("Mason") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("otp_first_name_input")
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = { Text("LAST NAME") },
                            placeholder = { Text("Carter") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("otp_last_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = dobText,
                        onValueChange = { dobText = it },
                        label = { Text("TANGGAL LAHIR (DD-MM-YYYY)") },
                        placeholder = { Text("17-08-1996") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_dob_input")
                    )

                    OutlinedTextField(
                        value = optionalPassword,
                        onValueChange = { optionalPassword = it },
                        label = { Text("PASSWORD OPSIONAL (HANYA DI RAM)") },
                        placeholder = { Text("Kosongkan jika pakai OTP email") },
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

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("NAMA KARTU (OPSIONAL)") },
                        placeholder = { Text("Otomatis dari nama depan") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_display_name_input")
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
                        enabled = !isWorking && email.contains("@") && email.contains("."),
                        onClick = {
                            scope.launch {
                                isWorking = true
                                errorMessage = null
                                // Auto-fill US name if left blank so Muse "Finish creating your account" always succeeds
                                if (firstName.isBlank()) {
                                    val sample = MuseAutomationBridge.randomUsPersona()
                                    firstName = sample.firstName
                                    if (lastName.isBlank()) lastName = sample.lastName
                                    if (dobText.isBlank()) dobText = sample.dobDdMmYyyy
                                }
                                val hub = if (isPremium) defaultUsHub else UsHub.NEW_YORK
                                val startUrl = if (targetPlatform == "Meta AI") "https://www.meta.ai" else "https://muse.ai"
                                val cleanDisplay = displayName.trim()
                                    .ifEmpty { "$firstName $lastName".trim() }
                                    .ifEmpty { email.substringBefore("@") }
                                val res = onCreateIsolatedProfile(
                                    cleanDisplay,
                                    targetPlatform,
                                    email.trim(),
                                    startUrl,
                                    hub,
                                    selectedColorHex
                                )
                                res.onSuccess { prof ->
                                    landingAttempts = 0
                                    emailAttempts = 0
                                    profileAttempts = 0
                                    vmAttempts = 0
                                    lastAutoSubmittedOtp = null
                                    autoOtpAppliedMessage = null
                                    if (isUsingTempMail) {
                                        tempMailManager.clearLatestOtp()
                                        tempMailManager.startPolling()
                                    }
                                    pageLoadedOnce = false
                                    detectedStage = MuseDomStage.LOADING
                                    createdProfile = prof
                                    statusText = "Membuka $targetPlatform di sesi terisolasi baru…"
                                    step = OtpWizardStep.AUTOMATING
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
                            Text("Menyiapkan Bot…")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mulai Daftar Otomatis", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                OtpWizardStep.AUTOMATING -> {
                    // Live progress card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CobaltPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = CobaltBright,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Tahap: ${stageLabelId(detectedStage)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Show OTP input right here the moment Muse reaches the 6-digit OTP screen
                    if (detectedStage == MuseDomStage.OTP_STEP) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldSession.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isUsingTempMail) {
                                        "Menunggu OTP otomatis dari Temp Mail (${email.trim()})…"
                                    } else {
                                        "Masukkan Kode OTP 6 Digit dari ${email.trim()}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldSession,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!autoOtpAppliedMessage.isNullOrBlank()) {
                                    Text(
                                        text = autoOtpAppliedMessage.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CobaltBright
                                    )
                                }
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter { ch -> ch.isDigit() }.take(6) },
                                    label = { Text("KODE OTP 6 DIGIT") },
                                    placeholder = { Text("123456") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_code_input")
                                )
                                Button(
                                    enabled = !isSubmittingOtp && otpCode.length >= 4,
                                    onClick = {
                                        val wv = webViewRef ?: return@Button
                                        scope.launch {
                                            isSubmittingOtp = true
                                            errorMessage = null
                                            statusText = "Mengisi 6 digit kode OTP & menekan Confirm…"
                                            wv.evaluateJavascript(
                                                MuseAutomationBridge.buildFillOtpAndSubmitScript(otpCode)
                                            ) { res ->
                                                val clean = res?.trim()?.removeSurrounding("\"") ?: ""
                                                if (clean == "NO_OTP_INPUT") {
                                                    previewMode = BrowserPreviewMode.EXPANDED
                                                    errorMessage = "Kotak OTP tidak ditemukan otomatis. Ketik kode langsung pada browser di bawah."
                                                    isSubmittingOtp = false
                                                }
                                            }
                                            delay(2600L)
                                            wv.evaluateJavascript(MuseAutomationBridge.buildInspectDomStateScript()) { raw ->
                                                val snap = MuseAutomationBridge.parseDomSnapshot(raw ?: "")
                                                detectedStage = snap.stage
                                                if (snap.errorText.isNotBlank()) {
                                                    errorMessage = "Kode ditolak / error situs: ${snap.errorText}"
                                                } else if (snap.stage == MuseDomStage.OTP_STEP) {
                                                    previewMode = BrowserPreviewMode.EXPANDED
                                                    errorMessage = "Masih di halaman OTP. Pastikan kode 6 digit benar, lalu cek tombol Confirm di browser bawah."
                                                } else if (snap.stage == MuseDomStage.CHAT_READY) {
                                                    createdProfile?.let { prof ->
                                                        persistSession(prof)
                                                        onUpdateVmQuota(
                                                            prof.id,
                                                            snap.vmId.ifBlank { detectedVmId },
                                                            snap.weeklyPercent ?: 0,
                                                            "Terdaftar"
                                                        )
                                                    }
                                                    step = OtpWizardStep.SUCCESS
                                                } else {
                                                    statusText = "Kode OTP diterima! Melanjutkan ke ${stageLabelId(snap.stage)}…"
                                                }
                                                isSubmittingOtp = false
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("verify_otp_button")
                                ) {
                                    if (isSubmittingOtp) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Memverifikasi ke $targetPlatform…")
                                    } else {
                                        Text("Kirim OTP & Selesaikan", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Live action controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                landingAttempts = 0
                                emailAttempts = 0
                                profileAttempts = 0
                                lastActionAtMs = 0L
                                errorMessage = null
                                statusText = "Mengulangi deteksi & pengisian otomatis…"
                                pollTick++
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ulangi")
                        }
                        OutlinedButton(
                            onClick = {
                                tempMailManager.refreshNow()
                                onOpenTempMail()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("otp_open_tempmail_inbox_button")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Inbox")
                        }
                        createdProfile?.let { prof ->
                            OutlinedButton(
                                onClick = {
                                    persistSession(prof)
                                    onOpenAccountInBrowser(prof)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Buka")
                            }
                        }
                    }
                }

                OtpWizardStep.SUCCESS -> {
                    val prof = createdProfile
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, EmeraldSession.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = EmeraldSession.copy(alpha = 0.18f),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSession, modifier = Modifier.size(30.dp))
                                }
                            }
                            Text("Terdaftar & Sudah Login!", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(
                                text = "Akun '${prof?.name ?: displayName}' (${email.trim()}) sudah masuk ke $targetPlatform di sesi terisolasi #${prof?.slotNumber ?: 1}.",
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

                    if (prof != null) {
                        Button(
                            onClick = {
                                persistSession(prof)
                                onOpenAccountInBrowser(prof)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_vm_and_open_chat_button")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Buka Chat $targetPlatform (Sudah Login)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Live embedded isolated WebView (visible during AUTOMATING so user sees real progress & can assist dropdown/CAPTCHA)
            createdProfile?.let { profile ->
                val hub = remember(profile.usHubId) { UsHub.fromId(profile.usHubId) }
                val previewHeight = when {
                    step != OtpWizardStep.AUTOMATING -> 1.dp
                    previewMode == BrowserPreviewMode.EXPANDED -> 400.dp
                    previewMode == BrowserPreviewMode.HIDDEN -> 1.dp
                    else -> 280.dp
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (previewHeight > 10.dp) CobaltPrimary else Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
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
                            // Ensure brand-new signup never inherits an old account's cookies on non-MULTI_PROFILE devices
                            if (!sessionManager.isMultiProfileSupported) {
                                sessionManager.resetLegacySharedStorageBeforeSwitch()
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
                                    currentUrl = url
                                    view.evaluateJavascript(UsRegionLock.buildUsLockScript(hub), null)
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    currentUrl = url
                                    view.evaluateJavascript(UsRegionLock.buildUsLockScript(hub), null)
                                    sessionManager.flushProfileCookies(profile.profileKey)
                                    pageLoadedOnce = true
                                    pollTick++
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

            TextButton(
                onClick = {
                    createdProfile?.let { prof -> if (webViewRef != null) persistSession(prof) }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tutup")
            }
        }
    }
}

private fun stageLabelId(stage: MuseDomStage): String = when (stage) {
    MuseDomStage.LOADING -> "Memuat situs…"
    MuseDomStage.LANDING_CHOICE -> "Memilih Create new account"
    MuseDomStage.EMAIL_STEP -> "Mengisi Email / Gmail"
    MuseDomStage.PROFILE_STEP -> "Mengisi Nama & Tanggal Lahir"
    MuseDomStage.OTP_STEP -> "Menunggu Kode OTP 6 Digit"
    MuseDomStage.PREPARING_VM -> "Menyiapkan VM & Workspace"
    MuseDomStage.CHAT_READY -> "Siap & Sudah Login!"
    MuseDomStage.HUMAN_CHECK_NEEDED -> "Perlu Verifikasi Manusia"
    MuseDomStage.UNKNOWN -> "Memeriksa halaman…"
}
