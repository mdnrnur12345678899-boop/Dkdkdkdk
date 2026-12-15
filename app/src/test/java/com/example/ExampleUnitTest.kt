package com.example

import com.example.service.TunPacketCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun rcBaseUrlAndApiKey_resolveAndPassIntegrity() {
        val expectedUrl = "https://api.2oo9.cloud/MXS47FLFX0U/tness/@public/api"
        assertEquals(expectedUrl, com.example.data.Z.STEX_BASE_URL)
        assertEquals(expectedUrl, com.example.data.Z.RC_BASE_URL)
        assertEquals("https://v1mknetwork.com/api/v3/public", com.example.data.Z.MK_BASE_URL)
        assertEquals("http://slvirtualnumber.com/api/v1/developer", com.example.data.Z.SL_BASE_URL)
        assertEquals("https://arzensms.com/api/v1", com.example.data.Z.ARZEN_BASE_URL)

        val expectedKey = "RCHUBKEY6591512"
        assertEquals(expectedKey, com.example.data.Z.DEFAULT_RC_API_KEY)

        assertEquals("https://dongvanfb.net/check_live_uid/", com.example.data.Z.DONGVAN_CHECK_UID_URL)
        assertTrue(com.example.data.Z.TELEGRAM_URL.startsWith("https://t.me/"))
        assertTrue(com.example.data.Z.TG_HANDLE.startsWith("@"))
        assertTrue(com.example.data.FirebaseConfig.DEFAULT_TELEGRAM_URL.startsWith("https://t.me/"))
        assertTrue(com.example.data.FirebaseConfig.DEFAULT_OFF_NOTICE.isNotBlank())
    }


    @Test
    fun ipv4TcpPacket_hasValidIpAndTcpChecksums() {
        val src = TunPacketCodec.ipStringToInt("157.240.1.35")
        val dst = TunPacketCodec.ipStringToInt("10.8.0.2")
        val payload = "hello-fb".toByteArray()
        val pkt = TunPacketCodec.buildIpv4TcpPacket(
            srcIp = src,
            dstIp = dst,
            srcPort = 443,
            dstPort = 51234,
            seq = 123456L,
            ack = 987654L,
            flags = TunPacketCodec.TCP_PSH or TunPacketCodec.TCP_ACK,
            window = 65535,
            payload = payload,
            packetId = 77
        )

        assertEquals(20 + 20 + payload.size, pkt.size)
        // IPv4 header checksum over 20 bytes including checksum must fold to 0
        assertEquals(0, TunPacketCodec.onesComplementChecksum(pkt, 0, 20))
        // Protocol == TCP (6)
        assertEquals(6, pkt[9].toInt() and 0xFF)
        assertEquals("157.240.1.35", TunPacketCodec.intToIpString(TunPacketCodec.readInt32(pkt, 12)))
        assertEquals("10.8.0.2", TunPacketCodec.intToIpString(TunPacketCodec.readInt32(pkt, 16)))
    }

    @Test
    fun ipv4UdpPacket_hasValidHeaderChecksum() {
        val pkt = TunPacketCodec.buildIpv4UdpPacket(
            srcIp = TunPacketCodec.ipStringToInt("8.8.8.8"),
            dstIp = TunPacketCodec.ipStringToInt("10.8.0.2"),
            srcPort = 53,
            dstPort = 42000,
            payload = byteArrayOf(1, 2, 3, 4),
            packetId = 12
        )
        assertEquals(20 + 8 + 4, pkt.size)
        assertEquals(0, TunPacketCodec.onesComplementChecksum(pkt, 0, 20))
        assertEquals(17, pkt[9].toInt() and 0xFF)
    }

    @Test
    fun dnsAaaaQuery_generatesValidNoErrorEmptyResponse() {
        // Minimal DNS query for "m.facebook.com" type AAAA (28) class IN (1)
        val query = byteArrayOf(
            0x12, 0x34, // ID
            0x01, 0x00, // RD=1
            0x00, 0x01, // QDCOUNT=1
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            1, 'm'.code.toByte(),
            8, 'f'.code.toByte(), 'a'.code.toByte(), 'c'.code.toByte(), 'e'.code.toByte(),
            'b'.code.toByte(), 'o'.code.toByte(), 'o'.code.toByte(), 'k'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0,
            0x00, 28, // QTYPE = AAAA
            0x00, 0x01  // QCLASS = IN
        )
        val q = TunPacketCodec.parseDnsQuestion(query)
        assertNotNull(q)
        assertEquals("m.facebook.com", q!!.qname)
        assertEquals(28, q.qtype)

        val resp = TunPacketCodec.buildEmptyDnsNoErrorResponse(query)
        assertNotNull(resp)
        assertTrue((resp!![2].toInt() and 0x80) != 0) // QR=1
        assertEquals(0, resp[3].toInt() and 0x0F) // RCODE=NOERROR
        assertEquals(0, resp[7].toInt() and 0xFF) // ANCOUNT=0
    }

    @Test
    fun passwordHelper_randomAndOptionalDateSuffix_behavesCorrectly() {
        val p1 = com.example.data.PasswordHelper.generateRandomPassword(useDate = false, dateSuffix = "1212")
        val p2 = com.example.data.PasswordHelper.generateRandomPassword(useDate = false, dateSuffix = "")
        assertEquals(8, p1.length)
        assertEquals(8, p2.length)
        assertTrue(p1.any { it.isUpperCase() })
        assertTrue(p1.any { it.isLowerCase() })
        assertTrue(p1.any { it.isDigit() })

        val withDate1 = com.example.data.PasswordHelper.generateRandomPassword(useDate = true, dateSuffix = " 1212 ")
        val withDate2 = com.example.data.PasswordHelper.generateRandomPassword(useDate = true, dateSuffix = "1212")
        assertEquals(12, withDate1.length)
        assertTrue(withDate1.endsWith("1212"))
        assertTrue(withDate2.endsWith("1212"))
        assertTrue(withDate1 != withDate2)

        val emptyDate = com.example.data.PasswordHelper.generateRandomPassword(useDate = true, dateSuffix = "   ")
        assertEquals(8, emptyDate.length)
    }

    @Test
    fun normalizeLimitedFacebookUrl_redirectsMbasicAndMobileToLimited() {
        assertEquals(
            "https://limited.facebook.com/reg/?locale=bn_IN",
            com.example.data.normalizeLimitedFacebookUrl("https://mbasic.facebook.com/", "bn_IN")
        )
        assertEquals(
            "https://limited.facebook.com/reg/?locale=en_US",
            com.example.data.normalizeLimitedFacebookUrl("https://mbasic.facebook.com/mbasic_registration/?cid=103", "en_US")
        )
        assertEquals(
            "https://limited.facebook.com/reg/?locale=en_US",
            com.example.data.normalizeLimitedFacebookUrl("https://m.facebook.com/", "en_US")
        )
        assertEquals(
            "https://limited.facebook.com/reg/?cid=103&locale=en_US",
            com.example.data.normalizeLimitedFacebookUrl("https://mbasic.facebook.com/reg/?cid=103", "en_US")
        )
        assertEquals(
            "https://limited.facebook.com/confirmemail.php?c=12345",
            com.example.data.normalizeLimitedFacebookUrl("https://mbasic.facebook.com/confirmemail.php?c=12345", "en_US")
        )
        assertEquals(
            null,
            com.example.data.normalizeLimitedFacebookUrl("https://limited.facebook.com/reg/?locale=en_US", "en_US")
        )
        assertEquals(
            null,
            com.example.data.normalizeLimitedFacebookUrl("https://accountscenter.facebook.com/password_and_security", "en_US")
        )
    }

    @Test
    fun countryRangeDetection_andAutoMatchedNames_workForGlobalRanges() {
        val gnInfo = com.example.data.CountryDialCodeHelper.detectFromPhoneNumber("22467XXX")
        assertEquals("GN", gnInfo?.isoCode)
        val gnMale = com.example.data.DefaultNameBank.getName("male", 0, "22467")
        val gnFemale = com.example.data.DefaultNameBank.getName("female", 0, "22467")
        assertEquals("Mamadou", gnMale.first)
        assertEquals("Fatoumata", gnFemale.first)
        assertEquals("male", gnMale.third)
        assertEquals("female", gnFemale.third)

        val bdInfo = com.example.data.CountryDialCodeHelper.detectFromPhoneNumber("88017")
        assertEquals("BD", bdInfo?.isoCode)
        val bdFemale = com.example.data.DefaultNameBank.getName("female", 0, "88017")
        assertEquals("Nusrat", bdFemale.first)

        val inMale = com.example.data.DefaultNameBank.getName("male", 0, "9198")
        assertEquals("Aarav", inMale.first)

        val usMale = com.example.data.DefaultNameBank.getName("male", 0, "1202")
        assertEquals("David", usMale.first)

        val mgMale = com.example.data.DefaultNameBank.getName("male", 0, "26134")
        assertEquals("Hery", mgMale.first)

        val kzInfo = com.example.data.CountryDialCodeHelper.detectFromPhoneNumber("7701")
        assertEquals("KZ", kzInfo?.isoCode)
        val kzMale = com.example.data.DefaultNameBank.getName("male", 0, "7701")
        assertEquals("Alikhan", kzMale.first)
    }

    @Test
    fun smsClassificationHelper_detectsAppChannelCorrectly() {
        val helper = com.example.data.SmsClassificationHelper

        // 1. Lite hash: H29Q+Fsn4Sr
        assertEquals("Lite", helper.detectFbApp("Your code is 12345 H29Q+Fsn4Sr"))
        assertEquals("Lite", helper.detectFbApp("H29Q+Fsn4Sr"))

        // 2. Facebook Official hash: Laz+nxCarLW
        assertEquals("FB Official", helper.detectFbApp("Your Facebook code is 654321 Laz+nxCarLW"))
        assertEquals("FB Official", helper.detectFbApp("Laz+nxCarLW"))

        // 3. Messenger hash: jMNXnpjFPrL
        assertEquals("Messenger", helper.detectFbApp("Use 112233 to confirm your account jMNXnpjFPrL"))
        assertEquals("Messenger", helper.detectFbApp("jMNXnpjFPrL"))

        // 4. Via Browser: m.facebook.com
        assertEquals("Via Browser", helper.detectFbApp("Go to m.facebook.com to enter 55443"))
        assertEquals("Via Browser", helper.detectFbApp("Visit https://m.facebook.com/recover/code"))

        // 5. Browser: password reset code
        assertEquals("Browser", helper.detectFbApp("702723 is your Facebook password reset code"))
        assertEquals("Browser", helper.detectFbApp("123456 is your password reset code"))

        // 6. Chrome: Your code is
        assertEquals("Chrome", helper.detectFbApp("Your code is 987654"))
        assertEquals("Chrome", helper.detectFbApp("Your code is 55112"))
    }

    @Test
    fun smsClassificationHelper_detectsOtpTypeCorrectly() {
        val helper = com.example.data.SmsClassificationHelper

        // 6 or 8 digits -> Forget
        assertEquals("Forget", helper.detectOtpType("702723 is your Facebook password reset code"))
        assertEquals("Forget", helper.detectOtpType("Your code is 123456"))
        assertEquals("Forget", helper.detectOtpType("Your code is 12345678"))
        assertEquals("Forget", helper.detectOtpType("", explicitOtp = "654321"))
        assertEquals("Forget", helper.detectOtpType("", explicitOtp = "12345678"))

        // 5 digits -> 5 Digit
        assertEquals("5 Digit", helper.detectOtpType("Your code is 12345"))
        assertEquals("5 Digit", helper.detectOtpType("55142 Laz+nxCarLW"))
        assertEquals("5 Digit", helper.detectOtpType("", explicitOtp = "99881"))
    }

    @Test
    fun smsClassificationHelper_detectsLanguageCorrectly() {
        val helper = com.example.data.SmsClassificationHelper

        assertEquals("Arabic", helper.detectSmsLanguage("رمز إعادة تعيين كلمة سر فيسبوك: 123456"))
        assertEquals("Bengali", helper.detectSmsLanguage("আপনার ফেসবুক কোড হল 123456"))
        assertEquals("Hindi", helper.detectSmsLanguage("आपका फेसबुक कोड 123456 है"))
        assertEquals("Russian", helper.detectSmsLanguage("Ваш код Facebook: 123456"))
        assertEquals("French", helper.detectSmsLanguage("Votre code de réinitialisation Facebook est 123456"))
        assertEquals("Spanish", helper.detectSmsLanguage("Tu código de recuperación de Facebook es 123456"))
        assertEquals("Indonesian", helper.detectSmsLanguage("Kode Anda untuk mengatur ulang kata sandi adalah 123456"))
        assertEquals("English", helper.detectSmsLanguage("702723 is your Facebook password reset code"))
    }

    @Test
    fun obfuscatedVaultK_decodesAllSecurityAndFirestoreKeysAccurately() {
        assertEquals("agent_locks", com.example.data.K.colAgentLocks)
        assertEquals("app_settings", com.example.data.K.colAppSettings)
        assertEquals("broadcast_notices", com.example.data.K.colBroadcastNotices)
        assertEquals("users", com.example.data.K.colUsers)
        assertEquals("used_photos", com.example.data.K.colUsedPhotos)
        assertEquals("ACTIVE", com.example.data.K.fldStatusActive)
        assertEquals("noticeSeqId", com.example.data.K.fldNoticeSeqId)
        assertEquals("agent_lock.json", com.example.data.K.lockFileName)
        assertEquals("seal", com.example.data.K.lockKeySeal)
        assertEquals("chMode", com.example.data.K.payloadKeyChMode)
        assertEquals("chUrl", com.example.data.K.payloadKeyChUrl)
        assertEquals("GLOBAL", com.example.data.K.modeGlobal)
        assertEquals("CUSTOM", com.example.data.K.modeCustom)
        assertEquals("NONE", com.example.data.K.modeNone)
        assertEquals("AndroidManifest.xml", com.example.data.K.entryManifest)
        assertEquals("resources.arsc", com.example.data.K.entryResources)
        assertEquals("assets/agent_lock.json", com.example.data.K.prefixAssetsLock)
        assertEquals("com.rc.tools.rctools", com.example.data.K.expectedPkg)
        assertEquals("RCcreateFB", com.example.data.K.expectedAppLabel)
        assertEquals("APK Sig Block 42", com.example.data.K.apkSigMagic)
    }

    @Test
    fun resolveChannelUrl_handlesGlobalCustomAndRemovedModes() {
        val globalEnabled = com.example.data.AppSettingsDoc(
            adminUid = "admin1",
            channelEnabled = true,
            channelUrl = "https://t.me/custom_global"
        )
        val globalDisabled = com.example.data.AppSettingsDoc(
            adminUid = "admin1",
            channelEnabled = false,
            channelUrl = "https://t.me/custom_global"
        )

        assertEquals(
            "https://t.me/custom_global",
            com.example.data.AgentLockManager.resolveChannelUrl("GLOBAL", "", globalEnabled)
        )
        assertEquals(
            "",
            com.example.data.AgentLockManager.resolveChannelUrl("GLOBAL", "", globalDisabled)
        )
        assertEquals(
            "https://t.me/agent_only",
            com.example.data.AgentLockManager.resolveChannelUrl("CUSTOM", "https://t.me/agent_only", globalEnabled)
        )
        assertEquals(
            "",
            com.example.data.AgentLockManager.resolveChannelUrl("NONE", "https://t.me/agent_only", globalEnabled)
        )
        assertEquals(
            com.example.data.Z.TELEGRAM_URL,
            com.example.data.AgentLockManager.resolveChannelUrl("GLOBAL", "", null)
        )
    }

    @Test
    fun obfuscatedVaultK_decodesExtendedFirestoreAndWalletKeysAccurately() {
        assertEquals("agents", com.example.data.K.colAgents)
        assertEquals("rates", com.example.data.K.colAgentRates)
        assertEquals("stats", com.example.data.K.colAgentStats)
        assertEquals("withdraw_requests", com.example.data.K.colWithdrawRequests)
        assertEquals("notices", com.example.data.K.colAgentNotices)
        assertEquals("current", com.example.data.K.docRatesCurrent)
        assertEquals("withdraw_settings", com.example.data.K.docWithdrawSettings)
        assertEquals("payment_methods", com.example.data.K.docPaymentMethods)
        assertEquals("rc_user_wallet_prefs", com.example.data.K.prefWallet)
        assertEquals("wallet_user_agent_id", com.example.data.K.keyWalletAgentId)
        assertEquals("RC-Proxy", com.example.data.K.proxyAgentHeader)
        assertEquals("assets/rc_seal.bin", com.example.data.K.selfSealEntry)
        assertEquals("wEn", com.example.data.K.payloadKeyWEn)
    }

    @Test
    fun computeOtpReward_prioritizesCustomRateThenLongestPrefixThenGlobal() {
        val rangeRates = mapOf("+880" to 6.5, "+88017" to 8.0)
        // Custom VIP rate always overrides
        assertEquals(
            12.0,
            com.example.data.UserWalletManager.computeOtpReward(
                globalRate = 5.0,
                rangeRates = rangeRates,
                customUserRate = 12.0,
                phoneNumber = "8801712345678",
                rid = ""
            ),
            0.0001
        )
        // Longest prefix match with or without leading '+'
        assertEquals(
            8.0,
            com.example.data.UserWalletManager.computeOtpReward(
                globalRate = 5.0,
                rangeRates = rangeRates,
                customUserRate = null,
                phoneNumber = "8801712345678",
                rid = ""
            ),
            0.0001
        )
        assertEquals(
            6.5,
            com.example.data.UserWalletManager.computeOtpReward(
                globalRate = 5.0,
                rangeRates = rangeRates,
                customUserRate = null,
                phoneNumber = "+8801912345678",
                rid = ""
            ),
            0.0001
        )
        // Global fallback when no range prefix matches
        assertEquals(
            5.0,
            com.example.data.UserWalletManager.computeOtpReward(
                globalRate = 5.0,
                rangeRates = rangeRates,
                customUserRate = null,
                phoneNumber = "224670000",
                rid = ""
            ),
            0.0001
        )
    }

    @Test
    fun selfHmacSeal_detectsSingleByteChangeInApkArtifacts() {
        val certSha = "2acd21df97a1697f436822b94d859e2c6d10987429b34525db5418964b336cdf"
        val sealA = com.example.data.IntegrityGuard.computeSelfHmacSeal(certSha, "dexA", "manA", "resA")
        val sealB = com.example.data.IntegrityGuard.computeSelfHmacSeal(certSha, "dexB", "manA", "resA")
        val sealC = com.example.data.IntegrityGuard.computeSelfHmacSeal(certSha, "dexA", "manB", "resA")
        val sealD = com.example.data.IntegrityGuard.computeSelfHmacSeal(certSha, "dexA", "manA", "resB")
        assertEquals(64, sealA.length)
        assertTrue(sealA != sealB)
        assertTrue(sealA != sealC)
        assertTrue(sealA != sealD)
    }

    @Test
    fun obfuscatedVaultK_decodesPanelToggleUpdateAndNoticeFallbackKeys() {
        assertEquals("app_updates", com.example.data.K.colAppUpdates)
        assertEquals("versionCode", com.example.data.K.fldVersionCode)
        assertEquals("versionName", com.example.data.K.fldVersionName)
        assertEquals("apkUrl", com.example.data.K.fldApkUrl)
        assertEquals("notes", com.example.data.K.fldNotes)
        assertEquals("mandatory", com.example.data.K.fldMandatory)
        assertEquals("stexActive", com.example.data.K.fldStexActive)
        assertEquals("mkActive", com.example.data.K.fldMkActive)
        assertEquals("slActive", com.example.data.K.fldSlActive)
        assertEquals("arzenActive", com.example.data.K.fldArzenActive)
        assertEquals("stexOn", com.example.data.K.payloadKeyStexOn)
        assertEquals("mkOn", com.example.data.K.payloadKeyMkOn)
        assertEquals("slOn", com.example.data.K.payloadKeySlOn)
        assertEquals("arzenOn", com.example.data.K.payloadKeyArzenOn)
        assertEquals("__UNIVERSAL__", com.example.data.K.universalAgentId)
        assertEquals("rc_locked_agent_id", com.example.data.K.cachedLockedAgentId)
        assertEquals("rc_locked_admin_uid", com.example.data.K.cachedLockedAdminUid)
        assertEquals("rc_locked_agent_name", com.example.data.K.cachedLockedAgentName)
        assertEquals("rc_locked_cert_sha", com.example.data.K.cachedLockedCertSha)
        assertEquals("agent_notices", com.example.data.K.docAgentNoticesFallback)
        assertEquals("items", com.example.data.K.fldNoticeItems)
        assertEquals("id", com.example.data.K.fldNoticeId)
    }

    @Test
    fun agentLockConfig_hidesDisabledPanelKeyWithoutDeletingKey() {
        val cfg = com.example.data.AgentLockConfig(
            isLocked = true,
            agentId = "ag_panel_test",
            stexApiKey = "k_stex",
            mkApiKey = "k_mk",
            slApiKey = "k_sl",
            arzenApiKey = "k_arzen",
            stexActive = true,
            mkActive = false,
            slActive = false,
            arzenActive = true
        )
        assertEquals("k_stex", cfg.activeKey(com.example.data.NumberApiProvider.STEX))
        assertEquals("", cfg.activeKey(com.example.data.NumberApiProvider.MK_NETWORK))
        assertEquals("k_mk", cfg.rawKey(com.example.data.NumberApiProvider.MK_NETWORK))
        assertEquals("", cfg.activeKey(com.example.data.NumberApiProvider.SL_VIRTUAL))
        assertEquals("k_arzen", cfg.activeKey(com.example.data.NumberApiProvider.ARZEN_SMS))
    }
}


