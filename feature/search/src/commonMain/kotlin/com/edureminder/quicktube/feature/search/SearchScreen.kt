package com.edureminder.quicktube.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.common.Urls
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtChip
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.SectionHeader
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.ui.BrandTile
import com.edureminder.quicktube.core.ui.readableWidth
import com.edureminder.quicktube.core.ui.rememberClipboardReader
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initial: String,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDownloadUrl: (String) -> Unit = onOpenUrl,
) {
    val vm = koinViewModel<SearchViewModel>()
    val ex = LocalQtExtras.current
    val readClipboard = rememberClipboardReader()
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    var voiceError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(field.text) { vm.query.value = field.text }

    fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        if (Urls.looksLikeUrl(t)) {
            if (AdultContentFilter.isBlockedUrlOrText(t)) {
                voiceError = AdultContentFilter.BLOCKED_MESSAGE
                return
            }
            onDownloadUrl(Urls.normalize(t))
        } else {
            if (AdultContentFilter.isBlockedSearchText(t)) {
                voiceError = AdultContentFilter.BLOCKED_MESSAGE
                return
            }
            vm.remember(t)
            onSearch(t)
        }
    }

    fun pasteFromClipboard() {
        val raw = readClipboard().orEmpty().trim()
        if (raw.isEmpty()) {
            voiceError = "Clipboard is empty — copy a link or search term first."
            return
        }
        val extracted = Urls.extractUrl(raw)
        if (extracted != null) {
            submit(extracted)
        } else {
            val clean = raw.take(120)
            field = TextFieldValue(clean, TextRange(clean.length))
        }
    }

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QtIconButton(QtIcons.ArrowBack, "Back", onBack, style = QtIconStyle.GLASS)
                    TextField(
                        value = field,
                        onValueChange = { field = it },
                        placeholder = { Text("Search or paste a link…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(QtIcons.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED)
                            .focusRequester(focus),
                        shape = RoundedCornerShape(50),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        trailingIcon = {
                            if (field.text.isNotEmpty()) {
                                QtIconButton(QtIcons.Close, "Clear", { field = TextFieldValue("") }, size = 34.dp, iconSize = 18.dp)
                            } else {
                                QtIconButton(QtIcons.ContentPaste, "Paste", ::pasteFromClipboard, size = 34.dp, iconSize = 18.dp, tint = ex.brandStart)
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit(field.text) }),
                    )
                    VoiceSearchControl(
                        onResult = { text ->
                            val base = field.text.trimEnd()
                            val combined = if (base.isEmpty()) text else "$base $text"
                            field = TextFieldValue(combined, TextRange(combined.length))
                        },
                        onError = { voiceError = it },
                    )
                    QtIconButton(
                        QtIcons.Download,
                        "Go",
                        { submit(field.text) },
                        tint = MaterialTheme.colorScheme.onPrimary,
                        container = MaterialTheme.colorScheme.primary,
                        style = QtIconStyle.FILLED,
                    )
                }
            },
        ) { pad ->
            LazyColumn(
                Modifier.fillMaxSize().padding(pad).readableWidth(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                val text = field.text.trim()
                if (text.isNotEmpty()) {
                    if (Urls.looksLikeUrl(text)) item {
                        SuggestionRow(QtIcons.Language, "Open ${Urls.normalize(text)}", onClick = { submit(text) })
                    }
                    items(suggestions) { s ->
                        SuggestionRow(QtIcons.Search, s, onClick = { submit(s) }, onFill = { field = TextFieldValue(s, TextRange(s.length)) })
                    }
                } else {
                    if (recent.isNotEmpty()) {
                        item {
                            SectionHeader("Recent") { TextButton(onClick = { vm.clearHistory() }) { Text("Clear history") } }
                        }
                        items(recent) { q ->
                            SuggestionRow(QtIcons.History, q, onClick = { submit(q) }, onRemove = { vm.forget(q) })
                        }
                    }
                    item { SectionHeader("Hot searches") }
                    item {
                        FlowRow(
                            Modifier.padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            vm.hot.forEachIndexed { i, h ->
                                QtChip(
                                    text = h,
                                    selected = i == 0,
                                    onClick = { submit(h) },
                                    icon = if (i < 3) QtIcons.TrendingUp else QtIcons.Search,
                                )
                            }
                        }
                    }
                    item { SectionHeader("Quick websites") }
                    item {
                        FlowRow(
                            Modifier.padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "YouTube" to "https://m.youtube.com/",
                                "Instagram" to "https://www.instagram.com/",
                                "Facebook" to "https://m.facebook.com/",
                            ).forEach { (n, u) ->
                                Row(
                                    Modifier
                                        .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.REGULAR)
                                        .pressable(scaleDown = 0.94f, onClick = { onOpenUrl(u) })
                                        .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BrandTile(n, size = 26.dp)
                                    Text(n, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    voiceError?.let { message ->
        AlertDialog(
            onDismissRequest = { voiceError = null },
            title = { Text(if (AdultContentFilter.isBlockedText(field.text)) "DUO Safe Browsing" else "Search") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { voiceError = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun SuggestionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
    onFill: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().pressable(scaleDown = 0.985f, onClick = onClick).padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).liquidGlass(CircleShape, QtGlassIntensity.SUBTLE),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        Text(
            text,
            Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (onFill != null) QtIconButton(QtIcons.NorthWest, "Fill", onFill, tint = MaterialTheme.colorScheme.onSurfaceVariant, iconSize = 18.dp)
        if (onRemove != null) QtIconButton(QtIcons.Close, "Remove", onRemove, tint = MaterialTheme.colorScheme.onSurfaceVariant, iconSize = 18.dp)
    }
}
