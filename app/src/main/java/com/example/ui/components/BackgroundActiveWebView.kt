package com.example.ui.components

import android.content.Context
import android.view.View
import android.webkit.WebView

/**
 * WebView subclass that keeps Blink timers, DOM observers, and JS automation running
 * even when the user minimizes the app or switches to another app.
 */
class BackgroundActiveWebView(context: Context) : WebView(context) {

    @Volatile
    var keepAliveInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepAliveInBackground && isAttachedToWindow && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (keepAliveInBackground && isAttachedToWindow && visibility != View.VISIBLE) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }

    fun wakeForBackground() {
        try {
            onResume()
            resumeTimers()
        } catch (_: Throwable) {}
    }
}
