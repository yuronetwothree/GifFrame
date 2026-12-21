package com.gifframe.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skydoves.landscapist.glide.GlideImage
import kotlin.random.Random

/**
 * Fullscreen 2x2 slideshow. Four quadrants each show a GIF; when the
 * quadrant timer fires, it picks another random GIF. Tapping the screen
 * reveals a discreet floating button to go back to configuration.
 */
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

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { controlsVisible = !controlsVisible })
            }
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Quadrant(0, gifs, mode, fixedSeconds, randomMin, randomMax, Modifier.weight(1f))
                Quadrant(1, gifs, mode, fixedSeconds, randomMin, randomMax, Modifier.weight(1f))
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Quadrant(2, gifs, mode, fixedSeconds, randomMin, randomMax, Modifier.weight(1f))
                Quadrant(3, gifs, mode, fixedSeconds, randomMin, randomMax, Modifier.weight(1f))
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = Color.Black.copy(alpha = 0.6f),
                tonalElevation = 0.dp
            ) {
                Row(
                    Modifier.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Volver a la configuración",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * One quadrant: shows one GIF and rotates it when its own timer fires.
 * Each quadrant draws its next index independently (random mode).
 */
@Composable
private fun Quadrant(
    seed: Int,
    gifs: List<Uri>,
    mode: TimingMode,
    fixedSeconds: Int,
    randomMin: Int,
    randomMax: Int,
    modifier: Modifier = Modifier
) {
    val rng = remember(seed) { Random(seed) }
    var index by remember(seed) { mutableIntStateOf(rng.nextInt(gifs.size)) }
    var currentDelay by remember(seed) { mutableIntStateOf(delayFor(mode, fixedSeconds, randomMin, randomMax, rng)) }

    // Advance to another (different, when possible) GIF on each tick.
    LaunchedEffect(gifs) {
        while (true) {
            kotlinx.coroutines.delay(currentDelay * 1000L)
            if (gifs.size > 1) {
                var next: Int
                do { next = rng.nextInt(gifs.size) } while (next == index && gifs.size > 1)
                index = next
            }
            currentDelay = delayFor(mode, fixedSeconds, randomMin, randomMax, rng)
        }
    }

    Box(modifier.background(Color(0xFF101010)), contentAlignment = Alignment.Center) {
        if (index in gifs.indices) {
            GlideImage(
                imageModel = { gifs[index] },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("Sin GIFs", color = Color.White.copy(alpha = 0.4f), fontSize = 12.sp)
        }
    }
}

private fun delayFor(
    mode: TimingMode,
    fixedSeconds: Int,
    randomMin: Int,
    randomMax: Int,
    rng: Random
): Int = when (mode) {
    TimingMode.FIXED -> fixedSeconds
    TimingMode.RANDOM -> randomMin + rng.nextInt((randomMax - randomMin) + 1)
}
