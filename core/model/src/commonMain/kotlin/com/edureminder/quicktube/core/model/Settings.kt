package com.edureminder.quicktube.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Accent palettes the user can pick in Settings → Appearance. */
enum class ThemeAccent(val label: String) {
    MINT("Mint"),
    OCEAN("Ocean"),
    VIOLET("Violet"),
    SUNSET("Sunset"),
    ROSE("Rose"),
    LIME("Lime"),
    GOLD("Gold"),
    MIDNIGHT("Midnight"),
    CRIMSON("Crimson"),
    AURORA("Aurora"),
    SAKURA("Sakura"),
    TITANIUM("Titanium"),
}

enum class GlassStyle(val label: String) {
    LIQUID("Liquid Glass"),
    CRYSTAL("Crystal"),
    PURE("Pure"),
}

enum class CornerStyle(val label: String) {
    ROUNDED("Rounded"),
    BALANCED("Balanced"),
    COMPACT("Compact"),
}

enum class DockStyle(val label: String) {
    FLOATING_PILL("Floating Pill"),
    SLIM_DOCK("Slim Dock"),
}

enum class IconStylePreference(val label: String) {
    GLASS_WELL("Glass Well"),
    MINIMAL("Minimal"),
}

enum class VaultAuthMode(val label: String) {
    PIN("4-Digit PIN"),
    PATTERN("Pattern Lock"),
    NUMERIC("Numeric Code"),
    PASSWORD("Password"),
}

enum class AnimationIntensity(val label: String) {
    NORMAL("Normal"),
    SUBTLE("Subtle"),
    REDUCED("Reduced / Off"),
}

