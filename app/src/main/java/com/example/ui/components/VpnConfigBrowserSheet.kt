package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.view.ViewGroup
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldSession
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UsCrimson
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultSurfaceElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

data class FreeVpnProvider(
    val id: String,
    val label: String,
    val url: String,
    val hostSuffix: String,
    val hint: String
)

val FREE_WIREGUARD_PROVIDERS: List<FreeVpnProvider> = listOf(
    FreeVpnProvider(
        id = "vpnbook",
        label = "VPNBook",
        url = "https://www.vpnbook.com/id/freevpn/wireguard-vpn",
        hostSuffix = "vpnbook.com",
        hint = "Tanpa daftar • Pilih server US → Centang setuju → Generate → Download .conf"
    ),
    FreeVpnProvider(
        id = "vpnjantit",
        label = "VPN Jantit",
        url = "https://www.vpnjantit.com/free-wireguard",
        hostSuffix = "vpnjantit.com",
        hint = "Server US (NY/Miami/Dallas/Seattle) • Aktif 6–7 hari → Create → Download .conf"
    ),
    FreeVpnProvider(
        id = "sshocean",
        label = "sshOcean",
        url = "https://sshocean.com/wireguard",
        hostSuffix = "sshocean.com",
        hint = "Pilih server USA (7 hari) → Buat akun → Download .conf"
    ),
    FreeVpnProvider(
        id = "sshstores",
        label = "SSH Stores",
        url = "https://sshstores.net/wireguard",
        hostSuffix = "sshstores.net",
        hint = "Pilih server United States (7 hari) → Buat → Download .conf"
    ),
    FreeVpnProvider(
        id = "greenssh",
        label = "GreenSSH",
        url = "https://greenssh.net/wireguard",
        hostSuffix = "greenssh.net",
        hint = "Pilih server US (3–7 hari) → Create → Download .conf"
    ),
    FreeVpnProvider(
        id = "globalssh",
        label = "GlobalSSH",
        url = "https://globalssh.net/wireguard",
        hostSuffix = "globalssh.net",
        hint = "Pilih lokasi USA (3 hari) → Create → Download .conf"
    )
)

private class VpnProviderJsBridge(
    private val onConfigCandidate: (String) -> Unit
) {
    @JavascriptInterface
    fun deliverConfigText(raw: String?) {
        val text = raw?.trim().orEmpty()
        if (text.isNotEmpty()) {
            onConfigCandidate(text)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpnConfigBrowserSheet(
    onConfigImported: (providerLabel: String, rawConfig: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedProvider by remember { mutableStateOf(FREE_WIREGUARD_PROVIDERS.first()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var importedOnce by remember { mutableStateOf(false) }

    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    val handleCandidateConfig: (String, String) -> Unit = { raw, source ->
        val cleaned = raw.trim()
        if (looksLikeWireGuardConfig(cleaned)) {
            if (!importedOnce) {
                importedOnce = true
                errorMessage = null
                infoMessage = "Config WireGuard terdeteksi dari $source! Menyimpan ke Multi Akun…"
                onConfigImported("${selectedProvider.label} US", cleaned)
            }
        } else {
            errorMessage = "Belum ditemukan config WireGuard valid ([Interface] & [Peer]). Pastikan Anda sudah memilih server US lalu membuat/mengunduh config."
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.removeJavascriptInterface("USVaultVpnBridge")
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
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, tint = EmeraldSession)
                    Column {
                        Text(
                            text = "Provider WireGuard US Gratis (${FREE_WIREGUARD_PROVIDERS.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Aktif: ${selectedProvider.label} • Auto-tangkap unduhan .conf",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSession
                        )
                    }
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat ulang halaman", tint = CobaltBright)
                }
            }

            // Provider switcher chips (VPNBook + 5 backups)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FREE_WIREGUARD_PROVIDERS.forEach { provider ->
                    FilterChip(
                        selected = selectedProvider.id == provider.id,
                        onClick = {
                            if (selectedProvider.id != provider.id) {
                                selectedProvider = provider
                                errorMessage = null
                                infoMessage = null
                                isLoading = true
                                webViewRef?.loadUrl(provider.url)
                            }
                        },
                        label = { Text(provider.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldSession.copy(alpha = 0.22f),
                            selectedLabelColor = EmeraldSession
                        ),
                        modifier = Modifier.testTag("vpn_provider_chip_${provider.id}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CobaltPrimary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = selectedProvider.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(10.dp)
                )
            }

            AnimatedVisibility(visible = !infoMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldSession.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EmeraldSession),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = infoMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSession,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val wv = webViewRef ?: return@Button
                        errorMessage = null
                        wv.evaluateJavascript(BUILD_EXTRACT_CONFIG_SCRIPT) { raw ->
                            val decoded = decodeJsString(raw)
                            handleCandidateConfig(decoded, "halaman ${selectedProvider.label}")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSession, contentColor = Color.Black),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vpnbook_grab_page_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ambil dari Halaman", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        errorMessage = null
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        handleCandidateConfig(clip, "Copy/Clipboard")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vpnbook_grab_clipboard_button")
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dari Salinan")
                }
            }

            AnimatedVisibility(visible = isLoading) {
                LinearProgressIndicator(
                    color = CobaltBright,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true

                            addJavascriptInterface(
                                VpnProviderJsBridge { text ->
                                    post {
                                        handleCandidateConfig(text, "unduhan .conf")
                                    }
                                },
                                "USVaultVpnBridge"
                            )

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean {
                                    val host = request.url.host?.lowercase().orEmpty()
                                    val isAllowed = FREE_WIREGUARD_PROVIDERS.any { p ->
                                        host == p.hostSuffix || host.endsWith(".${p.hostSuffix}")
                                    } || host.contains("cloudflare.com") ||
                                        host.contains("google.com") ||
                                        host.contains("gstatic.com") ||
                                        host.contains("recaptcha.net")
                                    return !isAllowed
                                }

                                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                    isLoading = true
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    isLoading = false
                                }
                            }

                            setDownloadListener(
                                DownloadListener { url, userAgent, _, _, _ ->
                                    scope.launch {
                                        val downloaded = fetchConfigFromDownloadUrl(httpClient, url, userAgent, this@apply)
                                        if (downloaded != null) {
                                            handleCandidateConfig(downloaded, "unduhan otomatis")
                                        }
                                    }
                                }
                            )

                            webViewRef = this
                            loadUrl(selectedProvider.url)
                        }
                    }
                )
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tutup")
            }
        }
    }
}

