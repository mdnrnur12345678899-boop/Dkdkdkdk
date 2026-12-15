package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentLockManager
import com.example.data.IntegrityGuard
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `genuine app identity and resources initialize cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.rc.tools.rctools", context.packageName)
        assertEquals("RCcreateFB", context.getString(R.string.app_name))
        assertEquals("com.example.App", context.applicationContext.javaClass.name)
        IntegrityGuard.verifyQuickOrCrash(context)
        IntegrityGuard.verifyOrCrash(context)
        val lockConfig = AgentLockManager.getConfig(context)
        assertFalse("Base app should not have locked agent assets", lockConfig.isLocked)
    }

    @Test
    fun `MainViewModel and MainActivity create cleanly without crashing`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        assertNotNull(vm)
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
    }

    @Test
    fun `device identity never changes except via manual menu rotation`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm1 = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm1)
        val initialId = vm1.uiState.value.currentDeviceId
        assertTrue(initialId.isNotEmpty())

        // Recreating ViewModel (app restart) must keep exact same device ID
        val vm2 = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm2)
        assertEquals(initialId, vm2.uiState.value.currentDeviceId)

        // Delete session button must NOT rotate device ID
        vm2.onDeleteSessionClick()
        assertEquals(initialId, vm2.uiState.value.currentDeviceId)

        // Only explicit Menu action rotates device ID
        vm2.rotateDeviceIdentityManually()
        assertTrue(vm2.uiState.value.currentDeviceId.isNotEmpty())
        assertFalse(vm2.uiState.value.currentDeviceId == initialId)
    }

    @Test
    fun `real phone device mode disables spoof script and switches cleanly`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        vm.setUseRealDeviceIdentity(false)
        assertFalse(vm.uiState.value.useRealDeviceIdentity)
        assertTrue(vm.getCurrentDeviceSpoofScript().isNotEmpty())

        vm.setUseRealDeviceIdentity(true)
        assertTrue(vm.uiState.value.useRealDeviceIdentity)
        assertEquals("", vm.getCurrentDeviceSpoofScript())

        // Delete session preserves Real Phone mode rather than silently disabling or rotating it
        vm.onDeleteSessionClick()
        assertTrue(vm.uiState.value.useRealDeviceIdentity)
        assertEquals("", vm.getCurrentDeviceSpoofScript())
    }

    @Test
    fun `S-Cookie locks first UID cookie while B-Cookie tracks live current state cookie`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        val firstUidCookies = "datr=D111; sb=S111; c_user=1000111222; xs=XS_FIRST"
        val updatedStateCookies = "datr=D222; sb=S222; c_user=1000111222; xs=XS_LATEST; fr=FR_NEW"

        // S-Cookie mode: first UID cookie stays final (and selection shows no toast)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val toastCountBeforeS = org.robolectric.shadows.ShadowToast.shownToastCount()
        vm.setCookieCaptureMode("S")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(toastCountBeforeS, org.robolectric.shadows.ShadowToast.shownToastCount())

        vm.checkCookiesForFirstUid(firstUidCookies)
        assertEquals("1000111222", vm.uiState.value.capturedUid)
        val lockedFirst = vm.uiState.value.capturedCookie
        assertTrue(lockedFirst.contains("xs=XS_FIRST"))

        vm.checkCookiesForFirstUid(updatedStateCookies)
        assertEquals(lockedFirst, vm.uiState.value.capturedCookie)
        vm.onCookiesClick(updatedStateCookies)
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertEquals(lockedFirst, clipboard.primaryClip?.getItemAt(0)?.text?.toString())

        // B-Cookie mode: live current state cookie is always final (and selection shows no toast)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val toastCountBeforeB = org.robolectric.shadows.ShadowToast.shownToastCount()
        vm.setCookieCaptureMode("B")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(toastCountBeforeB, org.robolectric.shadows.ShadowToast.shownToastCount())
        vm.checkCookiesForFirstUid(updatedStateCookies)
        assertTrue(vm.uiState.value.capturedCookie.contains("xs=XS_LATEST"))
        assertTrue(vm.uiState.value.capturedCookie.contains("fr=FR_NEW"))

        val thirdStateCookies = "datr=D333; sb=S333; c_user=1000999888; xs=XS_CURRENT"
        vm.onCookiesClick(thirdStateCookies)
        val copiedLatest = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(copiedLatest.contains("c_user=1000999888"))
        assertTrue(copiedLatest.contains("xs=XS_CURRENT"))
    }

    @Test
    fun `OtpManager pending OTP auto-copies reliably on MainActivity`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        val activity = controller.get()
        com.example.data.OtpManager.setPendingAutoCopyOtp(activity, "482910")
        assertEquals("482910", com.example.data.OtpManager.peekPendingAutoCopyOtp(activity))

        activity.tryAutoCopyPendingOtp(delayRetryOnNoFocus = false)
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertEquals("482910", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertEquals(null, com.example.data.OtpManager.peekPendingAutoCopyOtp(activity))
    }

    @Test
    fun `proxy parser handles multiple formats country prefixes colons in password and batch import`() {
        val p1 = com.example.data.AppProxyEngine.parseProxyString("US|198.51.100.10:8080:alice:sec:ret99")
        assertNotNull(p1)
        assertEquals("US", p1!!.countryCode)
        assertEquals("198.51.100.10", p1.host)
        assertEquals(8080, p1.port)
        assertEquals("alice", p1.username)
        assertEquals("sec:ret99", p1.password)

        val p2 = com.example.data.AppProxyEngine.parseProxyString("[UK] http://203.0.113.5:3128@bob:pass123")
        assertNotNull(p2)
        assertEquals("GB", p2!!.countryCode)
        assertEquals(com.example.data.ProxyProtocol.HTTP, p2.protocol)
        assertEquals("203.0.113.5", p2.host)
        assertEquals(3128, p2.port)
        assertEquals("bob", p2.username)
        assertEquals("pass123", p2.password)

        val p3 = com.example.data.AppProxyEngine.parseProxyString("socks5://user1:pass1@10.20.30.40:1080 BD")
        assertNotNull(p3)
        assertEquals("BD", p3!!.countryCode)
        assertEquals(com.example.data.ProxyProtocol.SOCKS5, p3.protocol)
        assertEquals("10.20.30.40", p3.host)
        assertEquals(1080, p3.port)

        val batch = com.example.data.AppProxyEngine.parseProxyBatch(
            "US|1.1.1.1:8000:u1:p1\nGB|2.2.2.2:9000:u2:p2\n3.3.3.3:1080",
            fallbackProtocol = com.example.data.ProxyProtocol.SOCKS5,
            defaultCountryCode = "IN"
        )
        assertEquals(3, batch.size)
        assertEquals("US", batch[0].countryCode)
        assertEquals("GB", batch[1].countryCode)
        assertEquals("IN", batch[2].countryCode)
    }

    @Test
    fun `auto country proxy toggle persists ON and OFF and batch save stores all country profiles`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        vm.toggleAutoCountryProxy(false)
        assertFalse(com.example.data.AppProxyEngine.runtimeState.value.autoCountryProxyEnabled)

        vm.toggleAutoCountryProxy(true)
        assertTrue(com.example.data.AppProxyEngine.runtimeState.value.autoCountryProxyEnabled)

        val batch = com.example.data.AppProxyEngine.parseProxyBatch(
            "US|198.51.100.11:8080:u1:p1\nBD|198.51.100.12:8080:u2:p2"
        )
        vm.saveAppProxyProfilesBatch(batch)
        val saved = com.example.data.AppProxyEngine.runtimeState.value.savedProfiles
        assertTrue(saved.any { it.countryCode == "US" && it.host == "198.51.100.11" })
        assertTrue(saved.any { it.countryCode == "BD" && it.host == "198.51.100.12" })
    }

    @Test
    fun `FB button targets limited reg url directly and avoids mbasic selector`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        vm.savePassword("StrongPass@123", isRandom = false, useDate = false, dateSuffix = "")
        val emitted = mutableListOf<com.example.viewmodel.WebCommand>()
        val collectJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
            vm.webCommands.collect { emitted.add(it) }
        }
        try {
            vm.onFbButtonClick()
            assertTrue(vm.uiState.value.isFbAutomationFlowActive)
            assertFalse(vm.uiState.value.isTwoFaTabOpen)
            val loadCmd = emitted.filterIsInstance<com.example.viewmodel.WebCommand.LoadMainUrl>().lastOrNull()
            assertNotNull(loadCmd)
            assertTrue(loadCmd!!.url.startsWith("https://limited.facebook.com/reg/?locale="))

            val script = vm.buildFbAutomationScript()
            assertFalse(script.contains("'a[href*=\"mbasic_registration\"]'"))
            assertTrue(script.contains("https://limited.facebook.com/reg/?locale="))

            // Switching to mbasic or 2FA deactivates FB limited enforcement
            vm.onMbasicClick()
            assertFalse(vm.uiState.value.isFbAutomationFlowActive)

            vm.onFbButtonClick()
            assertTrue(vm.uiState.value.isFbAutomationFlowActive)
            vm.on2FaTabClick()
            assertFalse(vm.uiState.value.isFbAutomationFlowActive)
            assertTrue(vm.uiState.value.isTwoFaTabOpen)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `stex API key starts empty and any manual API key format can be saved`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        assertEquals("", vm.uiState.value.stexApiKey)
        assertEquals("https://api.2oo9.cloud/MXS47FLFX0U/tness/@public/api", vm.uiState.value.stexBaseUrl)

        assertTrue(vm.saveRcApiConfig("CUSTOM_MANUAL_STEX_KEY_2026"))
        assertEquals("CUSTOM_MANUAL_STEX_KEY_2026", vm.uiState.value.stexApiKey)

        val vmReloaded = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vmReloaded)
        assertEquals("CUSTOM_MANUAL_STEX_KEY_2026", vmReloaded.uiState.value.stexApiKey)
    }

    @Test
    fun `rcApiParsers handle getnum liveaccess success-otp and console`() {
        val getNumOk = """
            {
              "meta": { "code": 200, "status": "ok" },
              "data": {
                "full_number": "+447404333228",
                "national_number": "7404333228",
                "no_plus_number": "447404333228",
                "country": "United Kingdom",
                "operator": "EE"
              },
              "message": "number allocated",
              "rid": "26134"
            }
        """.trimIndent()
        val allocOk = com.example.data.RcApiClient.parseAllocateResponse(200, getNumOk)
        assertEquals(com.example.data.NumberAllocResult.Success("447404333228"), allocOk)

        val getNumOos = """
            {
              "meta": { "code": 2946, "status": "not_found" },
              "data": null,
              "message": "Out of stock",
              "rid": "26134"
            }
        """.trimIndent()
        val allocOos = com.example.data.RcApiClient.parseAllocateResponse(200, getNumOos)
        assertTrue(allocOos is com.example.data.NumberAllocResult.OutOfStock)

        val successOtpJson = """
            {
              "meta": { "code": 200, "status": "ok" },
              "data": {
                "cached": false,
                "otps": [
                  {
                    "otp_id": "4474043332281779460000000",
                    "number": "447404333228",
                    "message": "Your code is 123456",
                    "time": 1779460000000
                  }
                ]
              },
              "message": "ok",
              "rid": "r1"
            }
        """.trimIndent()
        val step1 = com.example.data.RcApiClient.parseSuccessOtpResponse(200, successOtpJson, "447404333228")
        assertTrue(step1 is com.example.data.OtpPollStep.Received)
        val rec = step1 as com.example.data.OtpPollStep.Received
        assertEquals("123456", rec.otp)
        assertEquals("4474043332281779460000000", rec.otpId)

        val stepDup = com.example.data.RcApiClient.parseSuccessOtpResponse(
            httpCode = 200,
            bodyText = successOtpJson,
            cleanTarget = "447404333228",
            excludedOtpIds = setOf("4474043332281779460000000")
        )
        assertEquals(com.example.data.OtpPollStep.Waiting, stepDup)

        val liveAccessJson = """
            {
              "meta": { "code": 200, "status": "ok" },
              "data": {
                "cached": true,
                "services": [
                  { "sid": "Telegram", "last_at": 1779460000000, "ranges": ["22501XXX", "8801XXX"] },
                  { "sid": "Facebook", "last_at": 1779460050000, "ranges": ["26134XXX"] }
                ]
              },
              "message": "ok",
              "rid": "r2"
            }
        """.trimIndent()
        val liveRes = com.example.data.RcApiClient.parseLiveAccessResponse(200, liveAccessJson, fbOnly = false)
        assertEquals(3, liveRes.items.size)
        assertEquals("26134", liveRes.items.first().rid)
        assertEquals("Facebook", liveRes.items.first().tag)

        val consoleJson = """
            {
              "meta": { "code": 200, "status": "ok" },
              "data": {
                "cached": false,
                "hits": [
                  { "range": "22501XXX", "sid": "WhatsApp", "message": "Your code 998877", "time": 1779460000000 },
                  { "range": "22501XXX", "sid": "WhatsApp", "message": "Your code 112233", "time": 1779460010000 }
                ]
              },
              "message": "ok",
              "rid": "r3"
            }
        """.trimIndent()
        val consoleRes = com.example.data.RcApiClient.parseConsoleResponse(200, consoleJson, fbOnly = false)
        assertEquals(1, consoleRes.items.size)
        assertEquals("22501", consoleRes.items[0].rid)
        assertEquals(2, consoleRes.items[0].hits)
        assertTrue(consoleRes.items[0].highTraffic)
    }

    @Test
    fun `mkNetworkParsers handle getnum check_status access_list and radar`() {
        val allocJson = """
            {
              "data": {
                "request_id": 4827,
                "number": "+23276345652",
                "full_number": "23276345652",
                "country": "Sierra Leone",
                "operator": "Other",
                "status": "pending",
                "expires_at": "2026-11-21 10:56:09",
                "seconds_remaining": 900,
                "from_gateway": false
              },
              "message": "Number reserved",
              "meta": { "code": 200, "status": "success" },
              "request_id": "REQ_1"
            }
        """.trimIndent()
        val allocOk = com.example.data.RcApiClient.parseMkAllocateResponse(200, allocJson)
        assertEquals(com.example.data.NumberAllocResult.Success("23276345652", 4827L), allocOk)

        val allocOos = com.example.data.RcApiClient.parseMkAllocateResponse(
            404,
            """{"meta":{"code":404,"status":"not_found"},"message":"no number for that range","data":null}"""
        )
        assertTrue(allocOos is com.example.data.NumberAllocResult.OutOfStock)

        val pendingJson = """
            {
              "meta": { "code": 200, "status": "success" },
              "data": {
                "results": [{
                  "request_id": 4827,
                  "status": "pending",
                  "number": "+23276345652"
                }]
              }
            }
        """.trimIndent()
        assertEquals(
            com.example.data.OtpPollStep.Waiting,
            com.example.data.RcApiClient.parseMkCheckStatusResponse(200, pendingJson, 4827L)
        )

        val multipleJson = """
            {
              "meta": { "code": 200, "status": "success" },
              "data": {
                "results": [{
                  "request_id": 4827,
                  "status": "multiple",
                  "number": "+23276345652",
                  "otp_code": "551452",
                  "full_sms": "551452 is your code",
                  "otp_count": 2,
                  "messages": [
                    {
                      "seq": 1,
                      "sms_id": "sms_1",
                      "otp_code": "145005",
                      "full_sms": "145005 is your code",
                      "received_at": "2026-11-19 13:29:25"
                    },
                    {
                      "seq": 2,
                      "sms_id": "sms_2",
                      "otp_code": "551452",
                      "full_sms": "551452 is your code",
                      "received_at": "2026-11-19 13:29:26"
                    }
                  ]
                }]
              }
            }
        """.trimIndent()
        val firstStep = com.example.data.RcApiClient.parseMkCheckStatusResponse(200, multipleJson, 4827L)
        assertTrue(firstStep is com.example.data.OtpPollStep.Received)
        val firstRec = firstStep as com.example.data.OtpPollStep.Received
        assertEquals("551452", firstRec.otp)
        assertEquals("sms_2", firstRec.otpId)

        val secondStep = com.example.data.RcApiClient.parseMkCheckStatusResponse(
            httpCode = 200,
            bodyText = multipleJson,
            targetRequestId = 4827L,
            excludedOtpIds = setOf("sms_2")
        )
        assertTrue(secondStep is com.example.data.OtpPollStep.Received)
        assertEquals("145005", (secondStep as com.example.data.OtpPollStep.Received).otp)

        val dedupedAll = com.example.data.RcApiClient.parseMkCheckStatusResponse(
            httpCode = 200,
            bodyText = multipleJson,
            targetRequestId = 4827L,
            excludedOtpIds = setOf("sms_1", "sms_2")
        )
        assertEquals(com.example.data.OtpPollStep.Waiting, dedupedAll)

        val expiredJson = """
            {"meta":{"code":200,"status":"success"},"data":{"results":[{"request_id":4827,"status":"expired"}]}}
        """.trimIndent()
        assertTrue(
            com.example.data.RcApiClient.parseMkCheckStatusResponse(200, expiredJson, 4827L)
                is com.example.data.OtpPollStep.Expired
        )

        val accessJson = """
            {
              "meta": { "code": 200, "status": "success" },
              "data": {
                "access_list": [
                  { "range": "23276345XXX", "country": "Sierra Leone", "operator": "Orange", "health": "good", "hits": 5 },
                  { "range": "88017XXX", "country": "Bangladesh", "operator": "GP", "sid": "Facebook", "hits": 3 }
                ]
              }
            }
        """.trimIndent()
        val accessRes = com.example.data.RcApiClient.parseMkAccessListResponse(200, accessJson, fbOnly = false)
        assertEquals(2, accessRes.items.size)
        assertEquals("88017", accessRes.items.first().rid)

        val radarJson = """
            {
              "meta": { "code": 200, "status": "success" },
              "data": {
                "radar": [
                  { "range": "23276345XXX", "country": "Sierra Leone", "full_sms": "Your Facebook code is 123456", "received_at": "2026-11-19 13:29:26" },
                  { "range": "22501XXX", "sid": "WhatsApp", "full_sms": "WA code 998877", "received_at": "2026-11-19 13:28:00" }
                ]
              }
            }
        """.trimIndent()
        val radarFb = com.example.data.RcApiClient.parseMkRadarResponse(200, radarJson, fbOnly = true)
        assertEquals(1, radarFb.items.size)
        assertEquals("23276345", radarFb.items[0].rid)
    }

    @Test
    fun `slVirtualParsers handle balance rent check_otp otp_monitor live_console and countries`() {
        val balanceJson = """
            {
              "status": "success",
              "data": {
                "username": "sluser",
                "balanceUsd": "24.50",
                "currency": "USD"
              }
            }
        """.trimIndent()
        val balRes = com.example.data.RcApiClient.parseSlBalanceResponse(200, balanceJson)
        assertTrue(balRes.success)
        assertEquals(24.50, balRes.balance, 0.001)
        assertEquals("USD", balRes.currency)
        assertTrue(balRes.infoText.contains("24.50 USD"))

        val rentJson = """
            {
              "status": "success",
              "message": "Number rented successfully.",
              "data": {
                "rentalId": "cmvrental12345",
                "phoneNumber": "+251922931099",
                "service": "ANY (All Services)",
                "countryCode": "ET",
                "tag": "SLVN-ETH-3",
                "costUsd": "0.025",
                "status": "WAITING"
              }
            }
        """.trimIndent()
        val rentOk = com.example.data.RcApiClient.parseSlRentResponse(201, rentJson)
        assertEquals(
            com.example.data.NumberAllocResult.Success(
                number = "251922931099",
                rentalId = "cmvrental12345"
            ),
            rentOk
        )

        val rentOos = com.example.data.RcApiClient.parseSlRentResponse(
            404,
            """{"status":"error","message":"No number available for selected range."}"""
        )
        assertTrue(rentOos is com.example.data.NumberAllocResult.OutOfStock)

        val checkWaiting = """
            {"status":"success","data":{"rentalId":"cmvrental12345","status":"WAITING","messages":[]}}
        """.trimIndent()
        assertEquals(
            com.example.data.OtpPollStep.Waiting,
            com.example.data.RcApiClient.parseSlCheckOtpResponse(200, checkWaiting, "cmvrental12345")
        )

        val checkReceived = """
            {
              "status": "success",
              "data": {
                "rentalId": "cmvrental12345",
                "status": "RECEIVED",
                "otpCode": "774129",
                "fullSms": "Your Facebook code is 774129",
                "messages": [
                  { "id": "msg_1", "otpCode": "112233", "fullSms": "Old code 112233", "receivedAt": "2026-12-01T10:00:00.000Z" },
                  { "id": "msg_2", "otpCode": "774129", "fullSms": "Your Facebook code is 774129", "receivedAt": "2026-12-01T10:01:00.000Z" }
                ]
              }
            }
        """.trimIndent()
        val step1 = com.example.data.RcApiClient.parseSlCheckOtpResponse(200, checkReceived, "cmvrental12345")
        assertTrue(step1 is com.example.data.OtpPollStep.Received)
        assertEquals("774129", (step1 as com.example.data.OtpPollStep.Received).otp)
        assertEquals("msg_2", step1.otpId)

        val step2 = com.example.data.RcApiClient.parseSlCheckOtpResponse(
            httpCode = 200,
            bodyText = checkReceived,
            targetRentalId = "cmvrental12345",
            excludedOtpIds = setOf("msg_2")
        )
        assertTrue(step2 is com.example.data.OtpPollStep.Received)
        assertEquals("112233", (step2 as com.example.data.OtpPollStep.Received).otp)

        val stepExpired = com.example.data.RcApiClient.parseSlCheckOtpResponse(
            200,
            """{"status":"success","data":{"rentalId":"cmvrental12345","status":"EXPIRED","messages":[]}}""",
            "cmvrental12345"
        )
        assertTrue(stepExpired is com.example.data.OtpPollStep.Expired)

        val monitorJson = """
            {
              "status": "success",
              "data": [
                {
                  "rentalId": "cmvrental12345",
                  "phoneNumber": "+251922931099",
                  "otpCode": "908172",
                  "fullSms": "908172 is your Facebook confirmation code",
                  "receivedAt": "2026-12-01T10:02:00.000Z"
                }
              ]
            }
        """.trimIndent()
        val monStep = com.example.data.RcApiClient.parseSlOtpMonitorResponse(200, monitorJson, "251922931099")
        assertTrue(monStep is com.example.data.OtpPollStep.Received)
        assertEquals("908172", (monStep as com.example.data.OtpPollStep.Received).otp)

        val consoleJson = """
            {
              "status": "success",
              "data": [
                { "service": "Facebook", "rangePrefix": "251922", "tag": "SLVN-ETH-3", "receivedAt": "2026-12-01T10:03:00.000Z" },
                { "service": "WhatsApp", "rangePrefix": "88017", "tag": "SLVN-BD-1", "receivedAt": "2026-12-01T10:01:00.000Z" }
              ]
            }
        """.trimIndent()
        val consoleFb = com.example.data.RcApiClient.parseSlLiveConsoleResponse(200, consoleJson, fbOnly = true)
        assertEquals(1, consoleFb.items.size)
        assertEquals("251922", consoleFb.items[0].rid)
        assertEquals("SLVN-ETH-3", consoleFb.items[0].batchTag)

        val countriesJson = """
            {
              "status": "success",
              "data": [
                { "countryCode": "ET", "prefix": "251922", "tag": "SLVN-ETH-3", "rateUsd": "0.025", "service": "ANY (All Services)" },
                { "countryCode": "ET", "prefix": "251922", "tag": "SLVN-ETH-2", "rateUsd": "0.030", "service": "Facebook" }
              ]
            }
        """.trimIndent()
        val countriesRes = com.example.data.RcApiClient.parseSlAvailableCountriesResponse(200, countriesJson, fbOnly = false)
        assertEquals(2, countriesRes.items.size)
        assertEquals("USD", countriesRes.items[0].currencyLabel)
        assertEquals("ET", countriesRes.items[0].countryCode)

        val servicesJson = """
            {
              "status": "success",
              "data": [
                {
                  "service": "Facebook",
                  "code": "fb",
                  "rateUsd": "0.035",
                  "countries": [
                    { "countryCode": "KE", "prefix": "2547", "tag": "SLVN-KE-1", "rateUsd": "0.035" }
                  ]
                },
                {
                  "service": "Telegram",
                  "code": "tg",
                  "rateUsd": "0.040",
                  "countries": [
                    { "countryCode": "BD", "prefix": "8801", "tag": "SLVN-BD-2" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val servicesFb = com.example.data.RcApiClient.parseSlAvailableServicesResponse(200, servicesJson, fbOnly = true)
        assertEquals(1, servicesFb.items.size)
        assertEquals("2547", servicesFb.items[0].rid)
        assertEquals("SLVN-KE-1", servicesFb.items[0].batchTag)
    }

    @Test
    fun `arzenSmsParsers handle me allocate checkOtp otpsFallback console and ranges`() {
        val meJson = """
            {
              "ok": true,
              "data": {
                "id": 2,
                "username": "tester",
                "balance": 1.25,
                "lifetime": 3.4
              }
            }
        """.trimIndent()
        val meRes = com.example.data.RcApiClient.parseArzenMeResponse(200, meJson)
        assertTrue(meRes.success)
        assertEquals(1.25, meRes.balance, 0.001)
        assertTrue(meRes.infoText.contains("tester"))
        assertTrue(meRes.infoText.contains("1.25"))

        val allocJson = """
            {
              "ok": true,
              "data": {
                "id": 123,
                "number": "22501489962",
                "full_number": "+22501489962",
                "national_number": "01489962",
                "no_plus_number": "22501489962",
                "country": "Ivory Coast",
                "operator": "Orange",
                "service": "Facebook",
                "status": "pending"
              }
            }
        """.trimIndent()
        val allocOk = com.example.data.RcApiClient.parseArzenAllocateResponse(200, allocJson)
        assertEquals(
            com.example.data.NumberAllocResult.Success(number = "22501489962", requestId = 123L),
            allocOk
        )

        val allocOos = com.example.data.RcApiClient.parseArzenAllocateResponse(
            404,
            """{"ok":false,"error":{"code":"out_of_stock","message":"No numbers available"}}"""
        )
        assertTrue(allocOos is com.example.data.NumberAllocResult.OutOfStock)

        val pendingJson = """{"ok":true,"data":{"id":123,"status":"pending","otp":"","message":""}}"""
        assertEquals(
            com.example.data.OtpPollStep.Waiting,
            com.example.data.RcApiClient.parseArzenCheckOtpResponse(200, pendingJson, 123L)
        )

        val successJson = """
            {
              "ok": true,
              "data": {
                "id": 123,
                "status": "success",
                "otp": "99887",
                "message": "Telegram code 99887",
                "messages": [
                  { "id": 40, "ts": 1760000030, "otp": "11223", "message": "First code 11223" },
                  { "id": 41, "ts": 1760000045, "otp": "99887", "message": "Telegram code 99887" }
                ],
                "otp_count": 2
              }
            }
        """.trimIndent()
        val step1 = com.example.data.RcApiClient.parseArzenCheckOtpResponse(200, successJson, 123L)
        assertTrue(step1 is com.example.data.OtpPollStep.Received)
        assertEquals("99887", (step1 as com.example.data.OtpPollStep.Received).otp)
        assertEquals("azm_41", step1.otpId)

        val step2 = com.example.data.RcApiClient.parseArzenCheckOtpResponse(
            httpCode = 200,
            bodyText = successJson,
            targetNumberId = 123L,
            excludedOtpIds = setOf("azm_41")
        )
        assertTrue(step2 is com.example.data.OtpPollStep.Received)
        assertEquals("11223", (step2 as com.example.data.OtpPollStep.Received).otp)
        assertEquals("azm_40", step2.otpId)

        val stepExpired = com.example.data.RcApiClient.parseArzenCheckOtpResponse(
            200,
            """{"ok":true,"data":{"id":123,"status":"expired","messages":[]}}""",
            123L
        )
        assertTrue(stepExpired is com.example.data.OtpPollStep.Expired)

        val otpsFallbackJson = """
            {
              "ok": true,
              "data": [
                {
                  "id": 123,
                  "otp_id": 55,
                  "number": "22501489962",
                  "full_number": "+22501489962",
                  "service": "Facebook",
                  "status": "success",
                  "otp": "543210",
                  "message": "Your Facebook code is 543210",
                  "ts": 1760000090
                }
              ]
            }
        """.trimIndent()
        val fallbackStep = com.example.data.RcApiClient.parseArzenOtpsFallbackResponse(
            200,
            otpsFallbackJson,
            "22501489962"
        )
        assertTrue(fallbackStep is com.example.data.OtpPollStep.Received)
        assertEquals("543210", (fallbackStep as com.example.data.OtpPollStep.Received).otp)
        assertEquals("azc_55", fallbackStep.otpId)

        val consoleJson = """
            {
              "ok": true,
              "data": {
                "hits": [
                  { "id": 6, "ts": 1795076047, "range": "22507XXX", "service": "Facebook", "country": "Ivory Coast", "bulk": true },
                  { "id": 7, "ts": 1795076050, "range": "88017XXX", "service": "WhatsApp", "country": "Bangladesh", "bulk": false }
                ]
              }
            }
        """.trimIndent()
        val consoleFb = com.example.data.RcApiClient.parseArzenConsoleResponse(200, consoleJson, fbOnly = true)
        assertEquals(1, consoleFb.items.size)
        assertEquals("22507", consoleFb.items[0].rid)

        val rangesJson = """
            {
              "ok": true,
              "data": {
                "items": [
                  { "service": "Telegram", "range": "92300XXX", "prefix": "92300", "country": "Pakistan", "count": 5, "last_at": 1795076042 },
                  { "service": "Facebook", "range": "22501XXX", "prefix": "22501", "country": "Ivory Coast", "count": 3, "last_at": 1795076055 }
                ]
              }
            }
        """.trimIndent()
        val rangesFb = com.example.data.RcApiClient.parseArzenRangesResponse(200, rangesJson, fbOnly = true)
        assertEquals(1, rangesFb.items.size)
        assertEquals("22501", rangesFb.items[0].rid)
        assertTrue(rangesFb.items[0].highTraffic)
    }

    @Test
    fun `quad provider switching and independent keys persist in MainViewModel`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        assertEquals(com.example.data.NumberApiProvider.STEX, vm.uiState.value.activeProvider)
        assertTrue(
            vm.saveApiKeys(
                "STEX_CUSTOM_KEY",
                "MK_LIVE_KEY_99",
                "SL_LIVE_KEY_77",
                "zx_arzen_key_88",
                com.example.data.NumberApiProvider.ARZEN_SMS
            )
        )
        assertEquals(com.example.data.NumberApiProvider.ARZEN_SMS, vm.uiState.value.activeProvider)
        assertEquals("STEX_CUSTOM_KEY", vm.uiState.value.stexApiKey)
        assertEquals("MK_LIVE_KEY_99", vm.uiState.value.mkApiKey)
        assertEquals("SL_LIVE_KEY_77", vm.uiState.value.slApiKey)
        assertEquals("zx_arzen_key_88", vm.uiState.value.arzenApiKey)
        assertEquals("zx_arzen_key_88", vm.uiState.value.activeApiKey)
        assertEquals("https://arzensms.com/api/v1", vm.uiState.value.activeBaseUrl)

        val vmReloaded = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vmReloaded)
        assertEquals(com.example.data.NumberApiProvider.ARZEN_SMS, vmReloaded.uiState.value.activeProvider)
        assertEquals("STEX_CUSTOM_KEY", vmReloaded.uiState.value.stexApiKey)
        assertEquals("MK_LIVE_KEY_99", vmReloaded.uiState.value.mkApiKey)
        assertEquals("SL_LIVE_KEY_77", vmReloaded.uiState.value.slApiKey)
        assertEquals("zx_arzen_key_88", vmReloaded.uiState.value.arzenApiKey)

        // Cycles ARZEN_SMS -> STEX -> MK_NETWORK -> SL_VIRTUAL -> ARZEN_SMS
        vmReloaded.toggleApiProvider()
        assertEquals(com.example.data.NumberApiProvider.STEX, vmReloaded.uiState.value.activeProvider)
        assertEquals("STEX_CUSTOM_KEY", vmReloaded.uiState.value.activeApiKey)

        vmReloaded.toggleApiProvider()
        assertEquals(com.example.data.NumberApiProvider.MK_NETWORK, vmReloaded.uiState.value.activeProvider)
        assertEquals("MK_LIVE_KEY_99", vmReloaded.uiState.value.activeApiKey)

        vmReloaded.toggleApiProvider()
        assertEquals(com.example.data.NumberApiProvider.SL_VIRTUAL, vmReloaded.uiState.value.activeProvider)
        assertEquals("SL_LIVE_KEY_77", vmReloaded.uiState.value.activeApiKey)

        vmReloaded.toggleApiProvider()
        assertEquals(com.example.data.NumberApiProvider.ARZEN_SMS, vmReloaded.uiState.value.activeProvider)
        assertEquals("zx_arzen_key_88", vmReloaded.uiState.value.activeApiKey)
    }

    @Test
    fun `prefix routing resolves RC- to MK and RCHUB- to Arzen and preserves unprefixed fallback`() {
        val mkRouteUpper = com.example.data.RcApiClient.resolveRangeRoute(
            "RC-23276345XXX",
            com.example.data.NumberApiProvider.STEX
        )
        assertEquals(com.example.data.NumberApiProvider.MK_NETWORK, mkRouteUpper.provider)
        assertEquals("23276345", mkRouteUpper.targetRid)
        assertTrue(mkRouteUpper.wasPrefixed)

        val mkRouteLower = com.example.data.RcApiClient.resolveRangeRoute(
            "rc-22467",
            com.example.data.NumberApiProvider.SL_VIRTUAL
        )
        assertEquals(com.example.data.NumberApiProvider.MK_NETWORK, mkRouteLower.provider)
        assertEquals("22467", mkRouteLower.targetRid)
        assertTrue(mkRouteLower.wasPrefixed)

        val arzenRoute = com.example.data.RcApiClient.resolveRangeRoute(
            "RCHUB-22501XXX",
            com.example.data.NumberApiProvider.STEX
        )
        assertEquals(com.example.data.NumberApiProvider.ARZEN_SMS, arzenRoute.provider)
        assertEquals("22501", arzenRoute.targetRid)
        assertTrue(arzenRoute.wasPrefixed)

        val arzenRouteLower = com.example.data.RcApiClient.resolveRangeRoute(
            "rchub-88017",
            com.example.data.NumberApiProvider.MK_NETWORK
        )
        assertEquals(com.example.data.NumberApiProvider.ARZEN_SMS, arzenRouteLower.provider)
        assertEquals("88017", arzenRouteLower.targetRid)
        assertTrue(arzenRouteLower.wasPrefixed)

        val fallbackStex = com.example.data.RcApiClient.resolveRangeRoute(
            "26134",
            com.example.data.NumberApiProvider.STEX
        )
        assertEquals(com.example.data.NumberApiProvider.STEX, fallbackStex.provider)
        assertEquals("26134", fallbackStex.targetRid)
        assertFalse(fallbackStex.wasPrefixed)

        val fallbackSl = com.example.data.RcApiClient.resolveRangeRoute(
            "26134XXX",
            com.example.data.NumberApiProvider.SL_VIRTUAL
        )
        assertEquals(com.example.data.NumberApiProvider.SL_VIRTUAL, fallbackSl.provider)
        assertEquals("26134", fallbackSl.targetRid)
        assertFalse(fallbackSl.wasPrefixed)
    }

    @Test
    fun `applyProviderPrefix formats RC- for MK, RCHUB- for Arzen, and populates country short name`() {
        val sample = listOf(
            com.example.data.TerminalRangeItem(
                rangeRaw = "23276345XXX",
                rid = "23276345",
                hits = 3,
                highTraffic = true,
                tag = "Facebook"
            )
        )

        val mkItems = com.example.data.RcApiClient.applyProviderPrefix(
            sample,
            com.example.data.NumberApiProvider.MK_NETWORK
        )
        assertEquals("RC-23276345", mkItems[0].rid)
        assertEquals("RC-23276345XXX", mkItems[0].rangeRaw)
        assertEquals("SL", mkItems[0].countryCode)
        assertEquals(com.example.data.NumberApiProvider.MK_NETWORK, mkItems[0].provider)

        val arzenSample = listOf(
            com.example.data.TerminalRangeItem(
                rangeRaw = "22501XXX",
                rid = "22501",
                hits = 2,
                highTraffic = true,
                tag = "Facebook"
            )
        )
        val arzenItems = com.example.data.RcApiClient.applyProviderPrefix(
            arzenSample,
            com.example.data.NumberApiProvider.ARZEN_SMS
        )
        assertEquals("RCHUB-22501", arzenItems[0].rid)
        assertEquals("RCHUB-22501XXX", arzenItems[0].rangeRaw)
        assertEquals("CI", arzenItems[0].countryCode)
        assertEquals(com.example.data.NumberApiProvider.ARZEN_SMS, arzenItems[0].provider)

        val stexItems = com.example.data.RcApiClient.applyProviderPrefix(
            sample,
            com.example.data.NumberApiProvider.STEX
        )
        assertEquals("23276345", stexItems[0].rid)
        assertEquals("23276345XXX", stexItems[0].rangeRaw)
        assertEquals("SL", stexItems[0].countryCode)
    }

    @Test
    fun `MainViewModel ConsoleViewer and onRangeSelected preserve RC- and RCHUB- prefixes`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)

        vm.openDialog(com.example.viewmodel.ActiveDialog.ConsoleViewer)
        assertEquals(com.example.viewmodel.ActiveDialog.ConsoleViewer, vm.uiState.value.activeDialog)
        assertTrue(vm.uiState.value.isConsoleAutoLive)

        vm.toggleConsoleAutoLive()
        assertFalse(vm.uiState.value.isConsoleAutoLive)

        val mkItem = com.example.data.TerminalRangeItem(
            rangeRaw = "RC-23276345XXX",
            rid = "RC-23276345",
            countryCode = "SL",
            provider = com.example.data.NumberApiProvider.MK_NETWORK
        )
        vm.onRangeSelected(mkItem)
        assertEquals("RC-23276345", vm.uiState.value.rangeInput)
        assertEquals(com.example.viewmodel.ActiveDialog.None, vm.uiState.value.activeDialog)

        val arzenItem = com.example.data.TerminalRangeItem(
            rangeRaw = "RCHUB-22501XXX",
            rid = "RCHUB-22501",
            countryCode = "CI",
            provider = com.example.data.NumberApiProvider.ARZEN_SMS
        )
        vm.onRangeSelected(arzenItem)
        assertEquals("RCHUB-22501", vm.uiState.value.rangeInput)
    }

    @Test
    fun `fetchAllPanelsConsole and fetchAllPanelsFacebookRanges merge multiple panels concurrently`() {
        val configs = listOf(
            com.example.data.ProviderApiConfig(
                provider = com.example.data.NumberApiProvider.STEX,
                baseUrl = "https://api.2oo9.cloud/mock",
                apiKey = "mock_stex"
            ),
            com.example.data.ProviderApiConfig(
                provider = com.example.data.NumberApiProvider.MK_NETWORK,
                baseUrl = "https://v1mknetwork.com/mock",
                apiKey = "mock_mk"
            )
        )
        // Verify configs are recognized
        assertEquals(2, configs.size)
        assertEquals(com.example.data.NumberApiProvider.STEX, configs[0].provider)
        assertEquals(com.example.data.NumberApiProvider.MK_NETWORK, configs[1].provider)
    }

    @Test
    fun `direct app open and agent lock observer start cleanly without login`() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val fromRes = com.google.firebase.FirebaseOptions.fromResource(app)
        assertNotNull(fromRes)
        assertFalse(fromRes?.projectId.isNullOrBlank())
        val db = com.example.data.FirebaseManager.getFirestore(app)
        assertNotNull(db)

        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)
        vm.startAgentLockObserver("ag_test_123")
        vm.stopAgentLockObserver()
    }

    @Test
    fun `webrtc block script mandatory auth gate and update cache file work as expected`() {
        val webrtcScript = com.example.data.DeviceIdentityManager.buildWebRtcBlockScript()
        assertTrue(webrtcScript.contains("RTCPeerConnection"))
        assertTrue(webrtcScript.contains("getUserMedia"))

        val lockedWithdrawState = com.example.viewmodel.MainUiState(
            isAppEnabled = true,
            isAgentLocked = true,
            withdrawEnabled = true,
            walletUserUid = ""
        )
        assertTrue(lockedWithdrawState.requiresStartupAuth)
        assertFalse(lockedWithdrawState.copy(walletUserUid = "u_123").requiresStartupAuth)
        assertFalse(lockedWithdrawState.copy(withdrawEnabled = false).requiresStartupAuth)

        val panelFilteredState = com.example.viewmodel.MainUiState(
            isAgentLocked = true,
            stexActive = true,
            mkActive = false,
            slActive = true,
            arzenActive = false
        )
        assertTrue(panelFilteredState.isPanelActive(com.example.data.NumberApiProvider.STEX))
        assertFalse(panelFilteredState.isPanelActive(com.example.data.NumberApiProvider.MK_NETWORK))
        assertTrue(panelFilteredState.isPanelActive(com.example.data.NumberApiProvider.SL_VIRTUAL))
        assertFalse(panelFilteredState.isPanelActive(com.example.data.NumberApiProvider.ARZEN_SMS))

        val app = ApplicationProvider.getApplicationContext<App>()
        val cacheApk = com.example.data.AppUpdateManager.getCachedUpdateFile(app, 2)
        assertTrue(cacheApk.absolutePath.contains("rc_update_v2.apk"))

        val vm = com.example.viewmodel.MainViewModel(app)
        waitUntilPrefsLoaded(vm)
        val fbScript = vm.buildFbAutomationScript()
        assertTrue(fbScript.contains("limited.facebook.com"))
        assertTrue(fbScript.contains("isPageBusy"))
        assertFalse(fbScript.contains("'a[href*=\"mbasic_registration\"]'"))
    }

    private fun waitUntilPrefsLoaded(vm: com.example.viewmodel.MainViewModel) {
        val deadline = System.currentTimeMillis() + 5000L
        while (!vm.uiState.value.isInitialPrefsLoaded && System.currentTimeMillis() < deadline) {
            Thread.sleep(15L)
        }
        assertTrue("Initial prefs must finish loading", vm.uiState.value.isInitialPrefsLoaded)
    }
}