/** What the player does when a video ends (Settings → Player, and the player's own mode menu). */
enum class VideoEndMode(val label: String) {
    REPEAT_ALL("Play the next video"), AUTOPLAY_OFF("Stop"), REPEAT_ONE("Repeat the video"), SHUFFLE("Play a random video")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: ThemeAccent = ThemeAccent.MINT,
    /** Pure black backgrounds in dark mode (saves battery on OLED screens). */
    val amoled: Boolean = false,
    /** Wallpaper-based colours on Android 12+. */
    val dynamicColor: Boolean = false,
    val downloadDir: String = "",
    val maxTasksWifi: Int = 4,
    val maxTasksMobile: Int = 2,
    /** KB/s, 0 = unlimited. */
    val speedLimitKbps: Int = 0,
    val allowMobileData: Boolean = true,
    val notifyProgress: Boolean = true,
    val notifyCompleted: Boolean = true,
    val notifyRecommended: Boolean = true,
    val notifyTools: Boolean = true,
    val toolbarNotification: Boolean = false,
    val vaultPin: String? = null,
    val language: String = "en",
    val contentRegion: String = "",
    /** Speed every video starts at (Settings → Player). */
    val playbackSpeed: Float = 1f,
    /** Remember where each video was left (capped list), for resuming and progress bars. */
    val playHistory: Boolean = true,
    /** Reopening a video continues where it was closed. Needs [playHistory]. */
    val resumePlayback: Boolean = true,
    /** Seconds a double tap (and the ±10s buttons) skips. */
    val seekStepSec: Int = 10,
    /** Speed while a finger holds the video. */
    val holdSpeed: Float = 2f,
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gestureSeek: Boolean = true,
    val gestureHoldSpeed: Boolean = true,
    val gestureDoubleTap: Boolean = true,
    val videoEndMode: VideoEndMode = VideoEndMode.REPEAT_ONE,
    val keepScreenOn: Boolean = true,
    /** Saved subtitle files turn on by themselves in the offline player. */
    val autoSubtitles: Boolean = true,
    /** YouTube downloads keep their captions beside the video (.srt). */
    val saveSubtitles: Boolean = true,
    /** The format the download sheet starts on: "ASK" (about 720p), "P360", "P720", "P1080", "BEST", "AUDIO", "MP3". */
    val defaultQuality: String = "ASK",
    /** Skip sponsor segments, intros and self-promotion in YouTube videos (SponsorBlock, community-made). */
    val sponsorBlock: Boolean = true,
    /** Legacy folder ids (kept for safe settings compatibility). */
    val pinnedFolders: List<Long> = emptyList(),
    /** A video's sound keeps playing after leaving the app when it doesn't go to picture-in-picture. */
    val backgroundPlay: Boolean = false,
    /** Leaving a playing video (back or home) keeps it going in a picture-in-picture window. */
    val autoPip: Boolean = true,
    /** Online videos: play the next suggested video when one ends (the player's autoplay switch). */
    val autoplayNext: Boolean = true,
    /** The "Trending now" row on the Download tab's home page (off unless turned on in Settings). */
    val showTrending: Boolean = false,
    val onboarded: Boolean = false,
    /** Crash reports + anonymous usage stats (official builds only). */
    val analyticsEnabled: Boolean = false,
    /** How captions look in the players. */
    val captionStyle: CaptionStyle = CaptionStyle(),
    /** Block screenshots and recents preview across the whole app (FLAG_SECURE). Vault is always protected. */
    val screenshotProtection: Boolean = false,
    /** Lock Vault automatically when the app moves to the background. */
    val vaultAutoLockOnBackground: Boolean = true,
    /** Allow unlocking Vault using device biometric / screen lock credentials. */
    val vaultBiometricEnabled: Boolean = false,
    /** Persistent count of consecutive wrong Vault PIN entries for brute-force lockout. */
    val vaultFailedAttempts: Int = 0,
    /** Epoch ms until which Vault PIN entry is temporarily locked after repeated failures. */
    val vaultLockoutUntilMs: Long = 0L,
    /** Saved music player equalizer preset, per-band levels (mB), and bass boost strength (0..1000). */
    val equalizerSettings: EqualizerSettings = EqualizerSettings(),
    /** Lock the entire app with the Vault credential / biometrics on launch and after background timeout. */
    val appLockEnabled: Boolean = false,
    /** Seconds spent in background before App Lock re-engages (0 = immediately). */
    val appLockTimeoutSec: Int = 0,
    /** Search engine used when typing queries in the built-in browser address bar. */
    val browserSearchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    /** Liquid Glass environment rendering mode. */
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    /** Global card/pill corner radius preset. */
    val cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    /** Floating bottom navigation dock geometry. */
    val dockStyle: DockStyle = DockStyle.FLOATING_PILL,
    /** Default presentation for QtIconButton actions. */
    val iconStyle: IconStylePreference = IconStylePreference.GLASS_WELL,
    /** Living ambient color-mesh glow behind frosted Liquid Glass surfaces. */
    val ambientGlow: Boolean = true,
    /** Whether a signed-in Google/YouTube WebView session is active on-device. */
    val youtubeAccountConnected: Boolean = false,
    /** Signed-in YouTube channel display name cached from InnerTube account_menu. */
    val youtubeAccountName: String = "",
    /** Signed-in YouTube @handle cached from InnerTube account_menu. */
    val youtubeAccountHandle: String = "",
    /** Signed-in YouTube channel avatar URL. */
    val youtubeAccountAvatar: String = "",
    /** Prefer personalized YouTube Account Feed (FEwhat_to_watch) when connected. */
    val youtubeAccountFeedEnabled: Boolean = true,
    /** Encrypt newly vaulted files at rest using hardware-backed security. */
    val vaultEncryptFiles: Boolean = true,
    /** Active Vault / App Lock credential mode. */
    val vaultAuthMode: VaultAuthMode = VaultAuthMode.PIN,
    /** Salted hash of the 16-character Vault recovery key. */
    val vaultRecoveryHash: String? = null,
    /** Optional recovery security question configured by user. */
    val vaultSecurityQuestion: String = "",
    /** Salted hash of normalized security question answer. */
    val vaultSecurityAnswerHash: String? = null,
    /** App-wide micro-animation intensity preset. */
    val animationIntensity: AnimationIntensity = AnimationIntensity.NORMAL,
    /** Data Saver mode for Music Vibes: static artwork instead of animated backdrop. */
    val musicDataSaverVibes: Boolean = false,
    /** Show subtle floating listener comment pills in the Music Vibes feed. */
    val musicFloatingComments: Boolean = true,
    /** Preferred music streaming/download quality ("DATA_SAVER", "STANDARD", "HIGH"). */
    val musicAudioQuality: String = "STANDARD",
    /** Whether a signed-in Spotify WebView session is active on-device. */
    val spotifyAccountConnected: Boolean = false,
    /** Display name detected locally from Spotify WebView session (optional). */
    val spotifyAccountName: String = "",
)

