package com.gifframe.app

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    private val slideshowViewModel: SlideshowViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) slideshowViewModel.includeMediaStore()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        if (Build.VERSION.SDK_INT >= 28) {
            // Let the slideshow use the area around the camera cutout too.
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        setContent {
            var inSlideshow by remember { mutableStateOf(false) }
            var slideshowData by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
            var slideshowMode by remember { mutableStateOf(TimingMode.FIXED) }
            var timing by remember { mutableStateOf(Triple(10, 5, 20)) }
            var mosaicLayout by remember { mutableStateOf(MosaicLayout.TWO_BY_TWO) }
            var transitions by remember { mutableStateOf(TileTransition.entries.toSet()) }

            GifFrameTheme {
                if (inSlideshow) {
                    SlideshowScreen(
                        gifs = slideshowData,
                        mode = slideshowMode,
                        fixedSeconds = timing.first,
                        randomMin = timing.second,
                        randomMax = timing.third,
                        layout = mosaicLayout,
                        transitions = transitions,
                        onBack = {
                            inSlideshow = false
                            exitImmersive()
                        }
                    )
                } else {
                    SettingsScreen(
                        onStart = { gifs, mode, fixed, rmin, rmax ->
                            slideshowData = gifs
                            slideshowMode = mode
                            timing = Triple(fixed, rmin, rmax)
                            mosaicLayout = slideshowViewModel.state.value.layout
                            transitions = slideshowViewModel.state.value.transitions
                            enterImmersive()
                            inSlideshow = true
                        },
                        onRequestMediaStore = { requestMediaPermissionIfNeeded() },
                        viewModel = slideshowViewModel
                    )
                }
            }
        }
    }

    private fun requestMediaPermissionIfNeeded() {
        val permission = mediaPermission()
        if (ContextCompat.checkSelfPermission(this, permission) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            slideshowViewModel.includeMediaStore()
        } else {
            permissionLauncher.launch(permission)
        }
    }

    private var immersive = false

    private fun enterImmersive() {
        immersive = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
    }

    private fun exitImmersive() {
        immersive = false
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView)
            .show(WindowInsetsCompat.Type.systemBars())
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Android brings the bars back after dialogs or app switches.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && immersive) hideSystemBars()
    }
}
