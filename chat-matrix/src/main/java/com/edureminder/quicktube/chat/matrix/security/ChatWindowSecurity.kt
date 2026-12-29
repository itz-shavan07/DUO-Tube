package com.edureminder.quicktube.chat.matrix.security

import android.app.Activity
import android.view.WindowManager

/**
 * Apply only to the dedicated chat Activity/window. Do not toggle the main
 * DeoTube window's screenshot policy as a side effect of chat navigation.
 */
fun Activity.enableChatWindowProtection() {
    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
}

fun Activity.disableChatWindowProtection() {
    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
}
