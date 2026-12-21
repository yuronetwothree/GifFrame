package com.gifframe.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rotateIn
import androidx.compose.animation.rotateOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skydoves.landscapist.ImageOptions
import com.skydoves.landscapist.glide.GlideImage
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun SlideshowScreen(
    gifs: List<Uri>,
    mode: TimingMode,
    fixedSeconds: Int,
    randomMin: Int,
    randomMax: Int,
    layout: MosaicLayout,
    transitions: Set<TileTransition>,
    onBack: () -> Unit
) {
    var controlsVisible by remember { mutableStateOf(false) }
    BackHandler { onBack() }

    // The button hides itself after a few seconds.
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            delay(3500)
            controlsVisible = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures { controlsVisible = !controlsVisible }
            }
    ) {
        GifMosaic(gifs, gap = 3.dp, corner = 6.dp, modifier = Modifier.fillMaxSize(), layout = layout, transitions = transitions) {
            val seconds = if (mode == TimingMode.FIXED) fixedSeconds
            else Random.nextInt(randomMin, randomMax + 1)
            seconds * 1000L
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)
        ) {
            FilledTonalButton(onClick = onBack) {
                Icon(Icons.Default.Settings, null)
                Spacer(Modifier.width(8.dp))
                Text("Ajustes")
            }
        }
    }
}

/** 2x2 grid with an independent timer per cell and no repeated GIFs when there are enough. */
@Composable
fun GifMosaic(
    gifs: List<Uri>,
    gap: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
    layout: MosaicLayout = MosaicLayout.TWO_BY_TWO,
    transitions: Set<TileTransition> = setOf(TileTransition.FADE),
    nextDelayMs: () -> Long
) {
    if (gifs.isEmpty()) return
    val configuration = LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val rows = if (landscape) layout.columns else layout.rows
    val columns = if (landscape) layout.rows else layout.columns
    val cellCount = rows * columns
    val effects = transitions.ifEmpty { setOf(TileTransition.FADE) }.toList()
    val shown = remember(gifs, cellCount) {
        val order = gifs.indices.shuffled()
        mutableStateListOf<Int>().apply { repeat(cellCount) { add(order[it % order.size]) } }
    }
    val cellEffects = remember(gifs, cellCount) { mutableStateListOf<TileTransition>().apply { repeat(cellCount) { add(effects.random()) } } }
    repeat(cellCount) { cell ->
        LaunchedEffect(gifs, cell) {
            while (true) {
                delay(nextDelayMs())
                val free = gifs.indices.filter { it !in shown }
                if (free.isNotEmpty()) { shown[cell] = free.random(); cellEffects[cell] = effects.random() }
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        for (row in 0 until rows) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (column in 0 until columns) {
                    val cell = row * columns + column
                    AnimatedContent(
                        targetState = gifs[shown[cell]],
                        transitionSpec = {
                            when (cellEffects[cell]) {
                                TileTransition.FADE -> fadeIn(tween(650)) togetherWith fadeOut(tween(650))
                                TileTransition.SLIDE -> slideInHorizontally(tween(650)) { it } togetherWith slideOutHorizontally(tween(650)) { -it }
                                TileTransition.ZOOM -> scaleIn(tween(650), initialScale = 0.65f) togetherWith fadeOut(tween(650))
                                TileTransition.WIPE -> slideInHorizontally(tween(650)) { -it / 2 } + fadeIn(tween(650)) togetherWith fadeOut(tween(650))
                                TileTransition.ROTATE -> rotateIn(tween(650), initialDegrees = -35f) + fadeIn(tween(650)) togetherWith rotateOut(tween(650), targetDegrees = 35f) + fadeOut(tween(650))
                            }
                        },
                        label = "gif",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(corner))
                    ) { uri ->
                        // Fit: the whole GIF is visible, keeping its proportions.
                        GlideImage(
                            imageModel = { uri },
                            modifier = Modifier.fillMaxSize(),
                            imageOptions = ImageOptions(
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.Center
                            )
                        )
                    }
                }
            }
        }
    }
}
