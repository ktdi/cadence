package app.cadence.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalCadenceLayout

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val bands = remember { mutableStateListOf(0, 0, 0, 0, 0) }
    val labels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
    var bass by remember { mutableIntStateOf(state.settings.bassBoost) }
    var virt by remember { mutableIntStateOf(state.settings.virtualizer) }
    var reverb by remember { mutableIntStateOf(state.settings.reverb) }
    var presetName by remember { mutableStateOf("") }
    val layout = LocalCadenceLayout.current
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = layout.topBarHeight.dp,
                title = { Text("Equalizer", maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(layout.screenPadding.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enable effects", style = MaterialTheme.typography.titleMedium)
                Switch(state.settings.eqEnabled, { viewModel.updateSettings { s -> s.copy(eqEnabled = it) } })
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Flat", "Bass", "Vocal", "Rock").forEachIndexed { index, name ->
                    FilterChip(
                        selected = state.settings.eqPresetName == name,
                        onClick = {
                            viewModel.updateSettings { it.copy(eqPresetName = name, eqEnabled = true) }
                            val values = when (name) {
                                "Bass" -> listOf(800, 400, 0, 0, 0)
                                "Vocal" -> listOf(-200, 0, 500, 400, 0)
                                "Rock" -> listOf(500, 200, -100, 300, 500)
                                else -> listOf(0, 0, 0, 0, 0)
                            }
                            values.forEachIndexed { i, level ->
                                bands[i] = level
                            }
                        },
                        label = { Text(name) },
                    )
                }
            }
            bands.forEachIndexed { index, level ->
                Text("${labels.getOrElse(index) { "Band $index" }}  ${level / 100} dB")
                Slider(
                    value = level.toFloat(),
                    onValueChange = {
                        bands[index] = it.toInt()
                    },
                    valueRange = -1500f..1500f,
                )
            }
            Text("Bass boost")
            Slider(bass.toFloat(), { bass = it.toInt(); viewModel.updateSettings { s -> s.copy(bassBoost = bass) } }, valueRange = 0f..1000f)
            Text("Virtualizer")
            Slider(virt.toFloat(), { virt = it.toInt(); viewModel.updateSettings { s -> s.copy(virtualizer = virt) } }, valueRange = 0f..1000f)
            Text("Reverb preset")
            Slider(reverb.toFloat(), { reverb = it.toInt(); viewModel.updateSettings { s -> s.copy(reverb = reverb) } }, valueRange = 0f..6f, steps = 5)
            OutlinedTextField(presetName, { presetName = it }, label = { Text("Save custom preset") }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { if (presetName.isNotBlank()) viewModel.updateSettings { it.copy(eqPresetName = presetName) } }) {
                Text("Save preset")
            }
            Text("ReplayGain uses tags stored in the file when present.", style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ReplayGain", modifier = Modifier.weight(1f))
                Switch(state.settings.replayGainEnabled, { viewModel.updateSettings { s -> s.copy(replayGainEnabled = it) } })
            }
        }
    }
}
