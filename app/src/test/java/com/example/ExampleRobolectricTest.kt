package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountRepository
import com.example.data.AppDatabase
import com.example.data.ProfileSessionManager
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: AccountRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AccountRepository(db.accountProfileDao(), ProfileSessionManager(context))
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `us lock enforces US locale and US-only hubs`() {
        assertEquals("USVault", context.getString(R.string.app_name))
        UsRegionLock.enforceAppUsEnvironment(UsHub.NEW_YORK)
        assertEquals(Locale.US, Locale.getDefault())
        assertEquals("America/New_York", TimeZone.getDefault().id)
        assertTrue(UsHub.entries.all { it.timeZoneId.startsWith("America/") })
        assertTrue(
            UsRegionLock.resolveNavigationUrl("facebook login")
                .startsWith("https://www.google.com/search?gl=us&hl=en&q=")
        )
    }

    @Test
    fun `repository supports 5000 isolated accounts and enforces 5000 limit`() = runTest {
        val batchResult = repository.batchCreateAccounts(
            count = 5000,
            prefix = "FB US",
            platformTag = "Facebook",
            startUrl = "https://m.facebook.com",
            usHub = UsHub.NEW_YORK
        )
        assertTrue(batchResult.isSuccess)
        assertEquals(5000, batchResult.getOrNull())

        val overflowResult = repository.createAccount(
            name = "Account 5001",
            platformTag = "Facebook",
            usernameHint = "",
            startUrl = "https://m.facebook.com",
            usHub = UsHub.NEW_YORK
        )
        assertTrue(overflowResult.isFailure)
    }

    @Test
    fun `muse ai preset and wireguard config parser work`() {
        val musePreset = com.example.data.PlatformPresets.forTag("Muse AI")
        assertEquals("https://muse.ai", musePreset.defaultUrl)
        val metaPreset = com.example.data.PlatformPresets.forTag("Meta AI")
        assertEquals("https://www.meta.ai", metaPreset.defaultUrl)

        val vpnManager = com.example.vpn.WireGuardVpnManager(context)
        val sampleConf = """
            [Interface]
            PrivateKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=
            Address = 10.0.0.2/32
            DNS = 1.1.1.1

            [Peer]
            PublicKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=
            Endpoint = 198.51.100.10:51820
            AllowedIPs = 0.0.0.0/0
        """.trimIndent()
        val parsed = vpnManager.parseAndValidateConfig(sampleConf)
        assertTrue(parsed.isSuccess)
        assertEquals("198.51.100.10:51820", parsed.getOrNull()?.endpointHost)

        val invalid = vpnManager.parseAndValidateConfig("not a valid wireguard config")
        assertTrue(invalid.isFailure)
    }
}
