package com.edureminder.quicktube.feature.browser

import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.SslErrorHandler
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Spacer
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.designsystem.PillButton
import androidx.compose.foundation.background
import com.edureminder.quicktube.core.designsystem.pressable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.Urls
import com.edureminder.quicktube.core.playerui.findActivity
import com.edureminder.quicktube.core.playerui.PipState
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel



private val YT_WATCH = Regex("""youtube\.com/(watch\?|shorts/)|youtu\.be/""")

/**
 * Reports every <video> on the page (playing state, size, duration, sources) plus the page title/image.
 * Also hooks play events so a video is reported the moment it starts.
 */
private const val SNIFF_JS = """
(function(){try{
 if(!window.__qtHooked){window.__qtHooked=true; window.__qtId=Math.random().toString(36).slice(2); window.__qtTouch=0;
  ['touchstart','pointerdown','click','keydown'].forEach(function(e){document.addEventListener(e,function(ev){window.__qtTouch=Date.now();
   // A tap on a video (or its controls overlay) means the user picked that video.
   var t=ev.touches&&ev.touches[0]?ev.touches[0]:ev; if(t.clientX==null||!window.__qtSeen)return;
   window.__qtSeen.forEach(function(v){var r=v.getBoundingClientRect();
    if(t.clientX>=r.left&&t.clientX<=r.right&&t.clientY>=r.top&&t.clientY<=r.bottom)v.__qtUser=true;});},true);});
  window.__qtSeen=new Set();
  function mark(v){try{window.__qtSeen.add(v);var ua=navigator.userActivation;
   if((ua&&ua.isActive)||Date.now()-window.__qtTouch<5000)v.__qtUser=true;}catch(x){}}
  document.addEventListener('play',function(e){mark(e.target);},true);
  // Players inside shadow DOM don't send events to the document; catch them when they call play().
  try{var op=HTMLMediaElement.prototype.play;HTMLMediaElement.prototype.play=function(){mark(this);setTimeout(function(){window.__qtScan&&window.__qtScan();},300);return op.apply(this,arguments);};}catch(x){}
  ['play','playing','loadedmetadata'].forEach(function(e){document.addEventListener(e,function(){setTimeout(function(){window.__qtScan&&window.__qtScan();},250);},true);});
  setInterval(function(){window.__qtScan&&window.__qtScan();},2000);}
 window.__qtScan=function(){try{
  var vw=window.innerWidth||document.documentElement.clientWidth||0, vids=[], all=new Set();
  function walk(root){root.querySelectorAll('video').forEach(function(v){all.add(v);});
   root.querySelectorAll('*').forEach(function(el){if(el.shadowRoot)walk(el.shadowRoot);});}
  walk(document);
  if(window.__qtSeen)window.__qtSeen.forEach(function(v){if(v.isConnected&&v.tagName==='VIDEO')all.add(v);});
  // The video's own page (feeds and profiles show many videos under one address): the one post link around it.
  var POST='a[href*="/video/"],a[href*="/photo/"],a[href*="/reel/"],a[href*="/reels/"],a[href*="/p/"],a[href*="/status/"]';
  function link(v){try{var e=v;for(var i=0;i<12&&e;i++){if(e.tagName==='A'&&e.matches(POST))return e.href;
   if(e.querySelectorAll){var a=e.querySelectorAll(POST),h=new Set();a.forEach(function(x){h.add(x.href.split('?')[0]);});
    if(h.size===1)return a[0].href; if(h.size>1)return '';}
   e=e.parentElement;}}catch(x){}return '';}
  all.forEach(function(v){ if(window.__qtSeen)window.__qtSeen.add(v);
   var r=v.getBoundingClientRect(), s=[];
   if(v.currentSrc)s.push(v.currentSrc); if(v.src)s.push(v.src);
   v.querySelectorAll('source').forEach(function(x){if(x.src)s.push(x.src);});
   vids.push({s:s,u:!!v.__qtUser,p:!v.paused&&!v.ended,t:v.currentTime||0,d:isFinite(v.duration)?v.duration:-1,m:!!v.muted,l:!!v.loop,w:r.width||0,vw:vw,po:v.poster||'',k:link(v)});
  });
  function meta(p){var m=document.querySelector('meta[property="'+p+'"],meta[name="'+p+'"]');return m?m.content:null;}
  if(!vids.length&&window!==window.top)return;
  QtSniffer.report(JSON.stringify({f:window.__qtId,top:window===window.top,v:vids,t:meta('og:title')||document.title,i:meta('og:image')}));
 }catch(e){}};
 window.__qtScan();
}catch(e){}})();
"""

