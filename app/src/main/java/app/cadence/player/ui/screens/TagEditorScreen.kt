package app.cadence.player.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.TagFields
import app.cadence.player.domain.Track
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalCadenceLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagEditorScreen(
    tracks: List<Track>,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fields by remember { mutableStateOf(TagFields()) }
    var artwork by remember { mutableStateOf<ByteArray?>(null) }
    val batch = tracks.size > 1
    val layout = LocalCadenceLayout.current
    LaunchedEffect(tracks.map { it.id }) {
        if (tracks.size == 1) fields = viewModel.loadTags(tracks.first())
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                artwork = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = layout.topBarHeight.dp,
                title = { Text(if (batch) "Edit ${tracks.size} tracks" else "Edit tags", maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(layout.screenPadding.dp).imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!batch) Field("Title", fields.title) { fields = fields.copy(title = it) }
            Field("Artist", fields.artist) { fields = fields.copy(artist = it) }
            Field("Album", fields.album) { fields = fields.copy(album = it) }
            Field("Album artist", fields.albumArtist) { fields = fields.copy(albumArtist = it) }
            Field("Genre", fields.genre) { fields = fields.copy(genre = it) }
            Field("Year", fields.year) { fields = fields.copy(year = it) }
            if (!batch) Field("Track number", fields.trackNumber) { fields = fields.copy(trackNumber = it) }
            Field("Disc number", fields.discNumber) { fields = fields.copy(discNumber = it) }
            Field("Composer", fields.composer) { fields = fields.copy(composer = it) }
            Field("Comment", fields.comment) { fields = fields.copy(comment = it) }
            if (!batch) {
                Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (artwork == null) "Choose cover art" else "Cover art selected")
                }
            }
            Button(
                onClick = {
                    if (batch) viewModel.saveBatchTags(fields) else tracks.firstOrNull()?.let { viewModel.saveTags(it, fields, artwork) }
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save to file") }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
}
