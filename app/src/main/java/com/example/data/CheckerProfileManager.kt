package com.example.data

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

object CheckerProfileManager {

    private val profileNames = arrayOf(
        "rc_checker_browser_1",
        "rc_checker_browser_2",
        "rc_checker_browser_3"
    )

    fun attachIsolatedProfile(webView: WebView, slotIndex: Int) {
        val idx = slotIndex.coerceIn(0, profileNames.lastIndex)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            try {
                val profileName = profileNames[idx]
                WebViewCompat.setProfile(webView, profileName)
                val profile = ProfileStore.getInstance().getProfile(profileName)
                profile?.cookieManager?.setAcceptThirdPartyCookies(webView, true)
                ensureEnglishLocaleCookie(profile?.cookieManager)
                return
            } catch (_: Throwable) {}
        }
        // Fallback when MULTI_PROFILE is unavailable
        ensureEnglishLocaleCookie(CookieManager.getInstance())
    }

    fun clearBrowserSlotData(
        webView: WebView?,
        slotIndex: Int,
        clearDiskCache: Boolean = false,
        onCleared: () -> Unit
    ) {
        val idx = slotIndex.coerceIn(0, profileNames.lastIndex)
        try {
            webView?.apply {
                stopLoading()
                if (clearDiskCache) {
                    clearCache(true)
                }
                clearFormData()
                clearHistory()
            }
        } catch (_: Throwable) {}

        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            try {
                val profile: Profile? = ProfileStore.getInstance().getProfile(profileNames[idx])
                if (profile != null) {
                    try {
                        profile.webStorage.deleteAllData()
                    } catch (_: Throwable) {}
                    profile.cookieManager.removeAllCookies {
                        ensureEnglishLocaleCookie(profile.cookieManager)
                        onCleared()
                    }
                    return
                }
            } catch (_: Throwable) {}
        }

        // Fallback if MULTI_PROFILE is not supported on the device WebView APK
        try {
            WebStorage.getInstance().deleteAllData()
        } catch (_: Throwable) {}
        ensureEnglishLocaleCookie(CookieManager.getInstance())
        onCleared()
    }

    private fun ensureEnglishLocaleCookie(cm: CookieManager?) {
        if (cm == null) return
        try {
            cm.setAcceptCookie(true)
            val cookie = "locale=en_US; path=/; domain=${Z.FB_COOKIE_DOMAIN}"
            cm.setCookie(Z.FACEBOOK_LIMITED_ROOT_URL, cookie)
            cm.setCookie(Z.FACEBOOK_ROOT_URL, cookie)
            cm.flush()
        } catch (_: Throwable) {}
    }
}