/**
 * For the invisible browser behind the share sheet: every video plays at volume 0 (nothing is heard) and counts
 * as started by the user, so the page's main video is detected exactly as when the user taps play.
 */
private const val SILENT_JS = """
(function(){try{
 if(window.__qtSilent)return; window.__qtSilent=true;
 function hush(v){try{v.__qtUser=true; if(v.volume!==0)v.volume=0;}catch(x){}}
 ['play','playing','volumechange','loadedmetadata'].forEach(function(e){document.addEventListener(e,function(ev){
  if(ev.target&&ev.target.tagName&&/^(VIDEO|AUDIO)$/.test(ev.target.tagName))hush(ev.target);},true);});
 try{var op=HTMLMediaElement.prototype.play;HTMLMediaElement.prototype.play=function(){hush(this);return op.apply(this,arguments);};}catch(x){}
 document.querySelectorAll('video,audio').forEach(hush);
 // Nobody can tap play on an invisible page, so start the player like the user would (silently). Many players
 // (e.g. Vimeo's) only load the video once play is pressed.
 function kick(){try{
  var vs=document.querySelectorAll('video'), playing=false;
  vs.forEach(function(v){if(!v.paused&&!v.ended)playing=true;});
  if(playing)return;
  vs.forEach(function(v){hush(v);var p=v.play();if(p&&p.catch)p.catch(function(){});});
  var b=document.querySelector('[aria-label="Play"],[aria-label^="Play video"],[data-play-button],.vp-big-play-button,.vjs-big-play-button,.ytp-large-play-button,.jw-display-icon-display,.plyr__control--overlaid');
  if(b)b.click();
 }catch(x){}}
 setTimeout(kick,800); setInterval(kick,2500);
}catch(e){}})();
"""

/** Hands the rendered page (after scripts, with the user's session) to the page parser. */
private fun grabHtml(view: WebView, vm: BrowserViewModel) {
    val url = view.url ?: return
    view.evaluateJavascript("document.documentElement.outerHTML") { quoted ->
        val html = runCatching { org.json.JSONArray("[$quoted]").getString(0) }.getOrNull() ?: return@evaluateJavascript
        vm.onPageHtml(url, html)
    }
}

/** Links to single posts / videos anywhere on the page (JSON array of strings). */
private const val COLLECT_LINKS_JS = """(function(){var s=[],seen={};document.querySelectorAll('a[href]').forEach(function(a){
var h=a.href;if(!/^https?:/.test(h))return;
var one=/\/(video|photo)\/\d+|\/(p|reel|reels|tv)\/[A-Za-z0-9_-]{5,}|\/status\/\d+|\/shorts\/[A-Za-z0-9_-]{11}|[?&]v=[A-Za-z0-9_-]{11}|\/videos?\/\d+|\/video\/x[a-z0-9]+/.test(h);
if(!one)return;var k=/[?&]v=/.test(h)?h:h.split('#')[0].split('?')[0];if(!seen[k]){seen[k]=1;s.push(k);}});return JSON.stringify(s);})()"""

/**
 * Runs fetch() inside the page so requests carry the page's own cookies, origin and TLS session —
 * used for quality lists and playlists that refuse requests from outside the browser.
 */
private class PageFetcher {
    private val pending = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.CompletableDeferred<String?>>()
    var webView: WebView? = null

