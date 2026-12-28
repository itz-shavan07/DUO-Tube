package com.edureminder.quicktube.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.ThemeAccent
import com.edureminder.quicktube.core.model.ThemeMode
import com.edureminder.quicktube.core.model.VideoEndMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.dsl.module

/**
 * App settings in a Preferences DataStore. Each platform opens the store in its own place and says where downloads go
 * by default (Android: Download/DUO; desktop: ~/Downloads/QuickTube).
 */
class SettingsDataSource(private val dataStore: DataStore<Preferences>, val defaultDownloadDir: String) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val amoled = booleanPreferencesKey("amoled")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val dir = stringPreferencesKey("download_dir")
        val wifiTasks = intPreferencesKey("max_wifi")
        val mobileTasks = intPreferencesKey("max_mobile")
        val speed = intPreferencesKey("speed_limit")
        val mobileData = booleanPreferencesKey("mobile_data")
        val nProgress = booleanPreferencesKey("n_progress")
        val nCompleted = booleanPreferencesKey("n_completed")
        val nRecommended = booleanPreferencesKey("n_recommended")
        val nTools = booleanPreferencesKey("n_tools")
        val toolbar = booleanPreferencesKey("toolbar")
        val pin = stringPreferencesKey("vault_pin")
        val language = stringPreferencesKey("language")
        val region = stringPreferencesKey("region")
        val playbackSpeed = floatPreferencesKey("playback_speed")
        val onboarded = booleanPreferencesKey("onboarded")
        val analytics = booleanPreferencesKey("analytics")
        val playHistory = booleanPreferencesKey("play_history")
        val resume = booleanPreferencesKey("resume_playback")
        val seekStep = intPreferencesKey("seek_step")
        val holdSpeed = floatPreferencesKey("hold_speed")
        val gBrightness = booleanPreferencesKey("g_brightness")
        val gVolume = booleanPreferencesKey("g_volume")
        val gSeek = booleanPreferencesKey("g_seek")
        val gHold = booleanPreferencesKey("g_hold")
        val gDoubleTap = booleanPreferencesKey("g_double_tap")
        val endMode = stringPreferencesKey("video_end_mode")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val autoSubtitles = booleanPreferencesKey("auto_subtitles")
        val saveSubtitles = booleanPreferencesKey("save_subtitles")
        val defaultQuality = stringPreferencesKey("default_quality")
        val sponsorBlock = booleanPreferencesKey("sponsor_block")
        val pinnedFolders = stringPreferencesKey("pinned_folders")
        val backgroundPlay = booleanPreferencesKey("background_play")
        val autoPip = booleanPreferencesKey("auto_pip")
        val autoplayNext = booleanPreferencesKey("autoplay_next")
        val showTrending = booleanPreferencesKey("show_trending")
        val captionStyle = stringPreferencesKey("caption_style")
        val dismissedClipboardUrl = stringPreferencesKey("dismissed_clipboard_url")
        val screenshotProtection = booleanPreferencesKey("screenshot_protection")
        val vaultAutoLock = booleanPreferencesKey("vault_auto_lock")
        val vaultBiometric = booleanPreferencesKey("vault_biometric")
        val vaultFailedAttempts = intPreferencesKey("vault_failed_attempts")
        val vaultLockoutUntil = androidx.datastore.preferences.core.longPreferencesKey("vault_lockout_until")
        val equalizerSettings = stringPreferencesKey("equalizer_settings")
        val appLockEnabled = booleanPreferencesKey("app_lock_enabled")
        val appLockTimeoutSec = intPreferencesKey("app_lock_timeout_sec")
        val browserSearchEngine = stringPreferencesKey("browser_search_engine")
        val glassStyle = stringPreferencesKey("glass_style")
        val cornerStyle = stringPreferencesKey("corner_style")
        val dockStyle = stringPreferencesKey("dock_style")
        val iconStyle = stringPreferencesKey("icon_style")
        val ambientGlow = booleanPreferencesKey("ambient_glow")
        val ytConnected = booleanPreferencesKey("yt_account_connected")
        val ytName = stringPreferencesKey("yt_account_name")
        val ytHandle = stringPreferencesKey("yt_account_handle")
        val ytAvatar = stringPreferencesKey("yt_account_avatar")
        val ytFeedEnabled = booleanPreferencesKey("yt_account_feed_enabled")
        val vaultEncryptFiles = booleanPreferencesKey("vault_encrypt_files")
        val vaultAuthMode = stringPreferencesKey("vault_auth_mode")
        val vaultRecoveryHash = stringPreferencesKey("vault_recovery_hash")
        val vaultSecurityQuestion = stringPreferencesKey("vault_security_question")
        val vaultSecurityAnswerHash = stringPreferencesKey("vault_security_answer_hash")
        val animationIntensity = stringPreferencesKey("animation_intensity")
        val musicDataSaverVibes = booleanPreferencesKey("music_data_saver_vibes")
        val musicFloatingComments = booleanPreferencesKey("music_floating_comments")
        val musicAudioQuality = stringPreferencesKey("music_audio_quality")
        val spotifyConnected = booleanPreferencesKey("spotify_account_connected")
        val spotifyName = stringPreferencesKey("spotify_account_name")
    }

    val settings: Flow<AppSettings> = dataStore.data.map(::settingsFrom)

    suspend fun current(): AppSettings = settings.first()

    /** Persist a dismissed clipboard suggestion across app restarts. */
    suspend fun dismissedClipboardUrl(): String? = dataStore.data.first()[K.dismissedClipboardUrl]

    suspend fun setDismissedClipboardUrl(url: String?) {
        dataStore.edit { p -> if (url == null) p.remove(K.dismissedClipboardUrl) else p[K.dismissedClipboardUrl] = url }
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { p ->
            val old = settingsFrom(p)
            val s = transform(old)
            p[K.theme] = s.themeMode.name
            p[K.accent] = s.accent.name
            p[K.amoled] = s.amoled
            p[K.dynamic] = s.dynamicColor
            p[K.dir] = s.downloadDir
            p[K.wifiTasks] = s.maxTasksWifi
            p[K.mobileTasks] = s.maxTasksMobile
            p[K.speed] = s.speedLimitKbps
            p[K.mobileData] = s.allowMobileData
            p[K.nProgress] = s.notifyProgress
            p[K.nCompleted] = s.notifyCompleted
            p[K.nRecommended] = s.notifyRecommended
            p[K.nTools] = s.notifyTools
            p[K.toolbar] = s.toolbarNotification
            if (s.vaultPin == null) p.remove(K.pin) else p[K.pin] = s.vaultPin!!
            p[K.language] = s.language
            p[K.region] = s.contentRegion
            p[K.playbackSpeed] = s.playbackSpeed
            p[K.onboarded] = s.onboarded
            p[K.analytics] = s.analyticsEnabled
            p[K.playHistory] = s.playHistory
            p[K.resume] = s.resumePlayback
            p[K.seekStep] = s.seekStepSec
            p[K.holdSpeed] = s.holdSpeed
            p[K.gBrightness] = s.gestureBrightness
            p[K.gVolume] = s.gestureVolume
            p[K.gSeek] = s.gestureSeek
            p[K.gHold] = s.gestureHoldSpeed
            p[K.gDoubleTap] = s.gestureDoubleTap
            p[K.endMode] = s.videoEndMode.name
            p[K.keepScreenOn] = s.keepScreenOn
            p[K.autoSubtitles] = s.autoSubtitles
            p[K.saveSubtitles] = s.saveSubtitles
            p[K.defaultQuality] = s.defaultQuality
            p[K.sponsorBlock] = s.sponsorBlock
            p[K.pinnedFolders] = s.pinnedFolders.joinToString(",")
            p[K.backgroundPlay] = s.backgroundPlay
            p[K.autoPip] = s.autoPip
            p[K.autoplayNext] = s.autoplayNext
            p[K.showTrending] = s.showTrending
            p[K.captionStyle] = s.captionStyle.encode()
            p[K.screenshotProtection] = s.screenshotProtection
            p[K.vaultAutoLock] = s.vaultAutoLockOnBackground
            p[K.vaultBiometric] = s.vaultBiometricEnabled
            p[K.vaultFailedAttempts] = s.vaultFailedAttempts
            p[K.vaultLockoutUntil] = s.vaultLockoutUntilMs
            p[K.equalizerSettings] = s.equalizerSettings.encode()
            p[K.appLockEnabled] = s.appLockEnabled
            p[K.appLockTimeoutSec] = s.appLockTimeoutSec.coerceIn(0, 3600)
            p[K.browserSearchEngine] = s.browserSearchEngine.name
            p[K.glassStyle] = s.glassStyle.name
            p[K.cornerStyle] = s.cornerStyle.name
            p[K.dockStyle] = s.dockStyle.name
            p[K.iconStyle] = s.iconStyle.name
            p[K.ambientGlow] = s.ambientGlow
            p[K.ytConnected] = s.youtubeAccountConnected
            p[K.ytName] = s.youtubeAccountName
            p[K.ytHandle] = s.youtubeAccountHandle
            p[K.ytAvatar] = s.youtubeAccountAvatar
            p[K.ytFeedEnabled] = s.youtubeAccountFeedEnabled
            p[K.vaultEncryptFiles] = s.vaultEncryptFiles
            p[K.vaultAuthMode] = s.vaultAuthMode.name
            if (s.vaultRecoveryHash == null) p.remove(K.vaultRecoveryHash) else p[K.vaultRecoveryHash] = s.vaultRecoveryHash!!
            p[K.vaultSecurityQuestion] = s.vaultSecurityQuestion
            if (s.vaultSecurityAnswerHash == null) p.remove(K.vaultSecurityAnswerHash) else p[K.vaultSecurityAnswerHash] = s.vaultSecurityAnswerHash!!
            p[K.animationIntensity] = s.animationIntensity.name
            p[K.musicDataSaverVibes] = s.musicDataSaverVibes
            p[K.musicFloatingComments] = s.musicFloatingComments
            p[K.musicAudioQuality] = s.musicAudioQuality
            p[K.spotifyConnected] = s.spotifyAccountConnected
            p[K.spotifyName] = s.spotifyAccountName
        }
    }

    private fun settingsFrom(p: Preferences) = AppSettings(
        themeMode = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        accent = p[K.accent]?.let { runCatching { ThemeAccent.valueOf(it) }.getOrNull() } ?: ThemeAccent.MINT,
        amoled = p[K.amoled] ?: false,
        dynamicColor = p[K.dynamic] ?: false,
        downloadDir = p[K.dir] ?: defaultDownloadDir,
        maxTasksWifi = p[K.wifiTasks] ?: 4,
        maxTasksMobile = p[K.mobileTasks] ?: 2,
        speedLimitKbps = p[K.speed] ?: 0,
        allowMobileData = p[K.mobileData] ?: true,
        notifyProgress = p[K.nProgress] ?: true,
        notifyCompleted = p[K.nCompleted] ?: true,
        notifyRecommended = p[K.nRecommended] ?: true,
        notifyTools = p[K.nTools] ?: true,
        toolbarNotification = p[K.toolbar] ?: false,
        vaultPin = p[K.pin],
        language = p[K.language] ?: "en",
        contentRegion = p[K.region] ?: "",
        playbackSpeed = p[K.playbackSpeed] ?: 1f,
        onboarded = p[K.onboarded] ?: false,
        analyticsEnabled = p[K.analytics] ?: false,
        playHistory = p[K.playHistory] ?: true,
        resumePlayback = p[K.resume] ?: true,
        seekStepSec = p[K.seekStep] ?: 10,
        holdSpeed = p[K.holdSpeed] ?: 2f,
        gestureBrightness = p[K.gBrightness] ?: true,
        gestureVolume = p[K.gVolume] ?: true,
        gestureSeek = p[K.gSeek] ?: true,
        gestureHoldSpeed = p[K.gHold] ?: true,
        gestureDoubleTap = p[K.gDoubleTap] ?: true,
        videoEndMode = p[K.endMode]?.let { runCatching { VideoEndMode.valueOf(it) }.getOrNull() } ?: VideoEndMode.REPEAT_ONE,
        keepScreenOn = p[K.keepScreenOn] ?: true,
        autoSubtitles = p[K.autoSubtitles] ?: true,
        saveSubtitles = p[K.saveSubtitles] ?: true,
        defaultQuality = p[K.defaultQuality] ?: "ASK",
        sponsorBlock = p[K.sponsorBlock] ?: true,
        pinnedFolders = p[K.pinnedFolders]?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty(),
        backgroundPlay = p[K.backgroundPlay] ?: false,
        autoPip = p[K.autoPip] ?: true,
        autoplayNext = p[K.autoplayNext] ?: true,
        showTrending = p[K.showTrending] ?: false,
        captionStyle = com.edureminder.quicktube.core.model.CaptionStyle.decode(p[K.captionStyle]),
        screenshotProtection = p[K.screenshotProtection] ?: false,
        vaultAutoLockOnBackground = p[K.vaultAutoLock] ?: true,
        vaultBiometricEnabled = p[K.vaultBiometric] ?: false,
        vaultFailedAttempts = p[K.vaultFailedAttempts] ?: 0,
        vaultLockoutUntilMs = p[K.vaultLockoutUntil] ?: 0L,
        equalizerSettings = com.edureminder.quicktube.core.model.EqualizerSettings.decode(p[K.equalizerSettings]),
        appLockEnabled = p[K.appLockEnabled] ?: false,
        appLockTimeoutSec = (p[K.appLockTimeoutSec] ?: 0).coerceIn(0, 3600),
        browserSearchEngine = p[K.browserSearchEngine]?.let {
            runCatching { com.edureminder.quicktube.core.model.SearchEngine.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.SearchEngine.DUCKDUCKGO,
        glassStyle = p[K.glassStyle]?.let {
            runCatching { com.edureminder.quicktube.core.model.GlassStyle.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.GlassStyle.LIQUID,
        cornerStyle = p[K.cornerStyle]?.let {
            runCatching { com.edureminder.quicktube.core.model.CornerStyle.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.CornerStyle.ROUNDED,
        dockStyle = p[K.dockStyle]?.let {
            runCatching { com.edureminder.quicktube.core.model.DockStyle.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.DockStyle.FLOATING_PILL,
        iconStyle = p[K.iconStyle]?.let {
            runCatching { com.edureminder.quicktube.core.model.IconStylePreference.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.IconStylePreference.GLASS_WELL,
        ambientGlow = p[K.ambientGlow] ?: true,
        youtubeAccountConnected = p[K.ytConnected] ?: false,
        youtubeAccountName = p[K.ytName] ?: "",
        youtubeAccountHandle = p[K.ytHandle] ?: "",
        youtubeAccountAvatar = p[K.ytAvatar] ?: "",
        youtubeAccountFeedEnabled = p[K.ytFeedEnabled] ?: true,
        vaultEncryptFiles = p[K.vaultEncryptFiles] ?: true,
        vaultAuthMode = p[K.vaultAuthMode]?.let {
            runCatching { com.edureminder.quicktube.core.model.VaultAuthMode.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.VaultAuthMode.PIN,
        vaultRecoveryHash = p[K.vaultRecoveryHash],
        vaultSecurityQuestion = p[K.vaultSecurityQuestion] ?: "",
        vaultSecurityAnswerHash = p[K.vaultSecurityAnswerHash],
        animationIntensity = p[K.animationIntensity]?.let {
            runCatching { com.edureminder.quicktube.core.model.AnimationIntensity.valueOf(it) }.getOrNull()
        } ?: com.edureminder.quicktube.core.model.AnimationIntensity.NORMAL,
        musicDataSaverVibes = p[K.musicDataSaverVibes] ?: false,
        musicFloatingComments = p[K.musicFloatingComments] ?: true,
        musicAudioQuality = p[K.musicAudioQuality] ?: "STANDARD",
        spotifyAccountConnected = p[K.spotifyConnected] ?: false,
        spotifyAccountName = p[K.spotifyName] ?: "",
    )
}

val datastoreModule = module {
    single { createSettingsDataSource(this) }
}

internal expect fun createSettingsDataSource(scope: org.koin.core.scope.Scope): SettingsDataSource
