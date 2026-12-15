package com.example.data

import android.content.Context
import java.security.SecureRandom
import java.util.Locale

data class DeviceIdentity(
    val deviceId: String,
    val label: String,
    val userAgent: String,
    val platform: String,
    val vendor: String,
    val hardwareConcurrency: Int,
    val deviceMemoryGb: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val dpr: Double,
    val glVendor: String,
    val glRenderer: String,
    val canvasNoise: Int
)

object DeviceIdentityManager {

    private const val PREF_DEVICE = "RcDeviceIdentityPrefs"
    private const val KEY_DEVICE_ID = "current_device_id"
    private const val KEY_DEVICE_INDEX = "current_device_idx"
    private const val KEY_CHROME_VER = "current_chrome_ver"
    private const val KEY_CANVAS_NOISE = "current_canvas_noise"

    private val random = SecureRandom()

    private data class DeviceTemplate(
        val label: String,
        val androidVer: String,
        val model: String,
        val buildId: String,
        val width: Int,
        val height: Int,
        val dpr: Double,
        val cores: Int,
        val memGb: Int,
        val glVendor: String,
        val glRenderer: String
    )

    private val templates = listOf(
        DeviceTemplate("Galaxy S24", "14", "SM-S921B", "UP1A.231005.007", 360, 780, 3.0, 8, 8, "Qualcomm", "Adreno (TM) 750"),
        DeviceTemplate("Galaxy S23", "14", "SM-S911B", "UP1A.231005.007", 360, 780, 3.0, 8, 8, "Qualcomm", "Adreno (TM) 740"),
        DeviceTemplate("Galaxy A55", "14", "SM-A556E", "UP1A.231005.007", 384, 854, 2.8125, 8, 8, "ARM", "Mali-G68 MP5"),
        DeviceTemplate("Galaxy A54", "13", "SM-A546B", "TP1A.220624.014", 360, 800, 3.0, 8, 8, "ARM", "Mali-G68 MP5"),
        DeviceTemplate("Galaxy A34", "13", "SM-A346M", "TP1A.220624.014", 360, 800, 3.0, 8, 6, "ARM", "Mali-G68 MC4"),
        DeviceTemplate("Pixel 8", "14", "Pixel 8", "AP2A.240805.005", 412, 915, 2.625, 8, 8, "ARM", "Mali-G715"),
        DeviceTemplate("Pixel 7", "14", "Pixel 7", "UQ1A.240205.002", 412, 915, 2.625, 8, 8, "ARM", "Mali-G710"),
        DeviceTemplate("Pixel 7a", "13", "Pixel 7a", "TQ3A.230901.001", 412, 915, 2.625, 8, 8, "ARM", "Mali-G710"),
        DeviceTemplate("Redmi Note 13", "14", "23129RAA4G", "UKQ1.231207.002", 393, 873, 2.75, 8, 6, "Qualcomm", "Adreno (TM) 610"),
        DeviceTemplate("Redmi Note 12", "13", "23021RAAEG", "TKQ1.221114.001", 393, 873, 2.75, 8, 6, "Qualcomm", "Adreno (TM) 610"),
        DeviceTemplate("Xiaomi 13T", "14", "2306EPN60G", "UP1A.230905.011", 407, 904, 3.0, 8, 12, "ARM", "Mali-G610 MC6"),
        DeviceTemplate("POCO X6 Pro", "14", "2311DRK48G", "UP1A.230905.011", 407, 904, 3.0, 8, 12, "ARM", "Mali-G615 MC6"),
        DeviceTemplate("OnePlus 12", "14", "CPH2581", "UKQ1.230924.001", 412, 919, 3.5, 8, 12, "Qualcomm", "Adreno (TM) 750"),
        DeviceTemplate("OnePlus Nord 3", "13", "CPH2493", "TP1A.220905.001", 412, 915, 3.0, 8, 8, "ARM", "Mali-G710 MC10"),
        DeviceTemplate("Vivo V30", "14", "V2318", "UP1A.231005.007", 393, 873, 3.0, 8, 8, "Qualcomm", "Adreno (TM) 720"),
        DeviceTemplate("Oppo Reno 11", "14", "CPH2599", "UP1A.231005.007", 360, 800, 3.0, 8, 8, "ARM", "Mali-G610 MC6"),
        DeviceTemplate("Realme 12 Pro", "14", "RMX3842", "UKQ1.230924.001", 360, 800, 3.0, 8, 8, "Qualcomm", "Adreno (TM) 710"),
        DeviceTemplate("Motorola Edge 40", "13", "motorola edge 40", "T2TL33.3-62-3", 360, 800, 3.0, 8, 8, "ARM", "Mali-G77 MC9")
    )

    private val chromeVersions = listOf(
        "124.0.6367.179",
        "125.0.6422.165",
        "126.0.6478.188",
        "127.0.6533.103",
        "128.0.6613.146",
        "129.0.6668.100",
        "130.0.6723.107",
        "131.0.6778.135"
    )

    @Volatile
    private var currentIdentity: DeviceIdentity? = null

    fun getCurrentIdentity(context: Context): DeviceIdentity {
        currentIdentity?.let { return it }
        val sp = context.getSharedPreferences(PREF_DEVICE, Context.MODE_PRIVATE)
        val savedId = sp.getString(KEY_DEVICE_ID, null)
        if (!savedId.isNullOrEmpty()) {
            val idx = sp.getInt(KEY_DEVICE_INDEX, 0).coerceIn(templates.indices)
            val chrome = sp.getString(KEY_CHROME_VER, chromeVersions.first()) ?: chromeVersions.first()
            val noise = sp.getInt(KEY_CANVAS_NOISE, 1)
            return buildFromTemplate(savedId, templates[idx], chrome, noise).also {
                currentIdentity = it
            }
        }
        return rotateIdentity(context)
    }

