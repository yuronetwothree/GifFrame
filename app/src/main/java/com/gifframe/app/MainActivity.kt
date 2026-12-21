package com.gifframe.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    private val slideshowViewModel: SlideshowViewModel by viewModels()

    private var mediaStoreGranted: Boolean = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                mediaStoreGranted = true
                slideshowViewModel.includeMediaStore()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mediaStoreGranted = hasMediaPermission()

        setContent {
            var inSlideshow by remember { mutableStateOf(false) }
            var slideshowData by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
            var slideshowMode by remember { mutableStateOf(TimingMode.FIXED) }
            var timing by remember { mutableStateOf(Triple(10, 5, 20)) }

            MaterialTheme {
                if (inSlideshow) {
                    SlideshowScreen(
                        gifs = slideshowData,
                        mode = slideshowMode,
                        fixedSeconds = timing.first,
                        randomMin = timing.second,
                        randomMax = timing.third,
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
                            enterImmersive()
                            inSlideshow = true
                        },
                        mediaStorePermissionGranted = mediaStoreGranted,
                        onRequestMediaStore = { requestMediaPermissionIfNeeded() },
                        viewModel = slideshowViewModel
                    )
                }
            }
        }
    }

    private fun mediaPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private fun hasMediaPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, mediaPermission()) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestMediaPermissionIfNeeded() {
        if (hasMediaPermission()) {
            mediaStoreGranted = true
            slideshowViewModel.includeMediaStore()
        } else {
            permissionLauncher.launch(mediaPermission())
        }
    }

    private fun enterImmersive() {
        // Keep the screen awake while the slideshow runs.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun exitImmersive() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
