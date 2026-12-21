package com.gifframe.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onStart: (List<Uri>, TimingMode, Int, Int, Int) -> Unit,
    onRequestMediaStore: () -> Unit,
    viewModel: SlideshowViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val colors = MaterialTheme.colorScheme
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(viewModel::addTreeFolder) }
    val canStart = state.gifs.isNotEmpty() && !state.loading

    Scaffold(bottomBar = {
        // Always visible, however many folders there are.
        Row(
            Modifier
                .navigationBarsPadding()
                .padding(20.dp)
                .fillMaxWidth()
                .height(60.dp)
                .alpha(if (canStart) 1f else 0.35f)
                .clip(RoundedCornerShape(30.dp))
                .background(FrameBrush)
                .clickable(enabled = canStart) {
                    onStart(
                        state.gifs, state.mode, state.fixedSeconds,
                        state.randomMinSeconds, state.randomMaxSeconds
                    )
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.PlayArrow, null, tint = colors.onPrimary)
            Text(
                "Iniciar presentación", color = colors.onPrimary,
                fontSize = 17.sp, fontWeight = FontWeight.Bold
            )
        }
    }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("GifFrame", fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)

            // Live preview built from the person's own GIFs.
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(FrameBrush)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                when {
                    state.loading -> CircularProgressIndicator()
                    state.gifs.isEmpty() -> Text("Añade una carpeta para ver tus GIFs aquí")
                    else -> GifMosaic(state.gifs, 4.dp, 8.dp, Modifier.fillMaxSize(), state.layout, state.transitions) { 4000L }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state.loading) "Buscando GIFs…" else "${state.gifs.size} GIFs listos",
                    Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold
                )
                IconButton(onClick = viewModel::rescan, enabled = state.folders.isNotEmpty()) {
                    Icon(Icons.Default.Refresh, "Volver a escanear")
                }
            }
            state.error?.let { Text(it, color = colors.error) }

            state.folders.forEach { folder ->
                Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(folder.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { viewModel.removeFolder(folder) }) {
                            Icon(Icons.Default.Close, "Quitar ${folder.label}")
                        }
                    }
                }
            }
            FilledTonalButton(onClick = { picker.launch(null) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null)
                Text("Añadir carpeta")
            }
            if (state.folders.none { it.useMediaStore }) {
                TextButton(onClick = onRequestMediaStore, Modifier.fillMaxWidth()) {
                    Text("Usar todos los GIFs de la galería")
                }
            }

            Text("Diseño de cuadrícula", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MosaicLayout.entries.forEach { layout ->
                    FilterChip(
                        selected = state.layout == layout,
                        onClick = { viewModel.setLayout(layout) },
                        label = { Text(layout.label) }
                    )
                }
            }
            Text("Transiciones", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Activa los efectos que se mezclarán aleatoriamente en cada cuadro.")
            TileTransition.entries.forEach { effect ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = effect in state.transitions,
                        onCheckedChange = { viewModel.toggleTransition(effect) }
                    )
                    Text(effect.label)
                }
            }

            Text("Ritmo", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = state.mode == TimingMode.FIXED,
                    onClick = { viewModel.setMode(TimingMode.FIXED) },
                    label = { Text("Tiempo fijo") }
                )
                FilterChip(
                    selected = state.mode == TimingMode.RANDOM,
                    onClick = { viewModel.setMode(TimingMode.RANDOM) },
                    label = { Text("Aleatorio") }
                )
            }
            if (state.mode == TimingMode.FIXED) {
                Text("Cambian cada ${state.fixedSeconds} s")
                Slider(
                    value = state.fixedSeconds.toFloat(),
                    onValueChange = { viewModel.setFixedSeconds(it.roundToInt()) },
                    valueRange = 2f..120f
                )
            } else {
                Text("Cada cuadro cambia entre ${state.randomMinSeconds} y ${state.randomMaxSeconds} s")
                RangeSlider(
                    value = state.randomMinSeconds.toFloat()..state.randomMaxSeconds.toFloat(),
                    onValueChange = {
                        viewModel.setRandomRange(it.start.roundToInt(), it.endInclusive.roundToInt())
                    },
                    valueRange = 2f..300f
                )
            }
        }
    }
}
