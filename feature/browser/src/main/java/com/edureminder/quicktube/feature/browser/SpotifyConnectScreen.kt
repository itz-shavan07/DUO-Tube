package com.edureminder.quicktube.feature.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val SPOTIFY_LOGIN_URL =
    "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
private const val SPOTIFY_WEB_URL = "https://open.spotify.com/"
private val SPOTIFY_GREEN = Color(0xFF1DB954)

/**
 * Checks whether a CookieManager header contains a non-empty Spotify authenticated session cookie (`sp_dc`).
 * Only checks presence and never exposes or logs the cookie value.
 */
internal fun hasSpotifyAuthCookie(cookieHeader: String?): Boolean {
    if (cookieHeader.isNullOrBlank()) return false
    return cookieHeader.split(';').any { part ->
        val trimmed = part.trim()
        if (!trimmed.startsWith("sp_dc=")) return@any false
        trimmed.removePrefix("sp_dc=").isNotBlank()
    }
}

private fun hasActiveSpotifySession(): Boolean {
    val cm = CookieManager.getInstance()
    return hasSpotifyAuthCookie(cm.getCookie("https://open.spotify.com")) ||
        hasSpotifyAuthCookie(cm.getCookie("https://accounts.spotify.com")) ||
        hasSpotifyAuthCookie(cm.getCookie("https://spotify.com"))
}

private fun clearSpotifySessionCookies() {
    val cm = CookieManager.getInstance()
    val domains = listOf(
        "https://open.spotify.com",
        "https://accounts.spotify.com",
        "https://www.spotify.com",
        "https://spotify.com",
    )
    domains.forEach { origin ->
        val raw = cm.getCookie(origin).orEmpty()
        raw.split(';').forEach { part ->
            val name = part.substringBefore('=').trim()
            if (name.isNotEmpty()) {
                cm.setCookie(origin, "$name=; Max-Age=0; Path=/; Secure")
                cm.setCookie(origin, "$name=; Domain=.spotify.com; Max-Age=0; Path=/; Secure")
            }
        }
    }
    cm.flush()
}