    @JavascriptInterface
    fun fetchResult(id: String, text: String?) {
        if (!id.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))) return
        pending.remove(id)?.complete(text?.takeIf { it.length <= 4_000_000 })
    }

    suspend fun fetch(url: String): String? = fetchWith(url, emptyMap())

    /** [fetch] with request headers (an API that only answers its own web app). */
    suspend fun fetchWith(url: String, headers: Map<String, String>): String? {
        val safeUrl = safeBridgeHttpUrl(url)?.takeUnless(::duoBlockedUrl) ?: return null
        val safeHeaders = sanitizeBridgeHeaders(headers)
        val view = webView ?: return null
        val id = java.util.UUID.randomUUID().toString()
        val d = kotlinx.coroutines.CompletableDeferred<String?>()
        pending[id] = d
        val js = "fetch(" + org.json.JSONObject.quote(safeUrl) + ",{credentials:'include',headers:" + org.json.JSONObject(safeHeaders) + "})" +
            ".then(function(r){return r.ok?r.text():null})" +
            ".then(function(t){QtFetch.fetchResult('" + id + "',t)}).catch(function(){QtFetch.fetchResult('" + id + "',null)});"
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { view.evaluateJavascript(js, null) }
        return kotlinx.coroutines.withTimeoutOrNull(15_000) { d.await() }.also { pending.remove(id) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    startUrl: String,
    autoDownload: Boolean = false,
    onClose: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    /** Invisible and muted (behind the share sheet): no sound, no history. */
    silent: Boolean = false,
    /** Separates browser states that open the same URL (each share gets a fresh one). */
    stateKey: String = startUrl,
    /** "Download all on this page": a bulk download of these links, in a folder of this name. */
    onBulk: ((name: String, links: List<String>) -> Unit)? = null,
) {
    val vm = koinViewModel<BrowserViewModel>(key = stateKey)
    val settingsRepo = koinInject<com.edureminder.quicktube.core.data.SettingsRepository>()
    val appSettings by settingsRepo.settings.collectAsStateWithLifecycle(com.edureminder.quicktube.core.model.AppSettings())
    val fetcher = remember { PageFetcher() }
    var privateMode by remember { mutableStateOf(false) }
    var shieldEnabled by remember { mutableStateOf(true) }
    var blockedTrackers by remember { mutableIntStateOf(0) }
    var desktopMode by remember { mutableStateOf(false) }
    var mobileUserAgent by remember { mutableStateOf<String?>(null) }
    var finding by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    val currentPrivateMode by rememberUpdatedState(privateMode)
    val currentShieldEnabled by rememberUpdatedState(shieldEnabled)
    LaunchedEffect(Unit) { vm.autoDownload = autoDownload; vm.pageFetch = fetcher::fetch; vm.apiFetch = fetcher::fetchWith }
    LaunchedEffect(silent, privateMode) { vm.recordHistory = !silent && !privateMode }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val saved by vm.bookmarked.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val koinPlayer = koinInject<com.edureminder.quicktube.core.media.PlayerController>()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var editing by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    // Tapping the address edits it at once: keyboard up, the old address selected so typing replaces it.
    val addressFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(editing) { if (editing) runCatching { addressFocus.requestFocus() } }
    var menu by remember { mutableStateOf(false) }
    var showClearWebsiteData by remember { mutableStateOf(false) }
    var customView by remember { mutableStateOf<View?>(null) }
    // "Continue with Google/Facebook…" opens its sign-in page in a window of its own, shown over the page.
    var signIn by remember { mutableStateOf<WebView?>(null) }
    val signInWindows = remember { SignInWindows(context) { signIn = it } }
    val openVideo by rememberUpdatedState(onOpenVideo)

    // Pages whose address names one video that a native reader can read by itself (Dailymotion covers its
    // player with a sign-up wall in the WebView, so nothing ever plays there; Bilibili's player waits for a tap).
    val isNative = YT_WATCH.containsMatchIn(ui.url) || com.edureminder.quicktube.core.extractor.DailymotionReader.videoId(ui.url) != null ||
        com.edureminder.quicktube.core.extractor.VimeoReader.videoId(ui.url) != null ||
        com.edureminder.quicktube.core.extractor.BilibiliReader.videoId(ui.url) != null
    // Only when the user is on a video and it is playing — never on listing/home pages.
    // Instagram posts offer their photos too, so the button shows before (or without) any video playing.
    val canDownload = isNative || ui.mainVideo != null || ui.pageMedia != null ||
        com.edureminder.quicktube.core.extractor.InstagramReader.shortcode(ui.url) != null

    BackHandler {
        when {
            customView != null -> webView?.webChromeClient?.onHideCustomView()
            finding -> { finding = false; findQuery = ""; webView?.clearMatches() }
            editing -> editing = false
            webView?.canGoBack() == true -> webView?.goBack()
            else -> onClose()
        }
    }

    // Periodically re-scan the page for players that load lazily.
    LaunchedEffect(webView, ui.url) {
        while (true) {
            delay(2500)
            if (silent) webView?.evaluateJavascript(SILENT_JS, null)
            webView?.evaluateJavascript(SNIFF_JS, null)
        }
    }

    val activeHost = Urls.host(ui.url.ifBlank { startUrl }).orEmpty()
    val isInstagram = activeHost.contains("instagram.com", ignoreCase = true)
    val isSpotify = activeHost.contains("spotify.com", ignoreCase = true)
    val hideTopChrome = isInstagram || isSpotify

    QtGlassBackdrop {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val ex = LocalQtExtras.current
            if (!hideTopChrome) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                QtIconButton(QtIcons.Close, "Close", onClose, style = QtIconStyle.GLASS)
                if (editing) {
                    TextField(
                        address, { address = it },
                        Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 4.dp)
                            .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED)
                            .focusRequester(addressFocus),
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val t = address.text.trim()
                            webView?.loadUrl(if (Urls.looksLikeUrl(t)) Urls.normalize(t) else appSettings.browserSearchEngine.searchUrl(t))
                            editing = false
                        }),
                    )
                } else {
                    Row(
                        Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 4.dp)
                            .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED, tint = if (privateMode) ex.brandStart else null)
                            .pressable(scaleDown = 0.98f, onClick = { address = androidx.compose.ui.text.input.TextFieldValue(ui.url, androidx.compose.ui.text.TextRange(0, ui.url.length)); editing = true })
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (privateMode || ui.url.startsWith("https")) QtIcons.Lock else QtIcons.Public, null, Modifier.size(15.dp),
                            tint = if (privateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(ui.title.ifBlank { Urls.host(ui.url).orEmpty() }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge)
                            Text(
                                buildString {
                                    if (privateMode) append("Private · ")
                                    if (desktopMode) append("Desktop · ")
                                    append(Urls.host(ui.url).orEmpty())
                                    if (blockedTrackers > 0 && shieldEnabled) append(" · $blockedTrackers blocked")
                                },
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (privateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                QtIconButton(QtIcons.Refresh, "Reload", { webView?.reload() }, style = QtIconStyle.GLASS)
                Spacer(Modifier.size(4.dp))
                Box {
                    QtIconButton(QtIcons.MoreVert, "More", { menu = true }, style = QtIconStyle.GLASS)
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(if (desktopMode) "Desktop site: ON" else "Desktop site: OFF") }, leadingIcon = {
                            Icon(QtIcons.Public, null, tint = if (desktopMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }, onClick = {
                            desktopMode = !desktopMode
                            webView?.apply {
                                val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
                                settings.userAgentString = if (desktopMode) desktopUa else (mobileUserAgent ?: browserUserAgent(settings.userAgentString))
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                vm.userAgent = settings.userAgentString
                                reload()
                            }
                            menu = false
                        })
                        DropdownMenuItem(text = { Text("Find in page") }, leadingIcon = {
                            Icon(QtIcons.Search, null)
                        }, onClick = {
                            finding = true
                            menu = false
                        })
                        DropdownMenuItem(text = { Text(if (privateMode) "Private mode: ON" else "Private mode: OFF") }, leadingIcon = {
                            Icon(QtIcons.Lock, null, tint = if (privateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }, onClick = {
                            privateMode = !privateMode
                            if (privateMode) {
                                webView?.clearHistory()
                                webView?.clearFormData()
                                Toast.makeText(context, "Private mode enabled — history won't be saved", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Private mode disabled", Toast.LENGTH_SHORT).show()
                            }
                            menu = false
                        })
                        DropdownMenuItem(text = {
                            Text(if (shieldEnabled) "Privacy Shield: ON ($blockedTrackers)" else "Privacy Shield: OFF")
                        }, leadingIcon = {
                            Icon(QtIcons.Shield, null, tint = if (shieldEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }, onClick = {
                            shieldEnabled = !shieldEnabled
                            webView?.reload()
                            menu = false
                        })
                        DropdownMenuItem(text = { Text(if (saved) "Saved" else "Save page") }, leadingIcon = {
                            Icon(if (saved) QtIcons.Bookmark else QtIcons.BookmarkBorder, null)
                        }, onClick = { vm.toggleBookmark(); menu = false })
                        if (onBulk != null) DropdownMenuItem(text = { Text("Download all on this page") }, leadingIcon = { Icon(QtIcons.Checklist, null) }, onClick = {
                            menu = false
                            // Every post the page lists (a profile's grid, a feed, a playlist), one link each: a bulk download.
                            webView?.evaluateJavascript(COLLECT_LINKS_JS) { result ->
                                val links = runCatching {
                                    val arr = org.json.JSONArray(org.json.JSONTokener(result).nextValue() as String)
                                    (0 until arr.length()).map { arr.getString(it) }
                                }.getOrDefault(emptyList()).filter { Urls.namesOneMedia(it) }.distinct()
                                if (links.isEmpty()) Toast.makeText(context, "No videos or posts found on this page", Toast.LENGTH_SHORT).show()
                                else onBulk(ui.title.substringBefore(" | ").substringBefore(" - ").trim().take(60), links)
                            }
                        })
                        DropdownMenuItem(text = { Text("Saved pages") }, leadingIcon = { Icon(QtIcons.Collections, null) },
                            onClick = { menu = false; onOpenBookmarks() })
                        DropdownMenuItem(text = { Text("History") }, leadingIcon = { Icon(QtIcons.History, null) },
                            onClick = { menu = false; onOpenHistory() })
                        DropdownMenuItem(text = { Text("Clear website data") }, leadingIcon = { Icon(QtIcons.Lock, null) }, onClick = { menu = false; showClearWebsiteData = true })
                        DropdownMenuItem(text = { Text("Copy link") }, leadingIcon = { Icon(QtIcons.ContentCopy, null) }, onClick = {
                            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("url", ui.url))
                            menu = false
                        })
                        DropdownMenuItem(text = { Text("Share") }, leadingIcon = { Icon(QtIcons.Share, null) }, onClick = {
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, ui.url), "Share"))
                            menu = false
                        })
                        DropdownMenuItem(text = { Text("Open in browser") }, leadingIcon = { Icon(QtIcons.OpenInNew, null) }, onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ui.url))) }
                            menu = false
                        })
                    }
                }
            }
            }
            AnimatedVisibility(finding) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                        .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextField(
                        value = findQuery,
                        onValueChange = { q ->
                            findQuery = q
                            if (q.isEmpty()) webView?.clearMatches() else webView?.findAllAsync(q)
                        },
                        placeholder = { Text("Find in page") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (findQuery.isNotEmpty()) webView?.findNext(true)
                        }),
                    )
                    QtIconButton(QtIcons.ExpandMore, "Next match", { if (findQuery.isNotEmpty()) webView?.findNext(true) })
                    QtIconButton(QtIcons.Close, "Close find", { finding = false; findQuery = ""; webView?.clearMatches() })
                }
            }
            if (ui.progress in 1..99) LinearProgressIndicator(progress = { ui.progress / 100f }, modifier = Modifier.fillMaxWidth())
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        applyBrowserSettings()
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        // Safe Browsing's platform setting exists from Android 8 (API 26); minSdk is 24.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) settings.safeBrowsingEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        // Ad scripts open pop-ups/pop-unders on any tap; only real links the user tapped may open.
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(true)
                        // Sign-ins (Facebook, Instagram…) live in the WebView's own cookie store (applyBrowserSettings);
                        // QuickTube never sees passwords.
                        // Run the detector in every frame (embedded players live in iframes) from the very start.
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                            WebViewCompat.addDocumentStartJavaScript(this, SNIFF_JS, setOf("*"))
                            if (silent) WebViewCompat.addDocumentStartJavaScript(this, SILENT_JS, setOf("*"))
                        }
                        vm.userAgent = settings.userAgentString
                        mobileUserAgent = settings.userAgentString
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun report(json: String) {
                                if (json.length > 512_000) return
                                val o = runCatching { org.json.JSONObject(json) }.getOrNull() ?: return
                                fun finite(v: Double, fallback: Double = 0.0) = if (v.isFinite()) v else fallback
                                val arr = o.optJSONArray("v") ?: org.json.JSONArray()
                                val videos = (0 until minOf(arr.length(), 30)).mapNotNull { i ->
                                    val v = arr.optJSONObject(i) ?: return@mapNotNull null
                                    val srcs = v.optJSONArray("s")
                                    val sources = (0 until minOf(srcs?.length() ?: 0, 8))
                                        .mapNotNull { srcs?.optString(it)?.let(::safeBridgeHttpUrl)?.takeUnless(::duoBlockedUrl) }
                                        .distinct()
                                    if (sources.isEmpty()) return@mapNotNull null
                                    PageVideo(
                                        sources = sources,
                                        userStarted = v.optBoolean("u"),
                                        playing = v.optBoolean("p"),
                                        currentTime = finite(v.optDouble("t", 0.0)).coerceAtLeast(0.0),
                                        duration = finite(v.optDouble("d", -1.0), -1.0),
                                        muted = v.optBoolean("m"),
                                        loop = v.optBoolean("l"),
                                        width = finite(v.optDouble("w", 0.0)).coerceAtLeast(0.0),
                                        viewportWidth = finite(v.optDouble("vw", 0.0)).coerceAtLeast(0.0),
                                        poster = safeBridgeHttpUrl(v.optString("po"))?.takeUnless(::duoBlockedUrl),
                                        link = safeBridgeHttpUrl(v.optString("k"))?.takeUnless(::duoBlockedUrl),
                                    )
                                }
                                val title = o.optString("t").take(512).ifBlank { null }
                                val image = safeBridgeHttpUrl(o.optString("i"))?.takeUnless(::duoBlockedUrl)
                                val frame = safeBridgeFrameId(o.optString("f"))
                                val top = o.optBoolean("top", true)
                                post { vm.onPageReport(frame, top, videos, if (top) title else null, if (top) image else null) }
                            }
                        }, "QtSniffer")
                        addJavascriptInterface(fetcher, "QtFetch")
                        fetcher.webView = this
                        vm.openPage = { u ->
                            val safe = safeBridgeHttpUrl(u)?.takeUnless(::duoBlockedUrl)
                            if (safe != null) post { loadUrl(safe) }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val u = request.url.toString()
                                if (duoBlockedUrl(u)) { view.loadDataWithBaseURL(null, duoBlockResponseHtml(), "text/html", "UTF-8", null); return true }
                                if (u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)) return false
                                // The invisible page behind the share sheet must never open another app (e.g. Facebook's
                                // "open in app" bounce); it stays on the web page.
                                val fallback = safeFallbackUrl(u)
                                if (silent) {
                                    fallback?.let(view::loadUrl)
                                    return true
                                }
                                // Sites try to bounce visitors into their app; stay in the browser unless the user tapped a link.
                                if (!request.hasGesture()) {
                                    fallback?.let(view::loadUrl)
                                    return true
                                }
                                val intent = sanitizeExternalIntent(u, view.context.packageName) ?: run {
                                    fallback?.let(view::loadUrl)
                                    return true
                                }
                                runCatching { view.context.startActivity(intent) }.onFailure { fallback?.let(view::loadUrl) }
                                return true
                            }

                            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                                // Never allow a page to override certificate validation errors.
                                handler.cancel()
                            }

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                if (duoBlockedUrl(url)) { view.stopLoading(); view.loadDataWithBaseURL(null, duoBlockResponseHtml(), "text/html", "UTF-8", null); return }
                                vm.onPageStarted(url)
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                vm.onPageFinished(url, view.title)
                                // The WebView writes cookies to disk only every ~30 s: a sign-in followed by closing the app
                                // (swiped away, killed in the background) would be lost. Skip persistence in Private mode.
                                if (!currentPrivateMode) CookieManager.getInstance().flush()
                                if (silent) view.evaluateJavascript(SILENT_JS, null)
                                view.evaluateJavascript(SNIFF_JS, null)
                                grabHtml(view, vm)
                                // Players often inject their config a moment after load.
                                view.postDelayed({ if (view.url == url) grabHtml(view, vm) }, 2500)
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                                vm.onUrlChanged(url, view.title)
                                view.postDelayed({ if (view.url == url) grabHtml(view, vm) }, 1500)
                                // Same as the original app: tapping a YouTube video opens the native video page.
                                if (YT_WATCH.containsMatchIn(url) && !url.contains("/shorts/")) {
                                    view.post {
                                        openVideo(url)
                                        if (view.canGoBack()) view.goBack()
                                    }
                                }
                            }

                            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                                val u = request.url.toString()
                                if (duoBlockedUrl(u)) return duoBlockResponse()
                                if (currentShieldEnabled && isBlockedTrackerUrl(u)) {
                                    view.post { blockedTrackers += 1 }
                                    return duoTrackerBlockResponse()
                                }
                                val path = request.url.path.orEmpty().lowercase()
                                if (path.endsWith(".mp4") || path.endsWith(".m4v") || path.endsWith(".m4a") || path.endsWith(".mp3") ||
                                    path.endsWith(".webm") || path.endsWith(".mov") || path.endsWith(".flv") || path.endsWith(".m3u8") ||
                                    u.contains("mime_type=video_mp4") || u.contains(".mp4?") || u.contains(".m3u8?")
                                ) view.post { vm.onMediaRequest(u) }
                                return null
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) = vm.onProgress(newProgress, view.canGoBack())
                            override fun onPermissionRequest(request: android.webkit.PermissionRequest) { request.deny() }

                            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean {
                                // target=_blank links the user tapped open here; a window a tapped button opens is
                                // kept only while it is a sign-in page (SignInWindows); other script pop-ups are dropped.
                                val hit = view.hitTestResult
                                val link = if (isUserGesture && (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                                        hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)) hit.extra else null
                                if (link != null && link.startsWith("http") && !isSignInUrl(link)) { view.loadUrl(link); return false }
                                return !silent && isUserGesture && signInWindows.open(resultMsg)
                            }
                            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                val decor = ctx.findActivity()?.window?.decorView as? FrameLayout ?: return
                                decor.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                                customView = view
                                // A page's full-screen video keeps playing in picture-in-picture when the user leaves the app.
                                if (!silent && koinPlayer.prefs.autoPip) { PipState.ratio.value = 16f / 9f; PipState.wanted.value = true }
                            }
                            override fun onHideCustomView() {
                                val decor = ctx.findActivity()?.window?.decorView as? FrameLayout ?: return
                                customView?.let { decor.removeView(it) }
                                customView = null
                                PipState.wanted.value = false
                            }
                        }
                        // The invisible page behind the share sheet never offers files (an ad could trigger one).
                        if (!silent) setDownloadListener { url, ua, disposition, mime, _ ->
                            vm.downloadFile(url, mime, URLUtil.guessFileName(url, disposition, mime))
                        }
                        if (silent && WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) WebViewCompat.setAudioMuted(this, true)
                        loadUrl(startUrl)
                        webView = this
                    }
                },
            )
            // Own bar under the page (never over it) for general browsing.
            AnimatedVisibility(canDownload && !hideTopChrome, enter = expandVertically(), exit = shrinkVertically()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                        .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED, tint = ex.brandStart)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val d = ui.mainVideo?.duration?.takeIf { it > 0 && it.isFinite() } ?: ui.pageMedia?.durationSec
                    Column(Modifier.weight(1f)) {
                        Text("Video found on this page", style = MaterialTheme.typography.labelLarge)
                        Text(
                            listOfNotNull(d?.let { Format.duration(it.toLong()) }, Urls.host(ui.url)).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                    PillButton("Download", { vm.download(isNative) }, icon = QtIcons.Download)
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
        // Subtle floating contextual controls for native chrome-less Instagram & Spotify.
        // Spotify audio is DRM-protected, so the Download & Paste pills are shown ONLY for Instagram.
        if (hideTopChrome && !silent) {
            Row(
                Modifier.align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 10.dp)
                    .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
            ) {
                if (ui.canGoBack) {
                    Box(
                        Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .pressable(scaleDown = 0.88f, onClick = { webView?.goBack() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(QtIcons.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                if (isInstagram) {
                    Box(
                        Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .pressable(scaleDown = 0.88f, onClick = {
                                val clipText = context.getSystemService(ClipboardManager::class.java)
                                    ?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                val found = Urls.extractUrl(clipText)?.let { Urls.normalize(it) }
                                when {
                                    found != null && found.contains("instagram.com", ignoreCase = true) -> {
                                        webView?.loadUrl(found)
                                        Toast.makeText(context, "Opened link in Instagram viewer", Toast.LENGTH_SHORT).show()
                                    }
                                    else -> Toast.makeText(context, "Copy an Instagram Reel or post link first", Toast.LENGTH_SHORT).show()
                                }
                            }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(QtIcons.ContentPaste, "Paste Instagram link", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Box(
                    Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .pressable(scaleDown = 0.88f, onClick = { webView?.reload() }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(QtIcons.Refresh, "Reload page", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Box(
                    Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .pressable(scaleDown = 0.88f, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(QtIcons.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            AnimatedVisibility(
                visible = isInstagram && canDownload,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.9f),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.9f),
                modifier = Modifier.align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 14.dp, bottom = 76.dp),
            ) {
                Row(
                    Modifier.liquidGlass(RoundedCornerShape(50), QtGlassIntensity.PROMINENT, tint = Color(0xFFE1306C))
                        .pressable(scaleDown = 0.92f, haptic = true, onClick = { vm.download(isNative) })
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp),
                ) {
                    Icon(QtIcons.Download, "Download", tint = Color.White, modifier = Modifier.size(17.dp))
                    Text("Download Reel", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        // Closed by hand: the page reloads so a sign-in that finished in the window shows.
        signIn?.let { w -> SignInOverlay(w, onClose = { signInWindows.close(); webView?.reload() }) }
    }
    }

    if (showClearWebsiteData) {
        AlertDialog(
            onDismissRequest = { showClearWebsiteData = false },
            title = { Text("Clear website data?") },
            text = { Text("This clears saved website cookies, cache, local storage and the current WebView session. You may be signed out of websites. It does not delete DUO's separate browser history or saved pages.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearWebsiteData = false
                    webView?.apply { clearCache(true); clearHistory(); clearFormData() }
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    android.webkit.WebStorage.getInstance().deleteAllData()
                    signInWindows.close()
                    signIn = null
                    Toast.makeText(context, "Website data cleared", Toast.LENGTH_SHORT).show()
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearWebsiteData = false }) { Text("Cancel") }
            },
        )
    }

    // Leaving the browser or the app keeps the sessions too (unless Private mode is active).
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        if (!currentPrivateMode) CookieManager.getInstance().flush()
    }
    DisposableEffect(Unit) {
        onDispose {
            signInWindows.close()
            if (currentPrivateMode) {
                webView?.apply { clearCache(true); clearHistory(); clearFormData() }
            } else {
                CookieManager.getInstance().flush()
            }
            fetcher.webView = null
            vm.pageFetch = null
            vm.apiFetch = null
            vm.openPage = null
            webView?.run { stopLoading(); destroy() }
        }
    }
}
