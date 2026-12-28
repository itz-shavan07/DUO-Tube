package com.edureminder.quicktube.feature.tools

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.common.Permissions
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
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.LoadingBox
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun StatusSaverScreen(onBack: () -> Unit) {
    val vm = koinViewModel<StatusSaverViewModel>()
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    val needsAccess by vm.needsAccess.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val ex = LocalQtExtras.current
    var tab by remember { mutableIntStateOf(0) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(vm::onTreeGranted) }
    val readLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.refresh() }

    LaunchedEffect(Unit) {
        if (Permissions.granted(context, Permissions.legacyRead)) vm.refresh() else readLauncher.launch(Permissions.legacyRead)
    }

    val tabItems = remember(statuses, tab) { statuses.filter { it.isVideo == (tab == 0) } }

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column {
                    QtTopBar("WhatsApp status saver", onBack) {
                        if (Build.VERSION.SDK_INT >= 30 && !needsAccess) {
                            QtIconButton(QtIcons.Folder, "Switch WhatsApp folder", {
                                picker.launch(vm.initialTreeUri)
                            })
                        }
                        QtIconButton(QtIcons.Refresh, "Refresh", { vm.refresh() })
                    }
                    PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                        Tab(tab == 0, { tab = 0; viewerStartIndex = null }, text = { Text("Videos") })
                        Tab(tab == 1, { tab = 1; viewerStartIndex = null }, text = { Text("Images") })
                    }
                }
            },
        ) { pad ->
            val mod = Modifier.fillMaxSize().padding(pad)
            when {
                needsAccess -> Column(mod.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(BrandIcons.WhatsApp, null, Modifier.size(60.dp), tint = Color(0xFF25D366))
                        Text("Allow access to WhatsApp statuses", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp))
                        Text(
                            "1. View statuses in WhatsApp first\n2. Choose WhatsApp or WhatsApp Business below\n3. Tap “Use this folder”, then “Allow”",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 14.dp),
                        )
                        PillButton("Grant WhatsApp access", onClick = {
                            picker.launch(if (Build.VERSION.SDK_INT >= 26) vm.initialTreeUri else null)
                        }, modifier = Modifier.fillMaxWidth())
                        if (Build.VERSION.SDK_INT >= 26) {
                            Spacer(Modifier.height(10.dp))
                            PillButton("WhatsApp Business folder", onClick = {
                                picker.launch(vm.businessTreeUri)
                            }, modifier = Modifier.fillMaxWidth(), secondary = true)
                        }
                        Text(
                            "Open WhatsApp",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 16.dp).clickable {
                                val intent = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                                    ?: context.packageManager.getLaunchIntentForPackage("com.whatsapp.w4b")
                                if (intent != null) context.startActivity(intent)
                                else Toast.makeText(context, "WhatsApp is not installed", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }

                loading && statuses.isEmpty() -> LoadingBox(mod)

                tabItems.isEmpty() -> EmptyBox(
                    "No statuses yet",
                    "Open WhatsApp and watch some statuses, then come back",
                    mod,
                    BrandIcons.WhatsApp,
                )

                else -> LazyVerticalGrid(GridCells.Fixed(3), mod, contentPadding = PaddingValues(8.dp)) {
                    itemsIndexed(tabItems, key = { _, it -> it.uri.toString() }) { index, s ->
                        val tileShape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier
                                .padding(4.dp)
                                .aspectRatio(0.75f)
                                .clip(tileShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(0.85.dp, Color.White.copy(alpha = if (ex.isDark) 0.18f else 0.5f), tileShape)
                                .clickable { viewerStartIndex = index },
                        ) {
                            AsyncImage(s.uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (s.isVideo) {
                                Box(
                                    Modifier
                                        .align(Alignment.Center)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(QtIcons.Play, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            QtIconButton(
                                icon = QtIcons.Download,
                                contentDescription = "Save",
                                onClick = {
                                    vm.save(s) { ok ->
                                        Toast.makeText(context, if (ok) "Saved to downloads" else "Couldn't save", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                size = 34.dp,
                                iconSize = 18.dp,
                                style = QtIconStyle.FILLED,
                            )
                        }
                    }
                }
            }
        }
    }

    viewerStartIndex?.let { startIndex ->
        if (tabItems.isNotEmpty()) {
            StatusSwipeViewerDialog(
                items = tabItems,
                initialIndex = startIndex.coerceIn(0, tabItems.lastIndex),
                onSave = { status ->
                    vm.save(status) { ok ->
                        Toast.makeText(context, if (ok) "Saved to downloads" else "Couldn't save", Toast.LENGTH_SHORT).show()
                    }
                },
                onShare = { status ->
                    vm.prepareShareUri(status) { uri, mime ->
                        if (uri == null) {
                            Toast.makeText(context, "Unable to share this status", Toast.LENGTH_SHORT).show()
                        } else {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share status"))
                        }
                    }
                },
                onDismiss = { viewerStartIndex = null },
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun StatusSwipeViewerDialog(
    items: List<StatusFile>,
    initialIndex: Int,
    onSave: (StatusFile) -> Unit,
    onShare: (StatusFile) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })
    var muted by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
            val current = items[pagerState.currentPage]
            Box(Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    key = { idx -> items[idx].uri.toString() },
                ) { page ->
                    val status = items[page]
                    val isActivePage = pagerState.currentPage == page
                    if (status.isVideo) {
                        val player = remember(status.uri) {
                            ExoPlayer.Builder(context).build().apply {
                                repeatMode = Player.REPEAT_MODE_ONE
                                setMediaItem(MediaItem.fromUri(status.uri))
                                prepare()
                            }
                        }

                        LaunchedEffect(isActivePage, muted) {
                            player.volume = if (muted) 0f else 1f
                            if (isActivePage) {
                                player.playWhenReady = true
                            } else {
                                player.pause()
                                player.seekTo(0L)
                            }
                        }

                        DisposableEffect(player, lifecycleOwner) {
                            val observer = LifecycleEventObserver { _, event ->
                                when (event) {
                                    Lifecycle.Event.ON_PAUSE -> player.pause()
                                    Lifecycle.Event.ON_RESUME -> if (isActivePage) player.playWhenReady = true
                                    else -> Unit
                                }
                            }
                            lifecycleOwner.lifecycle.addObserver(observer)
                            onDispose {
                                lifecycleOwner.lifecycle.removeObserver(observer)
                                player.release()
                            }
                        }

                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    this.player = player
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    useController = true
                                    setShowNextButton(false)
                                    setShowPreviousButton(false)
                                }
                            },
                            update = { view ->
                                if (view.player != player) view.player = player
                            },
                        )
                    } else {
                        AsyncImage(
                            model = status.uri,
                            contentDescription = status.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }

                // Top header bar
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(start = 6.dp)) {
                        Text(
                            "Status ${pagerState.currentPage + 1} / ${items.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                        Text(
                            "${if (current.isVideo) "Video" else "Photo"} · ${Format.bytes(current.size)}",
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (current.isVideo) {
                        QtIconButton(
                            icon = if (muted) QtIcons.VolumeOff else QtIcons.VolumeUp,
                            contentDescription = if (muted) "Unmute" else "Mute",
                            onClick = { muted = !muted },
                            tint = Color.White,
                            container = Color.White.copy(alpha = 0.16f),
                            size = 42.dp,
                            iconSize = 20.dp,
                            style = QtIconStyle.PLAIN,
                        )
                    }
                    QtIconButton(
                        icon = QtIcons.Close,
                        contentDescription = "Close viewer",
                        onClick = onDismiss,
                        tint = Color.White,
                        container = Color.White.copy(alpha = 0.16f),
                        size = 42.dp,
                        iconSize = 20.dp,
                        style = QtIconStyle.PLAIN,
                    )
                }

                // Bottom Save & Share bar
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PillButton(
                        text = "Save",
                        onClick = { onSave(current) },
                        icon = QtIcons.Download,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "Share / Repost",
                        onClick = { onShare(current) },
                        icon = QtIcons.Share,
                        secondary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