/** Search engine choices for the built-in browser address bar. */
enum class SearchEngine(val label: String, val baseUrl: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?kp=1&q="),
    BRAVE("Brave Search", "https://search.brave.com/search?safesearch=strict&q="),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?prfe=default&query="),
    GOOGLE("Google", "https://www.google.com/search?safe=active&q="),
    ;

    fun searchUrl(query: String): String = baseUrl + java.net.URLEncoder.encode(query, Charsets.UTF_8.name())
}

/** Saved equalizer state: [presetIndex] is -1 when custom bands are adjusted. */
data class EqualizerSettings(
    val enabled: Boolean = false,
    val presetIndex: Int = -1,
    val bandLevels: List<Int> = emptyList(),
    val bassStrength: Int = 0,
) {
    /** "enabled|presetIndex|band0,band1,...|bassStrength" */
    fun encode(): String = listOf(
        enabled.toString(),
        presetIndex.toString(),
        bandLevels.joinToString(","),
        bassStrength.coerceIn(0, 1000).toString(),
    ).joinToString("|")

    companion object {
        fun decode(raw: String?): EqualizerSettings {
            val parts = raw?.split('|') ?: return EqualizerSettings()
            return EqualizerSettings(
                enabled = parts.getOrNull(0)?.toBooleanStrictOrNull() ?: false,
                presetIndex = parts.getOrNull(1)?.toIntOrNull() ?: -1,
                bandLevels = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty(),
                bassStrength = (parts.getOrNull(3)?.toIntOrNull() ?: 0).coerceIn(0, 1000),
            )
        }
    }
}

/** Caption look: [size] scales the base text size; [position] 0 = top of the video … 1 = bottom. Colors are ARGB. */
data class CaptionStyle(
    val size: Float = 1f,
    val textColor: Long = 0xFFFFFFFF,
    val bold: Boolean = false,
    val outline: Boolean = false,
    val background: CaptionBackground = CaptionBackground.BOX,
    val backgroundColor: Long = 0xFF000000,
    val backgroundOpacity: Float = 0.6f,
    val position: Float = 1f,
) {
    /** "size|text|bold|outline|bg|bgColor|opacity|position" for storage. */
    fun encode() = listOf(size, textColor, bold, outline, background.name, backgroundColor, backgroundOpacity, position).joinToString("|")

    companion object {
        fun decode(s: String?): CaptionStyle {
            val p = s?.split('|') ?: return CaptionStyle()
            val d = CaptionStyle()
            return CaptionStyle(
                size = p.getOrNull(0)?.toFloatOrNull() ?: d.size,
                textColor = p.getOrNull(1)?.toLongOrNull() ?: d.textColor,
                bold = p.getOrNull(2)?.toBooleanStrictOrNull() ?: d.bold,
                outline = p.getOrNull(3)?.toBooleanStrictOrNull() ?: d.outline,
                background = p.getOrNull(4)?.let { runCatching { CaptionBackground.valueOf(it) }.getOrNull() } ?: d.background,
                backgroundColor = p.getOrNull(5)?.toLongOrNull() ?: d.backgroundColor,
                backgroundOpacity = p.getOrNull(6)?.toFloatOrNull() ?: d.backgroundOpacity,
                position = p.getOrNull(7)?.toFloatOrNull() ?: d.position,
            )
        }
    }
}

/** Behind the caption text: nothing, a rounded box, or a soft band fading out at the sides. */
enum class CaptionBackground { NONE, BOX, GRADIENT }

/** The Sites entry for the app's own YouTube (the Home screen's YouTube tab), shown as recommended. */
const val BUILT_IN_YOUTUBE_URL = "quicktube://youtube"

data class Site(
    val id: Long = 0,
    val name: String,
    val url: String,
    val builtIn: Boolean = false,
    val position: Int = 0,
)

data class HistoryEntry(
    val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

data class Bookmark(
    val id: Long = 0,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Where a played video was left. [key] is the file path for local files, the page URL for online videos. */
data class PlayHistoryEntry(
    val key: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val openedAt: Long,
    val thumbnail: String? = null,
    val uploader: String? = null,
) {
    /** The online video this entry is about ("web:" / "music:" prefixes removed); null for files. */
    val pageUrl: String? get() = key.removePrefix("web:").removePrefix("music:").takeIf { it.startsWith("http") }
    /** How far it was watched, 0..1 (0 when the length isn't known). */
    val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/** A video saved with "Watch later". */
data class SavedVideo(
    val url: String,
    val title: String,
    val thumbnail: String?,
    val uploader: String,
    val durationSec: Long,
    val savedAt: Long = System.currentTimeMillis(),
)
