package com.edureminder.quicktube.feature.tools

import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import android.content.Intent
import android.os.Build
import android.widget.Toast
import android.widget.VideoView
import android.widget.MediaController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.DisposableEffect
import coil3.compose.AsyncImage
import com.edureminder.quicktube.core.common.Permissions
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.QtTopBar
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
    var selectedStatus by remember { mutableStateOf<StatusFile?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(vm::onTreeGranted) }
    val readLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.refresh() }
    LaunchedEffect(Unit) {
        // Android 10 and older read the WhatsApp folder directly and need storage permission first.
        if (Permissions.granted(context, Permissions.legacyRead)) vm.refresh() else readLauncher.launch(Permissions.legacyRead)
    }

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
                Tab(tab == 0, { tab = 0 }, text = { Text("Videos") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Images") })
            }
        }
    }) { pad ->
        val mod = Modifier.fillMaxSize().padding(pad)
        when {
            needsAccess -> Column(mod.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Column(
                    Modifier.fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(BrandIcons.WhatsApp, null, Modifier.size(60.dp), tint = Color(0xFF25D366))
                    Text("Allow access to WhatsApp statuses", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp))
                    Text(
                        "1. View statuses in WhatsApp first\n2. Choose WhatsApp or WhatsApp Business below\n3. Tap “Use this folder”, then “Allow”",
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    Text("Open WhatsApp", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp).clickable {
                        val intent = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                            ?: context.packageManager.getLaunchIntentForPackage("com.whatsapp.w4b")
                        if (intent != null) context.startActivity(intent)
                        else Toast.makeText(context, "WhatsApp is not installed", Toast.LENGTH_SHORT).show()
                    })
                }
            }
            loading && statuses.isEmpty() -> LoadingBox(mod)
            else -> {
                val list = statuses.filter { it.isVideo == (tab == 0) }
                if (list.isEmpty()) EmptyBox("No statuses yet", "Open WhatsApp and watch some statuses, then come back", mod, BrandIcons.WhatsApp)
                else LazyVerticalGrid(GridCells.Fixed(3), mod, contentPadding = PaddingValues(8.dp)) {
                    items(list, key = { it.uri.toString() }) { s ->
                        val tileShape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier.padding(4.dp).aspectRatio(0.75f).clip(tileShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(0.85.dp, Color.White.copy(alpha = if (ex.isDark) 0.18f else 0.5f), tileShape)
                                .clickable { selectedStatus = s },
                        ) {
                            AsyncImage(s.uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (s.isVideo) Box(
                                Modifier.align(Alignment.Center).size(36.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(QtIcons.Play, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                            QtIconButton(
                                icon = QtIcons.Download,
                                contentDescription = "Save",
                                onClick = { vm.save(s) { ok -> Toast.makeText(context, if (ok) "Saved to downloads" else "Couldn't save", Toast.LENGTH_SHORT).show() } },
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                size = 36.dp,
                                iconSize = 18.dp,
                                style = QtIconStyle.FILLED,
                            )
                        }
                    }
                }
            }
        }
    }
    }
    selectedStatus?.let { status ->
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        val videoRef = remember(status.uri) { mutableStateOf<VideoView?>(null) }
        var videoPrepared by remember(status.uri) { mutableStateOf(false) }
        var resumeAfterLifecycle by remember(status.uri) { mutableStateOf(false) }
        DisposableEffect(lifecycleOwner, status.uri) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                        val video = videoRef.value
                        resumeAfterLifecycle = video?.isPlaying == true
                        if (video?.isPlaying == true) video.pause()
                    }
                    androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                        if (videoPrepared && resumeAfterLifecycle) {
                            videoRef.value?.start()
                            resumeAfterLifecycle = false
                        }
                    }
                    androidx.lifecycle.Lifecycle.Event.ON_DESTROY -> videoRef.value?.stopPlayback()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                videoRef.value?.stopPlayback()
                videoRef.value = null
                videoPrepared = false
                resumeAfterLifecycle = false
            }
        }
        Dialog(onDismissRequest = { selectedStatus = null }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    if (status.isVideo) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    videoRef.value = this
                                    setVideoURI(status.uri)
                                    setMediaController(MediaController(ctx))
                                    setOnPreparedListener { media ->
                                        media.isLooping = true
                                        videoPrepared = true
                                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) start()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        Toast.makeText(ctx, "Unable to play this status video", Toast.LENGTH_SHORT).show()
                                        true
                                    }
                                }
                            },
                        )
                    } else {
                        AsyncImage(status.uri, status.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
                    Row(
                        Modifier.align(Alignment.TopStart).fillMaxWidth().background(Color.Black.copy(alpha = .58f)).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(start = 6.dp)) {
                            Text("WhatsApp Status", color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text(if (status.isVideo) "Status video" else "Status photo", color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        QtIconButton(
                            icon = QtIcons.Download,
                            contentDescription = "Save status",
                            onClick = {
                                vm.save(status) { ok ->
                                    Toast.makeText(context, if (ok) "Saved to downloads" else "Couldn't save", Toast.LENGTH_SHORT).show()
                                }
                            },
                            size = 42.dp,
                            iconSize = 20.dp,
                            style = QtIconStyle.FILLED,
                        )
                        QtIconButton(
                            icon = QtIcons.Close,
                            contentDescription = "Close viewer",
                            onClick = { selectedStatus = null },
                            tint = Color.White,
                            container = Color.White.copy(alpha = 0.16f),
                            size = 42.dp,
                            iconSize = 20.dp,
                            style = QtIconStyle.PLAIN,
                        )
                    }
                }
            }
        }
    }
}