/**
 * On-device Spotify sign-in screen mirroring [YouTubeConnectScreen] — no API key or OAuth client ID needed.
 * Session cookies remain inside Android's local [CookieManager] and are never read or transmitted by DUO Tube.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyConnectScreen(
    onBack: () -> Unit,
    onOpenSpotifyWeb: () -> Unit,
) {
    val settingsRepo = koinInject<SettingsRepository>()
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ex = LocalQtExtras.current

    var showLoginWebView by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var askDisconnect by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var signInWindow by remember { mutableStateOf<WebView?>(null) }
    val signInWindows = remember(context) { SignInWindows(context) { signInWindow = it } }

    fun detectAndPersistSession(targetView: WebView?) {
        if (verifying) return
        if (!hasActiveSpotifySession()) return
        verifying = true
        scope.launch {
            CookieManager.getInstance().flush()
            delay(350L)
            if (targetView != null) {
                targetView.evaluateJavascript(
                    "(function(){try{var e=document.querySelector('[data-testid=\"user-widget-link\"]');return e?(e.getAttribute('aria-label')||e.getAttribute('title')||''):'';}catch(x){return '';}})()",
                ) { raw ->
                    val detected = runCatching {
                        val decoded = org.json.JSONArray("[$raw]").optString(0).trim()
                        decoded.take(64).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }.orEmpty()
                    }.getOrDefault("")
                    scope.launch {
                        settingsRepo.update {
                            it.copy(
                                spotifyAccountConnected = true,
                                spotifyAccountName = detected.ifBlank { it.spotifyAccountName },
                            )
                        }
                        verifying = false
                        showLoginWebView = false
                        Toast.makeText(context, "Spotify account connected", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                settingsRepo.update { it.copy(spotifyAccountConnected = true) }
                verifying = false
                showLoginWebView = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val active = hasActiveSpotifySession()
        if (active && !settings.spotifyAccountConnected) {
            settingsRepo.update { it.copy(spotifyAccountConnected = true) }
        } else if (!active && settings.spotifyAccountConnected) {
            settingsRepo.update { it.copy(spotifyAccountConnected = false, spotifyAccountName = "") }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            signInWindows.close()
            webView?.let { w ->
                w.stopLoading()
                w.destroy()
            }
        }
    }

    if (signInWindow != null) {
        SignInOverlay(signInWindow!!) { signInWindows.close() }
        return
    }

    val needsLogin = !settings.spotifyAccountConnected || showLoginWebView
    if (needsLogin) {
        BackHandler {
            val w = webView
            when {
                w != null && w.canGoBack() -> w.goBack()
                settings.spotifyAccountConnected && showLoginWebView -> showLoginWebView = false
                else -> onBack()
            }
        }

        QtGlassBackdrop(tint = SPOTIFY_GREEN) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    QtTopBar(
                        title = "Connect Spotify",
                        onBack = {
                            if (settings.spotifyAccountConnected && showLoginWebView) showLoginWebView = false else onBack()
                        },
                        subtitle = if (verifying) "Saving session…" else "No API key needed · On-device Sign-In",
                        actions = {
                            QtIconButton(
                                QtIcons.Refresh,
                                "Reload sign-in page",
                                onClick = { webView?.reload() },
                            )
                        },
                    )
                },
            ) { pad ->
                Column(Modifier.fillMaxSize().padding(pad).navigationBarsPadding()) {
                    GlassCard(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        intensity = QtGlassIntensity.REGULAR,
                        tint = SPOTIFY_GREEN,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(QtIcons.Shield, null, tint = SPOTIFY_GREEN, modifier = Modifier.size(18.dp))
                            Text(
                                "Sign in directly with Spotify — no API key required. Your password and session stay inside your phone's WebView and never touch DUO Tube servers.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (verifying) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        }
                    }

                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    applyBrowserSettings()
                                    val webSettings = this@apply.settings
                                    webSettings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    webSettings.javaScriptCanOpenWindowsAutomatically = true
                                    webSettings.setSupportMultipleWindows(true)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) webSettings.safeBrowsingEnabled = true
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            progress = newProgress
                                        }

                                        override fun onCreateWindow(
                                            view: WebView?,
                                            isDialog: Boolean,
                                            isUserGesture: Boolean,
                                            resultMsg: Message?,
                                        ): Boolean = signInWindows.open(resultMsg)
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                            if (duoBlockedUrl(url)) {
                                                view.stopLoading()
                                                view.loadDataWithBaseURL(null, duoBlockResponseHtml(), "text/html", "UTF-8", null)
                                            }
                                        }

                                        override fun shouldInterceptRequest(
                                            view: WebView,
                                            request: WebResourceRequest,
                                        ): WebResourceResponse? {
                                            val u = request.url.toString()
                                            return when {
                                                duoBlockedUrl(u) -> duoBlockResponse()
                                                isBlockedTrackerUrl(u) -> duoTrackerBlockResponse()
                                                else -> null
                                            }
                                        }

                                        override fun onReceivedSslError(
                                            view: WebView,
                                            handler: SslErrorHandler,
                                            error: SslError,
                                        ) {
                                            handler.cancel()
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView,
                                            request: WebResourceRequest,
                                        ): Boolean {
                                            val u = request.url.toString()
                                            if (duoBlockedUrl(u)) {
                                                view.loadDataWithBaseURL(null, duoBlockResponseHtml(), "text/html", "UTF-8", null)
                                                return true
                                            }
                                            return safeBridgeHttpUrl(u) == null
                                        }

                                        override fun onPageFinished(view: WebView, url: String) {
                                            CookieManager.getInstance().flush()
                                            if (url.contains("open.spotify.com", ignoreCase = true) ||
                                                url.contains("spotify.com", ignoreCase = true)
                                            ) {
                                                detectAndPersistSession(view)
                                            }
                                        }
                                    }
                                    loadUrl(SPOTIFY_LOGIN_URL)
                                }.also { webView = it }
                            },
                        )

                        if (progress in 1..95) {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.TopEnd).padding(14.dp).size(22.dp),
                                strokeWidth = 2.5.dp,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    QtGlassBackdrop(tint = SPOTIFY_GREEN) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                QtTopBar(
                    title = "Spotify Account",
                    onBack = onBack,
                    subtitle = "Signed in on this device",
                )
            },
        ) { pad ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().readableWidth().padding(pad).navigationBarsPadding(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassCard(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        intensity = QtGlassIntensity.ELEVATED,
                        tint = SPOTIFY_GREEN,
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                IconTile(QtIcons.MusicNote, tint = SPOTIFY_GREEN, size = 56.dp)
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            settings.spotifyAccountName.ifBlank { "Spotify Account" },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Badge("Connected", color = SPOTIFY_GREEN)
                                    }
                                    Text(
                                        "On-device session active · no API key needed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            PillButton(
                                text = "Open Spotify Library & Web",
                                icon = QtIcons.OpenInNew,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onOpenSpotifyWeb,
                            )
                        }
                    }
                }

                item {
                    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), intensity = QtGlassIntensity.REGULAR) {
                        Column {
                            Row(
                                Modifier.fillMaxWidth()
                                    .pressable(scaleDown = 0.985f, onClick = {
                                        val active = hasActiveSpotifySession()
                                        scope.launch {
                                            settingsRepo.update {
                                                it.copy(
                                                    spotifyAccountConnected = active,
                                                    spotifyAccountName = if (active) it.spotifyAccountName else "",
                                                )
                                            }
                                            Toast.makeText(
                                                context,
                                                if (active) "Spotify session verified" else "Session expired — sign in again",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    })
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconTile(QtIcons.Refresh, tint = Color(0xFF4C8DFF), size = 38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text("Verify & Refresh Session", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Check whether your Spotify login session is still active",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(
                                Modifier.fillMaxWidth()
                                    .pressable(scaleDown = 0.985f, onClick = { showLoginWebView = true })
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconTile(QtIcons.AccountCircle, tint = ex.brandStart, size = 38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text("Switch or Reconnect Account", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Re-open Spotify sign-in inside the app",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(
                                Modifier.fillMaxWidth()
                                    .pressable(scaleDown = 0.985f, onClick = { askDisconnect = true })
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconTile(QtIcons.Logout, tint = Color(0xFFFF5263), size = 38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text("Disconnect Spotify Account", style = MaterialTheme.typography.titleSmall, color = Color(0xFFFF5263))
                                    Text(
                                        "Clear Spotify login cookies from this device",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(QtIcons.ChevronRight, null, tint = Color(0xFFFF5263))
                            }
                        }
                    }
                }

                item {
                    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), intensity = QtGlassIntensity.SUBTLE) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(QtIcons.Shield, null, tint = SPOTIFY_GREEN, modifier = Modifier.size(22.dp))
                            Text(
                                "Privacy & playback note: your Spotify login stays inside your device WebView store. Due to Spotify DRM protection, playlists and playback open directly in the built-in edge-to-edge Spotify view without extracting raw audio files.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (askDisconnect) {
        AlertDialog(
            onDismissRequest = { askDisconnect = false },
            title = { Text("Disconnect Spotify Account?") },
            text = { Text("DUO Tube will clear Spotify session cookies from this device without affecting your YouTube login.") },
            confirmButton = {
                TextButton(onClick = {
                    askDisconnect = false
                    clearSpotifySessionCookies()
                    scope.launch {
                        settingsRepo.update { it.copy(spotifyAccountConnected = false, spotifyAccountName = "") }
                        Toast.makeText(context, "Spotify account disconnected", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Disconnect", color = Color(0xFFFF5263)) }
            },
            dismissButton = {
                TextButton(onClick = { askDisconnect = false }) { Text("Cancel") }
            },
        )
    }
}
