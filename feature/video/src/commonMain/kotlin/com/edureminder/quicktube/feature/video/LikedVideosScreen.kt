package com.edureminder.quicktube.feature.video

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.edureminder.quicktube.core.data.LikedVideosRepository
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.MediaRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

class LikedVideosViewModel(private val repo: LikedVideosRepository) : ViewModel() {
    val liked = repo.liked.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun unlike(url: String) = viewModelScope.launch { repo.unlike(url) }
}

/** Videos liked in DUO-Tube, stored only in this device's local database. */
@Composable
fun LikedVideosScreen(onBack: () -> Unit, onOpen: (MediaItem) -> Unit) {
    val vm = koinViewModel<LikedVideosViewModel>()
    val liked by vm.liked.collectAsStateWithLifecycle()
    val sheet = koinInject<DownloadSheetController>()
    Column(Modifier.fillMaxSize()) {
        QtTopBar("Liked videos", onBack, subtitle = liked?.let { "${it.size} liked video${if (it.size == 1) "" else "s"} · saved on this device" })
        when {
            liked == null -> {}
            liked!!.isEmpty() -> EmptyBox("No liked videos yet", "Tap Like on a YouTube video to save it here", icon = QtIcons.ThumbUp)
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(liked!!, key = { it.url }) { item ->
                    Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            MediaRow(item, onClick = { onOpen(item) }, onDownload = { sheet.open(item) })
                        }
                        QtIconButton(
                            QtIcons.ThumbUp, "Unlike video", { vm.unlike(item.url) },
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}
