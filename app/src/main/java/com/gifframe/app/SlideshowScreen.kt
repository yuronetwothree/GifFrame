package com.gifframe.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
        GifMosaic(gifs, gap = 3.dp, corner = 6.dp, modifier = Modifier.fillMaxSize()) {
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
    nextDelayMs: () -> Long
) {
    if (gifs.isEmpty()) return
    val shown = remember(gifs) {
        val order = gifs.indices.shuffled()
        mutableStateListOf<Int>().apply { repeat(4) { add(order[it % order.size]) } }
    }
    repeat(4) { cell ->
        LaunchedEffect(gifs, cell) {
            while (true) {
                delay(nextDelayMs())
                val free = gifs.indices.filter { it !in shown }
                if (free.isNotEmpty()) shown[cell] = free.random()
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        for (row in 0..1) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (column in 0..1) {
                    Crossfade(
                        targetState = gifs[shown[row * 2 + column]],
                        animationSpec = tween(700),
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
