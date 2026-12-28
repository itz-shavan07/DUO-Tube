package com.edureminder.quicktube

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import com.edureminder.quicktube.core.playerui.PipState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.edureminder.quicktube.core.common.Permissions
import com.edureminder.quicktube.core.common.Urls
import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.media.PlayerController
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.ThemeMode
import com.edureminder.quicktube.core.navigation.DownloadingRoute
import com.edureminder.quicktube.core.navigation.LibraryRoute
import com.edureminder.quicktube.core.navigation.PlayerRoute
import com.edureminder.quicktube.navigation.AppNavHost
import com.edureminder.quicktube.core.navigation.VideoRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import com.edureminder.quicktube.navigation.UrlRouter
import com.edureminder.quicktube.ui.AppTheme
import com.edureminder.quicktube.feature.settings.LaunchUpdateChecker
import com.edureminder.quicktube.ui.isDark
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val settings: SettingsRepository by inject()
    private val router: UrlRouter by inject()
    private val sheet: DownloadSheetController by inject()
    private val player: PlayerController by inject()
    private var pendingIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        player.connect()
        if (savedInstanceState == null) pendingIntent = intent
        setContent {
            val loadedSettings by settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = loadedSettings
            if (s == null) {
                // Keep a blank themed surface until DataStore emits so protected content never flashes on cold start.
                AppTheme(AppSettings()) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                }
                return@setContent
            }

            var showWelcome by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                val current = settings.current()
                if (!current.onboarded && savedInstanceState == null) {
                    showWelcome = true
                    delay(700)
                    showWelcome = false
                    settings.update { it.copy(onboarded = true) }
                }
            }
            val nav = rememberNavController()
            val dark = s.isDark()
            // Again after rotation too (full-screen video): it resets the bars' style.
            val orientation = androidx.compose.ui.platform.LocalConfiguration.current.orientation
            DisposableEffect(dark, orientation) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            DisposableEffect(s.screenshotProtection) {
                if (s.screenshotProtection) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose {}
            }

            val currentSettings by rememberUpdatedState(s)
            var appLockLocked by rememberSaveable { mutableStateOf(s.appLockEnabled && !s.vaultPin.isNullOrBlank()) }
            var unlockedOnceThisSession by rememberSaveable { mutableStateOf(!(s.appLockEnabled && !s.vaultPin.isNullOrBlank())) }
            var backgroundedAtMs by rememberSaveable { mutableStateOf(0L) }
            val currentBgAt by rememberUpdatedState(backgroundedAtMs)

            androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                backgroundedAtMs = System.currentTimeMillis()
            }
            androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) {
                val latest = currentSettings
                if (com.edureminder.quicktube.core.common.SecurityValidators.shouldLockOnResume(
                        enabled = latest.appLockEnabled,
                        hasPin = !latest.vaultPin.isNullOrBlank(),
                        backgroundedAtMs = currentBgAt,
                        timeoutSec = latest.appLockTimeoutSec,
                        nowMs = System.currentTimeMillis(),
                    )
                ) {
                    appLockLocked = true
                }
            }
            LaunchedEffect(s.appLockEnabled, s.vaultPin) {
                if (!s.appLockEnabled || s.vaultPin.isNullOrBlank()) {
                    appLockLocked = false
                    unlockedOnceThisSession = true
                }
            }

            val mustShowLock = s.appLockEnabled && !s.vaultPin.isNullOrBlank() && appLockLocked
            AppTheme(s) {
                LaunchUpdateChecker(BuildConfig.VERSION_NAME)
                // Back on the first screen: leave like the home button would. Handled here (registered before the
                // screens' own handlers, so it only runs when none of them does), Android has no back gesture left to
                // animate with its shrinking "back to home" card.
                androidx.activity.compose.BackHandler { moveTaskToBack(true) }
                Box(Modifier.fillMaxSize()) {
                    if (unlockedOnceThisSession) {
                        AppNavHost(nav)
                    }
                    if (showWelcome && !mustShowLock) WelcomeScreen()
                    if (mustShowLock) {
                        com.edureminder.quicktube.ui.AppLockOverlay(
                            settings = s,
                            settingsRepo = settings,
                            onUnlock = {
                                appLockLocked = false
                                unlockedOnceThisSession = true
                                backgroundedAtMs = System.currentTimeMillis()
                            },
                        )
                    }
                }
            }
            LaunchedEffect(pendingIntent, mustShowLock) {
                if (mustShowLock) return@LaunchedEffect
                val i = pendingIntent ?: return@LaunchedEffect
                pendingIntent = null
                // Expanded from the floating window: the video's page if it's still open, else the full player.
                if (i.getStringExtra("open") == "expand") {
                    val d = nav.currentDestination
                    if (d?.hasRoute(VideoRoute::class) != true && d?.hasRoute(PlayerRoute::class) != true) nav.navigate(PlayerRoute) { launchSingleTop = true }
                    return@LaunchedEffect
                }
                handleIntent(i) { route -> nav.navigate(route) { launchSingleTop = true } }
            }
        }
    }

    // PiP is entered only through the explicit player control now. Avoid surprise floating windows on app exit.

    override fun onStop() {
        super.onStop()
        // Left the app from a video without picture-in-picture: pause it unless Settings → Player → Background play is on.
        if (!isChangingConfigurations && !PipState.floating.value && PipState.videoOnScreen.value && !player.prefs.backgroundPlay) player.pause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingIntent = intent
    }

    private fun handleIntent(intent: Intent, navigate: (Any) -> Unit) {
        // Several links shared at once (or "Bulk download" from a share): the bulk screen with them filled in.
        intent.getStringExtra(EXTRA_BULK)?.let { text ->
            val links = Urls.extractUrls(text)
            if (links.isEmpty()) {
                navigate(com.edureminder.quicktube.core.navigation.BulkRoute(text))
            } else {
                val safe = links.filterNot(AdultContentFilter::isBlockedUrlOrText)
                if (safe.isEmpty()) {
                    Toast.makeText(this, AdultContentFilter.BLOCKED_MESSAGE, Toast.LENGTH_LONG).show()
                } else {
                    if (safe.size < links.size) Toast.makeText(this, "Some links were blocked by DUO Safe Browsing", Toast.LENGTH_SHORT).show()
                    navigate(com.edureminder.quicktube.core.navigation.BulkRoute(safe.joinToString("\n")))
                }
            }
            return
        }
        intent.getStringExtra("open")?.let { open ->
            when {
                open == "downloads" -> navigate(DownloadingRoute)
                open == "player" -> navigate(PlayerRoute)
                open.startsWith("play:") -> navigate(LibraryRoute)
            }
            return
        }
        val url = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> Urls.extractUrl(intent.getStringExtra(Intent.EXTRA_TEXT))
            else -> null
        } ?: return
        // Shared text or the share popup's fallback means "download this"; a tapped YouTube link just opens it.
        val pasted = intent.action == Intent.ACTION_SEND || intent.getBooleanExtra(EXTRA_SHOW_SHEET, false)
        navigate(if (pasted) router.routeForPasted(url) else router.routeFor(url))
    }

    companion object {
        const val EXTRA_SHOW_SHEET = "show_sheet"
        const val EXTRA_BULK = "bulk_links"
    }
}

@Composable
private fun WelcomeScreen() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(com.edureminder.quicktube.R.raw.resso))
            val progress by animateLottieCompositionAsState(composition, iterations = 1)
            LottieAnimation(composition = composition, progress = { progress }, modifier = Modifier.size(160.dp))
            Text("Welcome to DUO Tube", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 20.dp))
            Text("Your media, with privacy in mind", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
