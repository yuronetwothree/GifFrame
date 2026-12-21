package com.gifframe.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Configuration screen: folder picker, timing mode, seconds and the
 * "start slideshow" action.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onStart: (List<android.net.Uri>, TimingMode, Int, Int, Int) -> Unit,
    mediaStorePermissionGranted: Boolean,
    onRequestMediaStore: () -> Unit,
    viewModel: SlideshowViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()

    Scaffold(topBar = {
        TopAppBar(title = { Text("GifFrame", fontWeight = FontWeight.Bold) })
    }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---- Folder selection ----
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Carpetas", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    FolderPicker(
                        onTreePicked = { viewModel.addTreeFolder(it) },
                        folders = state.folders,
                        onRemove = { viewModel.removeFolder(it) },
                        onAddMediaStore = onRequestMediaStore,
                        mediaStoreEnabled = mediaStorePermissionGranted
                    )
                    if (state.loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Buscando GIFs…")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { viewModel.refreshGifs(mediaStorePermissionGranted) },
                            enabled = state.folders.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Volver a escanear")
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("${state.gifs.size} GIFs", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // ---- Timing mode ----
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tiempo de reproducción", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    TimingControls(
                        mode = state.mode,
                        onModeChange = { viewModel.setMode(it) },
                        fixedSeconds = state.fixedSeconds,
                        onFixedChange = { viewModel.setFixedSeconds(it) },
                        randomMin = state.randomMinSeconds,
                        onMinChange = { viewModel.setRandomMin(it) },
                        randomMax = state.randomMaxSeconds,
                        onMaxChange = { viewModel.setRandomMax(it) }
                    )
                }
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    onStart(
                        state.gifs, state.mode, state.fixedSeconds,
                        state.randomMinSeconds, state.randomMaxSeconds
                    )
                },
                enabled = state.gifs.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text("Iniciar Presentación", fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun FolderPicker(
    onTreePicked: (android.net.Uri) -> Unit,
    folders: List<FolderSource>,
    onRemove: (FolderSource) -> Unit,
    onAddMediaStore: () -> Unit,
    mediaStoreEnabled: Boolean
) {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(onTreePicked) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { launcher.launch(null) }, Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Añadir carpeta local")
        }
        if (!mediaStoreEnabled) {
            TextButton(onClick = onAddMediaStore) {
                Text("Usar galería del dispositivo (todos los GIFs)")
            }
        }
        folders.forEach { folder ->
            Surface(
                tonalElevation = 1.dp,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(folder.label, Modifier.weight(1f), maxLines = 1)
                    IconButton(onClick = { onRemove(folder) }) {
                        Icon(Icons.Default.Delete, "Quitar", tint = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimingControls(
    mode: TimingMode,
    onModeChange: (TimingMode) -> Unit,
    fixedSeconds: Int,
    onFixedChange: (Int) -> Unit,
    randomMin: Int,
    onMinChange: (Int) -> Unit,
    randomMax: Int,
    onMaxChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row {
            FilterChip(
                selected = mode == TimingMode.FIXED,
                onClick = { onModeChange(TimingMode.FIXED) },
                label = { Text("Tiempo fijo") }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = mode == TimingMode.RANDOM,
                onClick = { onModeChange(TimingMode.RANDOM) },
                label = { Text("Rango aleatorio") }
            )
        }
        when (mode) {
            TimingMode.FIXED -> {
                Text("Cada GIF se muestra ${fixedSeconds}s en los 4 cuadrantes")
                Slider(
                    value = fixedSeconds.toFloat(),
                    onValueChange = { onFixedChange(it.toInt()) },
                    valueRange = 2f..120f,
                    steps = 118
                )
            }
            TimingMode.RANDOM -> {
                Text("Cada cuadrante cambia de GIF al azar entre ${randomMin}s y ${randomMax}s")
                NumberRow("Mínimo (s)", randomMin, onMinChange, 2..120)
                NumberRow("Máximo (s)", randomMax, onMaxChange, 2..300)
            }
        }
    }
}

@Composable
private fun NumberRow(label: String, value: Int, onValue: (Int) -> Unit, range: IntRange) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(onClick = { onValue((value - 1).coerceIn(range)) }) { Text("−") }
        Text("$value s", Modifier.padding(horizontal = 4.dp))
        OutlinedButton(onClick = { onValue((value + 1).coerceIn(range)) }) { Text("+") }
    }
}
