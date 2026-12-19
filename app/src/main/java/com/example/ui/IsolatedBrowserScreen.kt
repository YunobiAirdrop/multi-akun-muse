package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VpnKey
import com.example.browser.MuseAutomationBridge
import com.example.vpn.VpnTunnelState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.AccountProfileEntity
import com.example.data.ProfileSessionManager
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBg
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun IsolatedBrowserScreen(
    profile: AccountProfileEntity,
    totalAccountsCount: Int,
    isPremium: Boolean,
    sessionManager: ProfileSessionManager,
    vpnState: VpnTunnelState,
    globalProxyAddress: String,
    statusMessage: String?,
    pendingAutoFillScript: String?,
    onConsumeAutoFillScript: () -> Unit,
    onClearStatusMessage: () -> Unit,
    onBackToVault: () -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    onOpenUsLockInspector: () -> Unit,
    onOpenVpnManager: () -> Unit,
    onOpenKontrolHp: () -> Unit,
    onOpenTempMail: () -> Unit = {},
    tempMailUnreadCount: Int = 0,
    onToggleAutoApprove: () -> Unit,
    onQuotaDetected: (vmId: String, weeklyPercent: Int) -> Unit,
    onNavigationChanged: (profileId: Long, url: String, title: String) -> Unit,
    onSaveFallbackCookies: (profileId: Long, cookiesJson: String) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onEditProfile: () -> Unit,
    onClearSession: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val hub = remember(profile.usHubId) { UsHub.fromId(profile.usHubId) }

    var webViewRef by remember(profile.id) { mutableStateOf<WebView?>(null) }
    var addressBarText by remember(profile.id) { mutableStateOf(profile.lastUrl) }
    var currentTitle by remember(profile.id) { mutableStateOf(profile.lastTitle) }
    var loadProgress by remember(profile.id) { mutableIntStateOf(0) }
    var isLoading by remember(profile.id) { mutableStateOf(false) }
    var canGoBack by remember(profile.id) { mutableStateOf(false) }
    var canGoForward by remember(profile.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var resetCounter by remember(profile.id) { mutableIntStateOf(0) }
    val visitedUrls = remember(profile.id) { mutableListOf(profile.lastUrl) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    LaunchedEffect(pendingAutoFillScript) {
        val script = pendingAutoFillScript
        if (!script.isNullOrBlank()) {
            webViewRef?.evaluateJavascript(script, null)
            onConsumeAutoFillScript()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBackToVault()
        }
    }

    fun navigateTo(rawInput: String) {
        focusManager.clearFocus()
        val resolved = UsRegionLock.resolveNavigationUrl(rawInput)
        addressBarText = resolved
        webViewRef?.loadUrl(resolved, UsRegionLock.buildUsHeaders())
    }

    Scaffold(
        containerColor = VaultBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Account Switcher + US-Only Lock Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBackToVault,
                        modifier = Modifier.testTag("browser_back_to_vault_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "Kembali ke daftar akun",
                            tint = TextPrimary
                        )
                    }

                    Surface(
                        onClick = onOpenAccountSwitcher,
                        shape = RoundedCornerShape(12.dp),
                        color = VaultSurfaceElevated,
                        border = BorderStroke(1.dp, Color(profile.accentColorHex).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browser_switch_account_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(profile.accentColorHex),
                                modifier = Modifier.size(8.dp)
                            ) {}
                            Text(
                                text = "#${profile.slotNumber.toString().padStart(4, '0')} • ${profile.name}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val hasProxy = globalProxyAddress.isNotBlank() || profile.proxyAddress.isNotBlank()
                    val (vpnPillLabel, vpnPillColor) = when {
                        vpnState is VpnTunnelState.Connected -> "VPN ON" to EmeraldSession
                        hasProxy -> "PRX ON" to EmeraldSession
                        vpnState is VpnTunnelState.Connecting -> "VPN…" to AmberAccent
                        vpnState is VpnTunnelState.Error -> "VPN ERR" to UsCrimson
                        else -> "VPN OFF" to TextSecondary
                    }
                    Surface(
                        onClick = onOpenVpnManager,
                        shape = RoundedCornerShape(12.dp),
                        color = vpnPillColor.copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            vpnPillColor.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag("browser_vpn_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = "Status VPN US",
                                tint = vpnPillColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = vpnPillLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenUsLockInspector,
                        shape = RoundedCornerShape(12.dp),
                        color = UsCrimson.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, UsCrimson.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("browser_us_lock_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Lokasi Terkunci Amerika",
                                tint = UsCrimson,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "US-${hub.stateCode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Row 2: URL / Search Bar + Reload + Overflow Menu
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VaultSurface,
                    border = BorderStroke(1.dp, VaultBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (addressBarText.startsWith("https://")) {
                                Icons.Default.Lock
                            } else {
                                Icons.Default.Public
                            },
                            contentDescription = null,
                            tint = if (addressBarText.startsWith("https://")) EmeraldSession else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))

                        BasicTextField(
                            value = addressBarText,
                            onValueChange = { addressBarText = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = TextPrimary,
                                fontFamily = MonoFontFamily,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(CobaltPrimary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { navigateTo(addressBarText) }
                            ),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (addressBarText.isEmpty()) {
                                        Text(
                                            text = "URL atau cari di Google US…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_url_input")
                        )

                        IconButton(
                            onClick = {
                                if (isLoading) {
                                    webViewRef?.stopLoading()
                                } else {
                                    webViewRef?.reload()
                                }
                            },
                            modifier = Modifier.testTag("browser_reload_button")
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                contentDescription = if (isLoading) "Berhenti" else "Muat ulang",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Menu browser",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Buka Muse AI (muse.ai)") },
                                    onClick = {
                                        menuExpanded = false
                                        navigateTo("https://muse.ai")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Buka Meta AI (meta.ai)") },
                                    onClick = {
                                        menuExpanded = false
                                        navigateTo("https://www.meta.ai")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Buka Facebook (m.facebook.com)") },
                                    onClick = {
                                        menuExpanded = false
                                        navigateTo("https://m.facebook.com")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Buka Instagram") },
                                    onClick = {
                                        menuExpanded = false
                                        navigateTo("https://www.instagram.com")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cek IP & Lokasi Browser (ipwho.is)") },
                                    onClick = {
                                        menuExpanded = false
                                        navigateTo("https://ipwho.is")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Pengaturan VPN US Built-In") },
                                    leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenVpnManager()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (tempMailUnreadCount > 0) "Temp Mail & OTP ($tempMailUnreadCount baru)"
                                            else "Temp Mail & OTP Built-In"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldSession) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenTempMail()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Kontrol HP • Smart Auto-Fill") },
                                    leadingIcon = { Icon(Icons.Default.TouchApp, contentDescription = null, tint = CobaltBright) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenKontrolHp()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cek Kuota & VM ID Halaman Ini") },
                                    onClick = {
                                        menuExpanded = false
                                        webViewRef?.evaluateJavascript(MuseAutomationBridge.buildInspectDomStateScript()) { raw ->
                                            val snap = MuseAutomationBridge.parseDomSnapshot(raw)
                                            onQuotaDetected(snap.vmId, snap.weeklyPercent ?: profile.weeklyUsagePercent)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Auto-Approve Akun: ${if (profile.autoApprove) "ON" else "OFF"}") },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleAutoApprove()
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (profile.isDesktopMode) "Beralih ke Mode Mobile US"
                                            else "Beralih ke Mode Desktop US"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (profile.isDesktopMode) {
                                                Icons.Default.PhoneAndroid
                                            } else {
                                                Icons.Default.DesktopWindows
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleDesktopMode()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Akun & Proxy US") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditProfile()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reset Sesi & Cookie Akun Ini", color = UsCrimson) },
                                    leadingIcon = {
                                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = UsCrimson)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onClearSession()
                                        resetCounter++
                                    }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = isLoading) {
                    LinearProgressIndicator(
                        progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                        color = CobaltPrimary,
                        trackColor = VaultSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = canGoBack,
                        onClick = { webViewRef?.goBack() },
                        modifier = Modifier.testTag("browser_nav_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Mundur",
                            tint = if (canGoBack) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                        )
                    }

                    IconButton(
                        enabled = canGoForward,
                        onClick = { webViewRef?.goForward() },
                        modifier = Modifier.testTag("browser_nav_forward")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Maju",
                            tint = if (canGoForward) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                        )
                    }

                    IconButton(
                        onClick = { navigateTo(UsRegionLock.DEFAULT_HOME_URL) },
                        modifier = Modifier.testTag("browser_nav_home")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Beranda Facebook",
                            tint = TextPrimary
                        )
                    }

                    Surface(
                        onClick = onOpenAccountSwitcher,
                        shape = RoundedCornerShape(12.dp),
                        color = CobaltPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("browser_bottom_switch_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Ganti akun",
                                tint = CobaltBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Ganti ($totalAccountsCount)",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenTempMail,
                        modifier = Modifier.testTag("browser_tempmail_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = "Temp Mail & OTP",
                                tint = EmeraldSession
                            )
                            if (tempMailUnreadCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = UsCrimson,
                                    modifier = Modifier
                                        .size(10.dp)
                                        .align(Alignment.TopEnd)
                                ) {}
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenKontrolHp,
                        modifier = Modifier.testTag("browser_kontrol_hp_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = "Kontrol HP Auto-Fill",
                            tint = Color(0xFF8B5CF6)
                        )
                    }

                    IconButton(
                        onClick = onBackToVault,
                        modifier = Modifier.testTag("browser_nav_vault")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "Daftar akun",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val effectiveProxy = profile.proxyAddress.ifBlank { globalProxyAddress }
            key(profile.id, profile.isDesktopMode, profile.usHubId, effectiveProxy, resetCounter) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { rawContext ->
                        UsRegionLock.enforceAppUsEnvironment(hub)
                        sessionManager.applyProfileProxy(effectiveProxy)

                        val wv = WebView(rawContext).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }

                        // CRITICAL: Bind isolated Profile BEFORE any URL loads
                        sessionManager.attachIsolatedProfile(wv, profile)

                        wv.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            setGeolocationEnabled(true)
                            userAgentString = if (profile.isDesktopMode) {
                                UsRegionLock.DESKTOP_US_USER_AGENT
                            } else {
                                UsRegionLock.MOBILE_US_USER_AGENT
                            }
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
                            ): Boolean {
                                val url = request.url.toString()
                                if (url.startsWith("http://") || url.startsWith("https://")) {
                                    if (request.isRedirect) {
                                        return false
                                    }
                                    return false
                                }
                                return try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    rawContext.startActivity(intent)
                                    true
                                } catch (_: Exception) {
                                    true
                                }
                            }

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                isLoading = true
                                addressBarText = url
                                visitedUrls.add(url)
                                canGoBack = view.canGoBack()
                                canGoForward = view.canGoForward()
                                view.evaluateJavascript(UsRegionLock.buildUsLockScript(hub), null)
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                super.onPageFinished(view, url)
                                isLoading = false
                                addressBarText = url
                                currentTitle = view.title ?: url
                                canGoBack = view.canGoBack()
                                canGoForward = view.canGoForward()
                                view.evaluateJavascript(UsRegionLock.buildUsLockScript(hub), null)
                                sessionManager.flushProfileCookies(profile.profileKey)
                                onNavigationChanged(profile.id, url, currentTitle)
                                if (!sessionManager.isMultiProfileSupported) {
                                    val snapshot = sessionManager.snapshotFallbackCookiesIfNeeded(
                                        view,
                                        visitedUrls + url
                                    )
                                    onSaveFallbackCookies(profile.id, snapshot)
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView,
                                detail: RenderProcessGoneDetail
                            ): Boolean {
                                resetCounter++
                                return true
                            }
                        }

                        wv.webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                isLoading = newProgress < 100
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) {
                                    currentTitle = title
                                }
                            }

                            override fun onGeolocationPermissionsShowPrompt(
                                origin: String,
                                callback: GeolocationPermissions.Callback
                            ) {
                                // Safe to invoke: JS geolocation is strictly locked to US coordinates
                                callback.invoke(origin, true, false)
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = filePathCallback
                                return try {
                                    val mimeTypes = fileChooserParams?.acceptTypes
                                        ?.filter { it.isNotBlank() }
                                        ?.toTypedArray()
                                        ?.takeIf { it.isNotEmpty() }
                                        ?: arrayOf("*/*")
                                    filePickerLauncher.launch(mimeTypes)
                                    true
                                } catch (_: Exception) {
                                    pendingFileCallback = null
                                    false
                                }
                            }
                        }

                        webViewRef = wv
                        val targetUrl = UsRegionLock.resolveNavigationUrl(profile.lastUrl)
                        wv.loadUrl(targetUrl, UsRegionLock.buildUsHeaders())
                        wv
                    },
                    onRelease = { wv ->
                        if (!sessionManager.isMultiProfileSupported) {
                            val snapshot = sessionManager.snapshotFallbackCookiesIfNeeded(wv, visitedUrls)
                            onSaveFallbackCookies(profile.id, snapshot)
                            sessionManager.resetLegacySharedStorageBeforeSwitch()
                        }
                        wv.stopLoading()
                        wv.destroy()
                        if (webViewRef == wv) {
                            webViewRef = null
                        }
                    }
                )
            }
        }
    }
}