internal fun looksLikeWireGuardConfig(raw: String): Boolean {
    return raw.contains("[Interface]", ignoreCase = true) &&
        raw.contains("[Peer]", ignoreCase = true) &&
        raw.contains("Endpoint", ignoreCase = true)
}

private suspend fun fetchConfigFromDownloadUrl(
    client: OkHttpClient,
    url: String,
    userAgent: String?,
    webView: WebView
): String? {
    return when {
        url.startsWith("data:", ignoreCase = true) -> {
            runCatching {
                val commaIdx = url.indexOf(',')
                if (commaIdx <= 0) return@runCatching null
                val header = url.substring(0, commaIdx)
                val body = url.substring(commaIdx + 1)
                if (header.contains(";base64", ignoreCase = true)) {
                    String(Base64.decode(body, Base64.DEFAULT), Charsets.UTF_8)
                } else {
                    URLDecoder.decode(body, "UTF-8")
                }
            }.getOrNull()
        }

        url.startsWith("blob:", ignoreCase = true) -> {
            val safeUrl = JSONObject.quote(url)
            withContext(Dispatchers.Main) {
                webView.evaluateJavascript(
                    """
                    (function(){
                      fetch($safeUrl).then(function(r){ return r.text(); }).then(function(t){
                        if (window.USVaultVpnBridge) window.USVaultVpnBridge.deliverConfigText(t);
                      }).catch(function(){});
                    })();
                    """.trimIndent(),
                    null
                )
            }
            null
        }

        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true) -> {
            withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .apply {
                            if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent)
                        }
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) resp.body?.string() else null
                    }
                }.getOrNull()
            }
        }

        else -> null
    }
}

private fun decodeJsString(raw: String?): String {
    if (raw.isNullOrBlank() || raw == "null") return ""
    return runCatching {
        org.json.JSONTokener(raw).nextValue()?.toString().orEmpty()
    }.getOrDefault(raw.trim().removeSurrounding("\""))
}

private const val BUILD_EXTRACT_CONFIG_SCRIPT = """
(function() {
  var els = document.querySelectorAll('textarea, pre, code');
  for (var i = 0; i < els.length; i++) {
    var t = (els[i].value || els[i].innerText || els[i].textContent || '').trim();
    if (t.indexOf('[Interface]') !== -1 && t.indexOf('[Peer]') !== -1 && t.indexOf('Endpoint') !== -1) {
      return t;
    }
  }
  var body = (document.body && document.body.innerText) ? document.body.innerText : '';
  var start = body.indexOf('[Interface]');
  if (start !== -1 && body.indexOf('[Peer]', start) !== -1) {
    return body.substring(start, Math.min(body.length, start + 1800)).trim();
  }
  return '';
})();
"""
