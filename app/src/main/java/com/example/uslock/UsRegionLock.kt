package com.example.uslock

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import java.util.TimeZone

enum class UsHub(
    val id: String,
    val city: String,
    val stateCode: String,
    val timeZoneId: String,
    val utcLabel: String,
    val utcOffsetMinutes: Int,
    val latitude: Double,
    val longitude: Double
) {
    NEW_YORK(
        id = "NEW_YORK",
        city = "New York",
        stateCode = "NY",
        timeZoneId = "America/New_York",
        utcLabel = "EST (UTC-5)",
        utcOffsetMinutes = 300,
        latitude = 40.7128,
        longitude = -74.0060
    ),
    LOS_ANGELES(
        id = "LOS_ANGELES",
        city = "Los Angeles",
        stateCode = "CA",
        timeZoneId = "America/Los_Angeles",
        utcLabel = "PST (UTC-8)",
        utcOffsetMinutes = 480,
        latitude = 34.0522,
        longitude = -118.2437
    ),
    CHICAGO(
        id = "CHICAGO",
        city = "Chicago",
        stateCode = "IL",
        timeZoneId = "America/Chicago",
        utcLabel = "CST (UTC-6)",
        utcOffsetMinutes = 360,
        latitude = 41.8781,
        longitude = -87.6298
    ),
    MIAMI(
        id = "MIAMI",
        city = "Miami",
        stateCode = "FL",
        timeZoneId = "America/New_York",
        utcLabel = "EST (UTC-5)",
        utcOffsetMinutes = 300,
        latitude = 25.7617,
        longitude = -80.1918
    ),
    DALLAS(
        id = "DALLAS",
        city = "Dallas",
        stateCode = "TX",
        timeZoneId = "America/Chicago",
        utcLabel = "CST (UTC-6)",
        utcOffsetMinutes = 360,
        latitude = 32.7767,
        longitude = -96.7970
    );

    val displayName: String get() = "$city, $stateCode (USA)"

    companion object {
        fun fromId(id: String?): UsHub =
            entries.firstOrNull { it.id == id } ?: NEW_YORK
    }
}

object UsRegionLock {
    const val LOCKED_COUNTRY_CODE = "US"
    const val LOCKED_COUNTRY_NAME = "United States Only"
    const val LOCKED_ACCEPT_LANGUAGE = "en-US,en;q=0.9"
    const val DEFAULT_HOME_URL = "https://m.facebook.com"
    const val US_SEARCH_ENGINE_PREFIX = "https://www.google.com/search?gl=us&hl=en&q="

    const val MOBILE_US_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val DESKTOP_US_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun enforceAppUsEnvironment(hub: UsHub = UsHub.NEW_YORK) {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone(hub.timeZoneId))
    }

    fun wrapUsLocaleContext(base: Context): Context {
        Locale.setDefault(Locale.US)
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.US)
        return base.createConfigurationContext(config)
    }

    fun buildUsHeaders(): Map<String, String> = mapOf(
        "Accept-Language" to LOCKED_ACCEPT_LANGUAGE
    )

    fun buildUsLockScript(hub: UsHub): String {
        return """
            (function() {
                if (window.__usVaultLocked === "${hub.id}") return;
                window.__usVaultLocked = "${hub.id}";
                try {
                    Object.defineProperty(navigator, 'language', {
                        get: function() { return 'en-US'; },
                        configurable: true
                    });
                    Object.defineProperty(navigator, 'languages', {
                        get: function() { return ['en-US', 'en']; },
                        configurable: true
                    });
                } catch (e) {}

                try {
                    var origResolved = Intl.DateTimeFormat.prototype.resolvedOptions;
                    Intl.DateTimeFormat.prototype.resolvedOptions = function() {
                        var opts = origResolved.apply(this, arguments);
                        opts.timeZone = '${hub.timeZoneId}';
                        if (!opts.locale || opts.locale.indexOf('en') !== 0) {
                            opts.locale = 'en-US';
                        }
                        return opts;
                    };
                    Date.prototype.getTimezoneOffset = function() {
                        return ${hub.utcOffsetMinutes};
                    };
                } catch (e) {}

                try {
                    var usCoords = {
                        latitude: ${hub.latitude},
                        longitude: ${hub.longitude},
                        accuracy: 18,
                        altitude: null,
                        altitudeAccuracy: null,
                        heading: null,
                        speed: null
                    };
                    if (navigator.geolocation) {
                        navigator.geolocation.getCurrentPosition = function(success, error, options) {
                            if (typeof success === 'function') {
                                success({
                                    coords: usCoords,
                                    timestamp: Date.now()
                                });
                            }
                        };
                        navigator.geolocation.watchPosition = function(success, error, options) {
                            if (typeof success === 'function') {
                                success({
                                    coords: usCoords,
                                    timestamp: Date.now()
                                });
                            }
                            return 1;
                        };
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    fun resolveNavigationUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return DEFAULT_HOME_URL
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val looksLikeDomain = !trimmed.contains(" ") && trimmed.contains(".")
        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            US_SEARCH_ENGINE_PREFIX + android.net.Uri.encode(trimmed)
        }
    }
}
