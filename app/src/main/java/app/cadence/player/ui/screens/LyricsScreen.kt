package app.cadence.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.player.domain.LrcParser
import app.cadence.player.domain.LrcSynchronizer
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalCadenceLayout

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val doc = state.lyrics
    val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
    val active = LrcSynchronizer.activeIndex(doc, positionMs, state.lyricsOffsetMs)
    val listState = rememberLazyListState()
    var editing by remember { mutableStateOf(false) }
    var draft by remember(doc.raw) { mutableStateOf(doc.raw.ifBlank { LrcParser.serialize(doc) }) }
    val layout = LocalCadenceLayout.current
    LaunchedEffect(active) {
        if (active >= 0) listState.animateScrollToItem(active.coerceAtLeast(0))
    }
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = layout.topBarHeight.dp,
                title = { Text("Lyrics", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                actions = { IconButton(onClick = { editing = !editing }) { Icon(Icons.Rounded.Edit, "Edit lyrics") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(layout.screenPadding.dp)) {
            if (editing) {
                OutlinedTextField(draft, { draft = it }, modifier = Modifier.weight(1f).fillMaxWidth(), label = { Text("LRC or plain lyrics") })
                TextButton(onClick = { viewModel.saveLyrics(draft); editing = false }) { Text("Save sidecar .lrc") }
            } else {
                Text("Timing offset ${state.lyricsOffsetMs} ms", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.lyricsOffsetMs.toFloat(),
                    onValueChange = { viewModel.setLyricsOffset(it.toLong()) },
                    valueRange = -5000f..5000f,
                )
                if (doc.lines.isEmpty()) {
                    Text("No lyrics found. Add a matching .lrc file next to the track or embed lyrics in the tags.")
                } else {
                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        itemsIndexed(doc.lines) { index, line ->
                            val highlighted = index == active
                            Text(
                                text = line.text.ifBlank { "♪" },
                                fontSize = if (highlighted) layout.lyricsActiveSp.sp else layout.lyricsInactiveSp.sp,
                                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
                                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (doc.synced) viewModel.seekTo(LrcSynchronizer.seekPositionForLine(doc, index, state.lyricsOffsetMs))
                                    }
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
