package com.edureminder.quicktube.chat.matrix.security

import android.app.Activity
import android.view.WindowManager

/**
 * Applies FLAG_SECURE while Private Chat is visible and returns whether FLAG_SECURE
 * was already set before entering so leaving Private Chat never disables DUO's own
 * global screen-privacy preference.
 */
fun Activity.enableChatWindowProtection(): Boolean {
    val alreadySecure = (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
    if (!alreadySecure) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    return alreadySecure
}

fun Activity.restoreChatWindowProtection(wasAlreadySecure: Boolean) {
    if (!wasAlreadySecure) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

fun Activity.disableChatWindowProtection() {
    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
}