    fun rotateIdentity(context: Context): DeviceIdentity {
        val sp = context.getSharedPreferences(PREF_DEVICE, Context.MODE_PRIVATE)
        val prevIdx = sp.getInt(KEY_DEVICE_INDEX, -1)
        var nextIdx = random.nextInt(templates.size)
        if (templates.size > 1 && nextIdx == prevIdx) {
            nextIdx = (nextIdx + 1 + random.nextInt(templates.size - 1)) % templates.size
        }
        val chromeVer = chromeVersions[random.nextInt(chromeVersions.size)]
        val noise = 1 + random.nextInt(7)
        val bytes = ByteArray(8)
        random.nextBytes(bytes)
        val newId = bytes.joinToString("") { "%02X".format(Locale.US, it) }

        sp.edit()
            .putString(KEY_DEVICE_ID, newId)
            .putInt(KEY_DEVICE_INDEX, nextIdx)
            .putString(KEY_CHROME_VER, chromeVer)
            .putInt(KEY_CANVAS_NOISE, noise)
            .apply()

        return buildFromTemplate(newId, templates[nextIdx], chromeVer, noise).also {
            currentIdentity = it
        }
    }

    private fun buildFromTemplate(
        deviceId: String,
        tpl: DeviceTemplate,
        chromeVer: String,
        noise: Int
    ): DeviceIdentity {
        val ua = "Mozilla/5.0 (Linux; Android ${tpl.androidVer}; ${tpl.model} Build/${tpl.buildId}) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVer Mobile Safari/537.36"
        return DeviceIdentity(
            deviceId = deviceId,
            label = tpl.label,
            userAgent = ua,
            platform = "Linux armv8l",
            vendor = "Google Inc.",
            hardwareConcurrency = tpl.cores,
            deviceMemoryGb = tpl.memGb,
            screenWidth = tpl.width,
            screenHeight = tpl.height,
            dpr = tpl.dpr,
            glVendor = tpl.glVendor,
            glRenderer = tpl.glRenderer,
            canvasNoise = noise
        )
    }

    fun buildSpoofScript(identity: DeviceIdentity, isDesktopMode: Boolean): String {
        val safeId = identity.deviceId.replace("'", "")
        val safePlatform = if (isDesktopMode) "Win32" else identity.platform
        val safeGlVendor = identity.glVendor.replace("'", "")
        val safeGlRenderer = if (isDesktopMode) "ANGLE (Intel, Intel(R) UHD Graphics, Direct3D11)" else identity.glRenderer.replace("'", "")
        val width = if (isDesktopMode) 1366 else identity.screenWidth
        val height = if (isDesktopMode) 768 else identity.screenHeight
        val dpr = if (isDesktopMode) 1.0 else identity.dpr
        val noise = identity.canvasNoise

        return """
            (function() {
                try {
                    if (window.__rcDeviceSpoofApplied === '$safeId') return;
                    window.__rcDeviceSpoofApplied = '$safeId';
                    window.__rcDeviceId = '$safeId';

                    var def = function(obj, prop, val) {
                        try {
                            Object.defineProperty(obj, prop, {
                                get: function() { return val; },
                                configurable: true
                            });
                        } catch (e) {}
                    };

                    def(navigator, 'platform', '$safePlatform');
                    def(navigator, 'hardwareConcurrency', ${identity.hardwareConcurrency});
                    def(navigator, 'deviceMemory', ${identity.deviceMemoryGb});
                    def(navigator, 'vendor', '${identity.vendor}');

                    if (window.screen) {
                        def(window.screen, 'width', $width);
                        def(window.screen, 'height', $height);
                        def(window.screen, 'availWidth', $width);
                        def(window.screen, 'availHeight', $height);
                    }
                    def(window, 'devicePixelRatio', $dpr);

                    var patchWebGL = function(proto) {
                        if (!proto || !proto.getParameter || proto.__rcPatched) return;
                        proto.__rcPatched = true;
                        var origGetParam = proto.getParameter;
                        proto.getParameter = function(p) {
                            if (p === 37445) return '$safeGlVendor';
                            if (p === 37446) return '$safeGlRenderer';
                            return origGetParam.apply(this, arguments);
                        };
                    };
                    if (window.WebGLRenderingContext) patchWebGL(WebGLRenderingContext.prototype);
                    if (window.WebGL2RenderingContext) patchWebGL(WebGL2RenderingContext.prototype);

                    if (window.CanvasRenderingContext2D && !CanvasRenderingContext2D.prototype.__rcPatched) {
                        CanvasRenderingContext2D.prototype.__rcPatched = true;
                        var origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
                        CanvasRenderingContext2D.prototype.getImageData = function(sx, sy, sw, sh) {
                            var img = origGetImageData.apply(this, arguments);
                            try {
                                if (img && img.data && img.data.length > 4) {
                                    img.data[0] = (img.data[0] ^ $noise) & 255;
                                }
                            } catch (e) {}
                            return img;
                        };
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    fun buildWebRtcBlockScript(): String = """
        (function() {
            try {
                if (window.__rcWebRtcBlocked) return;
                window.__rcWebRtcBlocked = true;
                var BlockedPeer = function() {
                    throw new DOMException('WebRTC disabled', 'NotAllowedError');
                };
                ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection'].forEach(function(k) {
                    try {
                        Object.defineProperty(window, k, {
                            get: function() { return BlockedPeer; },
                            set: function() {},
                            configurable: false
                        });
                    } catch (e) {}
                });
                if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
                    navigator.mediaDevices.getUserMedia = function() {
                        return Promise.reject(new DOMException('Permission denied', 'NotAllowedError'));
                    };
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
