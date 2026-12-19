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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        assertEquals("Multi Akun", context.getString(R.string.app_name))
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

    @Test
    fun `free tier enforces 5 account limit and device security hashing works`() = runTest {
        val freeBatch = repository.batchCreateAccounts(
            count = 10,
            prefix = "Free",
            platformTag = "Muse AI",
            startUrl = "https://muse.ai",
            usHub = UsHub.NEW_YORK,
            maxAllowedAccounts = com.example.data.PlanTier.FREE.maxAccounts
        )
        assertTrue(freeBatch.isSuccess)
        assertEquals(5, freeBatch.getOrNull())

        val overflow = repository.createAccount(
            name = "Account 6",
            platformTag = "Muse AI",
            usernameHint = "",
            startUrl = "https://muse.ai",
            usHub = UsHub.NEW_YORK,
            maxAllowedAccounts = com.example.data.PlanTier.FREE.maxAccounts
        )
        assertTrue(overflow.isFailure)

        val deviceHash = com.example.data.DeviceSecurityUtil.getDeviceHash(context)
        assertEquals(64, deviceHash.length)
        assertTrue(deviceHash.matches(Regex("^[a-f0-9]{64}$")))

        val salt = com.example.data.DeviceSecurityUtil.generateSalt()
        val hash = com.example.data.DeviceSecurityUtil.sha256WithSalt(salt, "adminPass123")
        assertTrue(
            com.example.data.DeviceSecurityUtil.constantTimeEquals(
                hash,
                com.example.data.DeviceSecurityUtil.sha256WithSalt(salt, "adminPass123")
            )
        )
        assertTrue(com.example.data.DeviceSecurityUtil.isValidUsername("yunobi_admin"))
    }

    @Test
    fun `command center dao orders agents by priority and bridge parses dom snapshots`() = runTest {
        val dao = db.commandCenterDao()
        dao.insertAgents(
            listOf(
                com.example.data.AgentProfileEntity(
                    name = "Muse2",
                    roleBadge = "writer",
                    customTaskInstruction = "Tulis draf akhir saja",
                    priorityOrder = 2,
                    strictMentionOnly = true
                ),
                com.example.data.AgentProfileEntity(
                    name = "Muse1",
                    roleBadge = "riset",
                    customTaskInstruction = "Riset poin utama saja",
                    priorityOrder = 1,
                    strictMentionOnly = false
                )
            )
        )
        val ordered = dao.getAgentsOnce()
        assertEquals(listOf("Muse1", "Muse2"), ordered.map { it.name })
        assertEquals("Riset poin utama saja", ordered.first().customTaskInstruction)

        val chatReady = com.example.browser.MuseAutomationBridge.parseDomSnapshot(
            """{"stage":"CHAT_READY","url":"https://muse.ai/chat","vmId":"86c1f742-1111-4444-8888-abcdef123456","weeklyPercent":26,"snippet":"Used 26% Weekly"}"""
        )
        assertEquals(com.example.browser.MuseDomStage.CHAT_READY, chatReady.stage)
        assertEquals("86c1f742-1111-4444-8888-abcdef123456", chatReady.vmId)
        assertEquals(26, chatReady.weeklyPercent)

        val captcha = com.example.browser.MuseAutomationBridge.parseDomSnapshot(
            """{"stage":"HUMAN_CHECK_NEEDED","url":"https://muse.ai","vmId":"","weeklyPercent":-1,"snippet":"verify you are human"}"""
        )
        assertEquals(com.example.browser.MuseDomStage.HUMAN_CHECK_NEEDED, captcha.stage)

        val landing = com.example.browser.MuseAutomationBridge.parseDomSnapshot(
            "\"{\\\"stage\\\":\\\"LANDING_CHOICE\\\",\\\"url\\\":\\\"https://muse.ai/?aymh_complete=1\\\",\\\"vmId\\\":\\\"\\\",\\\"weeklyPercent\\\":-1,\\\"errorText\\\":\\\"\\\",\\\"profileFillState\\\":\\\"\\\",\\\"snippet\\\":\\\"Create new account\\\"}\""
        )
        assertEquals(com.example.browser.MuseDomStage.LANDING_CHOICE, landing.stage)
        assertEquals("https://muse.ai/?aymh_complete=1", landing.url)

        val profileNeedDob = com.example.browser.MuseAutomationBridge.parseDomSnapshot(
            """{"stage":"PROFILE_STEP","url":"https://muse.ai/?aymh_complete=1","vmId":"","weeklyPercent":-1,"errorText":"","profileFillState":"NEED_DOB_MANUAL","snippet":"Finish creating your account"}"""
        )
        assertEquals(com.example.browser.MuseDomStage.PROFILE_STEP, profileNeedDob.stage)
        assertEquals("NEED_DOB_MANUAL", profileNeedDob.profileFillState)

        val otpErr = com.example.browser.MuseAutomationBridge.parseDomSnapshot(
            """{"stage":"OTP_STEP","url":"https://muse.ai/?aymh_complete=1","vmId":"","weeklyPercent":-1,"errorText":"Invalid code. Please try again.","profileFillState":"","snippet":"Enter your code to sign up"}"""
        )
        assertEquals(com.example.browser.MuseDomStage.OTP_STEP, otpErr.stage)
        assertEquals("Invalid code. Please try again.", otpErr.errorText)

        assertNotNull(com.example.vpn.NetworkIpTelemetry.parseProxy("socks5://1.2.3.4:1080"))
        assertNotNull(com.example.vpn.NetworkIpTelemetry.parseProxy("1.2.3.4:8080"))
        assertNull(com.example.vpn.NetworkIpTelemetry.parseProxy("invalid-proxy-without-port"))

        val ipinfo = com.example.vpn.NetworkIpTelemetry.parseProviderResponse(
            "ipinfo.io",
            """{"ip":"104.28.1.1","city":"New York","country":"US","org":"AS13335 Cloudflare"}"""
        )
        assertNotNull(ipinfo)
        assertEquals("US", ipinfo!!.countryCode)
        assertEquals("New York", ipinfo.city)

        val freeIp = com.example.vpn.NetworkIpTelemetry.parseProviderResponse(
            "freeipapi.com",
            """{"ipAddress":"182.1.2.3","cityName":"Jakarta","countryName":"Indonesia","countryCode":"ID"}"""
        )
        assertNotNull(freeIp)
        assertEquals("ID", freeIp!!.countryCode)
    }

    @Test
    fun tempMail_extractsOtpStripsHtmlAndParsesHydra() {
        val domains = com.example.tempmail.TempMailApiClient.parseDomainsJson(
            """{"hydra:member":[{"domain":"indigomail.net","isActive":true,"isPrivate":false},{"domain":"closed.net","isActive":false,"isPrivate":false}]}"""
        )
        assertEquals(listOf("indigomail.net"), domains)

        val msgs = com.example.tempmail.TempMailApiClient.parseMessagesListJson(
            """{"hydra:member":[{"id":"m1","from":{"name":"Meta","address":"no-reply@meta.com"},"subject":"482913 is your verification code","intro":"Enter 482913 to finish signing up in 2026.","seen":false,"createdAt":"2026-12-18T10:00:00+00:00"}]}"""
        )
        assertEquals(1, msgs.size)
        assertEquals("482913", msgs[0].detectedOtp)

        val detail = com.example.tempmail.TempMailApiClient.parseMessageDetailJson(
            """{"id":"m2","from":{"name":"Muse AI","address":"auth@muse.ai"},"subject":"Confirm your email","text":"","html":["<div>Your code is <b>739204</b>.<script>alert(1)</script></div>"]}"""
        )
        assertEquals("739204", detail.detectedOtp)
        assertEquals("Your code is 739204 .", detail.textBody.replace("  ", " "))
        assertEquals(false, detail.textBody.contains("alert(1)"))

        assertEquals(
            "654321",
            com.example.tempmail.TempMailApiClient.extractOtpCode(
                "Welcome 2026",
                "Use security code: 654321 to verify your account."
            )
        )
    }
}
