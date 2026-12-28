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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.edureminder.quicktube.core.data.YouTubeAccountRepository
import com.edureminder.quicktube.core.data.YouTubeAccountState
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.ui.Avatar
import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val YOUTUBE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26app%3Dm%26hl%3Den%26next%3Dhttps%253A%252F%252Fm.youtube.com%252F"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeConnectScreen(onBack: () -> Unit) {
    val repo = koinInject<YouTubeAccountRepository>()
    val state by repo.state.collectAsStateWithLifecycle(YouTubeAccountState())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ex = LocalQtExtras.current

    var verifying by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    var askDisconnect by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(YOUTUBE_LOGIN_URL) }
    var progress by remember { mutableIntStateOf(0) }
    var signInWindow by remember { mutableStateOf<WebView?>(null) }
    val signInWindows = remember(context) { SignInWindows(context) { signInWindow = it } }

    fun completeSessionDetection() {
        if (verifying) return
        verifying = true
        scope.launch {
            CookieManager.getInstance().flush()
            delay(450L)
            val ok = repo.refreshProfile()
            verifying = false
            if (ok) {
                Toast.makeText(context, "YouTube account connected", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(state.connected) {
        if (!state.connected && repo.hasSession()) {
            completeSessionDetection()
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

    if (!state.connected) {
        BackHandler {
            val w = webView
            if (w != null && w.canGoBack()) w.goBack() else onBack()
        }

        QtGlassBackdrop(tint = Color(0xFFFF0033)) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    QtTopBar(
                        title = "Connect YouTube",
                        onBack = onBack,
                        subtitle = if (verifying) "Syncing channel…" else "On-device HTTPS Google Sign-In",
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
                        tint = ex.brandStart,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(QtIcons.Shield, null, tint = ex.brandStart, modifier = Modifier.size(18.dp))
                            Text(
                                "Sign in with Google to unlock real YouTube recommendations & subscriptions. Your password stays inside WebView and never touches DUO Tube.",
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
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    settings.javaScriptCanOpenWindowsAutomatically = true
                                    settings.setSupportMultipleWindows(true)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) settings.safeBrowsingEnabled = true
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
                                                return
                                            }
                                            currentUrl = url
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
                                            currentUrl = url
                                            CookieManager.getInstance().flush()
                                            if (url.contains("youtube.com", ignoreCase = true) && repo.hasSession()) {
                                                completeSessionDetection()
                                            }
                                        }
                                    }
                                    loadUrl(YOUTUBE_LOGIN_URL)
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

    QtGlassBackdrop(tint = Color(0xFFFF0033)) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                QtTopBar(
                    title = "YouTube Account",
                    onBack = onBack,
                    subtitle = state.handle.ifBlank { "Personalized InnerTube active" },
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
                        tint = Color(0xFFFF0033),
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Avatar(state.avatarUrl.ifBlank { null }, size = 64)
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            state.name.ifBlank { "YouTube Account" },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Badge("Live", color = Color(0xFF2FCB7A))
                                    }
                                    if (state.handle.isNotBlank()) {
                                        Text(
                                            state.handle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            PillButton(
                                text = if (syncing) "Syncing subscriptions…" else "Sync YouTube Channels to DUO",
                                icon = QtIcons.Sync,
                                enabled = !syncing,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    syncing = true
                                    scope.launch {
                                        val count = runCatching { repo.syncSubscribedChannels() }.getOrDefault(0)
                                        syncing = false
                                        Toast.makeText(
                                            context,
                                            if (count > 0) "Synced $count channels to Subscriptions" else "No channels synced — pull down in Subscriptions or check connection",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                },
                            )
                        }
                    }
                }

                item {
                    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), intensity = QtGlassIntensity.REGULAR) {
                        Column {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                com.edureminder.quicktube.core.designsystem.IconTile(QtIcons.AutoAwesome, tint = ex.brandStart, size = 38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text("Personalized YouTube Home Feed", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Use your real signed-in recommendations on the YouTube tab",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.feedEnabled,
                                    onCheckedChange = { scope.launch { repo.setFeedEnabled(it) } },
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth()
                                    .pressable(scaleDown = 0.985f, onClick = {
                                        scope.launch {
                                            val refreshed = repo.refreshProfile()
                                            Toast.makeText(
                                                context,
                                                if (refreshed) "Session verified" else "Session expired — sign in again",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    })
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                com.edureminder.quicktube.core.designsystem.IconTile(QtIcons.Refresh, tint = Color(0xFF4C8DFF), size = 38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text("Verify & Refresh Session", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Re-check channel name, handle, and avatar",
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
                                com.edureminder.quicktube.core.designsystem.IconTile(QtIcons.Logout, tint = Color(0xFFFF5263), size = 38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text("Disconnect YouTube Account", style = MaterialTheme.typography.titleSmall, color = Color(0xFFFF5263))
                                    Text(
                                        "Clear YouTube auth cookies and switch back to on-device recommendations",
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
                            Icon(BrandIcons.YouTube, null, tint = Color(0xFFFF0033), modifier = Modifier.size(22.dp))
                            Text(
                                "Privacy guarantee: session cookies stay in your device WebView store and are only sent to https://www.youtube.com. Nothing is sent to any third-party server or analytics.",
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
            title = { Text("Disconnect YouTube Account?") },
            text = { Text("DUO Tube will remove YouTube login cookies and return the YouTube tab to private on-device recommendations.") },
            confirmButton = {
                TextButton(onClick = {
                    askDisconnect = false
                    scope.launch {
                        repo.disconnect()
                        Toast.makeText(context, "YouTube account disconnected", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Disconnect", color = Color(0xFFFF5263)) }
            },
            dismissButton = {
                TextButton(onClick = { askDisconnect = false }) { Text("Cancel") }
            },
        )
    }
}
