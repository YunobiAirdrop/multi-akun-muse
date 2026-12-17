package com.example.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.annotation.UiThread
import androidx.core.content.ContextCompat
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewOutcomeReceiver
import androidx.webkit.WebViewStartUpConfig
import androidx.webkit.WebViewStartUpResult
import androidx.webkit.WebViewStartupException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.concurrent.Executors

class ProfileSessionManager(private val appContext: Context) {

    private val _isMultiProfileSupported = MutableStateFlow(false)
    val isMultiProfileSupportedFlow: StateFlow<Boolean> = _isMultiProfileSupported.asStateFlow()

    val isMultiProfileSupported: Boolean
        get() = _isMultiProfileSupported.value ||
            safeFeatureCheck(WebViewFeature.MULTI_PROFILE)

    val isProxyOverrideSupported: Boolean
        get() = safeFeatureCheck(WebViewFeature.PROXY_OVERRIDE)

    private var proxyOverrideActive = false

    fun warmUpAsync() {
        try {
            val config = WebViewStartUpConfig.Builder(
                Executors.newSingleThreadExecutor()
            ).build()
            WebViewCompat.startUpWebView(
                appContext,
                config,
                object : WebViewOutcomeReceiver<WebViewStartUpResult, WebViewStartupException> {
                    override fun onResult(result: WebViewStartUpResult) {
                        _isMultiProfileSupported.value = safeFeatureCheck(WebViewFeature.MULTI_PROFILE)
                    }

                    override fun onError(error: WebViewStartupException) {
                        _isMultiProfileSupported.value = safeFeatureCheck(WebViewFeature.MULTI_PROFILE)
                    }
                }
            )
        } catch (_: Throwable) {
            _isMultiProfileSupported.value = safeFeatureCheck(WebViewFeature.MULTI_PROFILE)
        }
    }

    private fun safeFeatureCheck(feature: String): Boolean {
        return try {
            WebViewFeature.isFeatureSupported(feature)
        } catch (_: Throwable) {
            false
        }
    }

    @UiThread
    fun attachIsolatedProfile(
        webView: WebView,
        profile: AccountProfileEntity
    ): CookieManager {
        return if (isMultiProfileSupported) {
            val store = ProfileStore.getInstance()
            val webKitProfile: Profile = store.getOrCreateProfile(profile.profileKey)
            WebViewCompat.setProfile(webView, profile.profileKey)
            val cm = webKitProfile.cookieManager
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(webView, true)
            cm
        } else {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(webView, true)
            restoreFallbackCookies(cm, profile.fallbackCookiesJson)
            cm
        }
    }

    @UiThread
    fun flushProfileCookies(profileKey: String) {
        try {
            if (isMultiProfileSupported) {
                ProfileStore.getInstance().getProfile(profileKey)?.cookieManager?.flush()
            } else {
                CookieManager.getInstance().flush()
            }
        } catch (_: Exception) {
        }
    }

    @UiThread
    fun snapshotFallbackCookiesIfNeeded(
        webView: WebView,
        urlsToCheck: List<String>
    ): String {
        if (isMultiProfileSupported) return ""
        return try {
            val cm = CookieManager.getInstance()
            cm.flush()
            val json = JSONObject()
            urlsToCheck.distinct().forEach { url ->
                if (url.startsWith("http")) {
                    val cookie = cm.getCookie(url)
                    if (!cookie.isNullOrBlank()) {
                        json.put(url, cookie)
                    }
                }
            }
            json.toString()
        } catch (_: Exception) {
            ""
        }
    }

    @UiThread
    fun resetLegacySharedStorageBeforeSwitch() {
        if (isMultiProfileSupported) return
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {
        }
    }

    private fun restoreFallbackCookies(cm: CookieManager, cookiesJson: String) {
        if (cookiesJson.isBlank()) return
        try {
            val json = JSONObject(cookiesJson)
            val keys = json.keys()
            while (keys.hasNext()) {
                val url = keys.next()
                val cookieHeader = json.optString(url)
                cookieHeader.split(";").forEach { singleCookie ->
                    val trimmed = singleCookie.trim()
                    if (trimmed.isNotEmpty()) {
                        cm.setCookie(url, trimmed)
                    }
                }
            }
            cm.flush()
        } catch (_: Exception) {
        }
    }

    @UiThread
    fun applyProfileProxy(proxyAddress: String) {
        if (!isProxyOverrideSupported) return
        val executor = ContextCompat.getMainExecutor(appContext)
        val trimmed = proxyAddress.trim()
        if (trimmed.isEmpty()) {
            if (proxyOverrideActive) {
                proxyOverrideActive = false
                ProxyController.getInstance().clearProxyOverride(executor) {}
            }
        } else {
            try {
                val config = ProxyConfig.Builder()
                    .addProxyRule(trimmed)
                    .build()
                ProxyController.getInstance().setProxyOverride(config, executor) {}
                proxyOverrideActive = true
            } catch (_: Exception) {
                if (proxyOverrideActive) {
                    proxyOverrideActive = false
                    ProxyController.getInstance().clearProxyOverride(executor) {}
                }
            }
        }
    }

    @UiThread
    fun clearProfileSessionData(profileKey: String) {
        try {
            if (isMultiProfileSupported) {
                val store = ProfileStore.getInstance()
                val profile = store.getProfile(profileKey) ?: return
                profile.cookieManager.removeAllCookies {
                    profile.cookieManager.flush()
                }
                profile.webStorage.deleteAllData()
            } else {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
        } catch (_: Exception) {
        }
    }

    @UiThread
    fun deleteProfileStorage(profileKey: String) {
        try {
            if (isMultiProfileSupported) {
                ProfileStore.getInstance().deleteProfile(profileKey)
            }
        } catch (_: Exception) {
        }
    }
}
