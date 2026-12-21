package com.gifframe.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Playback timing mode. */
enum class TimingMode { FIXED, RANDOM }

/** One folder the user picked (SAF tree or the whole MediaStore). */
data class FolderSource(val uri: Uri?, val label: String, val useMediaStore: Boolean = false)

data class SlideshowState(
    val folders: List<FolderSource> = emptyList(),
    val gifs: List<Uri> = emptyList(),
    val loading: Boolean = false,
    val mode: TimingMode = TimingMode.FIXED,
    val fixedSeconds: Int = 10,
    val randomMinSeconds: Int = 5,
    val randomMaxSeconds: Int = 20,
    val error: String? = null,
)

class SlideshowViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(SlideshowState())
    val state: StateFlow<SlideshowState> = _state.asStateFlow()

    private val prefs = app.getSharedPreferences("gifframe", Context.MODE_PRIVATE)

    init {
        // Restore previously granted SAF folders across app restarts.
        val saved = prefs.getStringSet(KEY_FOLDERS, emptySet()).orEmpty()
        if (saved.isNotEmpty()) {
            _state.value = _state.value.copy(folders = saved.map { FolderSource(Uri.parse(it), lastSegment(it)) })
        }
    }

    /** Adds a SAF tree chosen with OpenDocumentTree. */
    fun addTreeFolder(treeUri: Uri) {
        val app = getApplication<Application>()
        try {
            // Persist permission so the folder survives reboots.
            app.contentResolver.takePersistableUriPermission(
                treeUri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Already persisted by a previous grant; ignore.
        }
        val folder = FolderSource(treeUri, lastSegment(treeUri.toString()))
        val newFolders = (_state.value.folders.filter { it.uri != treeUri } + folder)
        prefs.edit().putStringSet(KEY_FOLDERS, newFolders.map { it.uri.toString() }.toSet()).apply()
        _state.value = _state.value.copy(folders = newFolders)
        refreshGifs()
    }

    fun removeFolder(folder: FolderSource) {
        val newFolders = _state.value.folders - folder
        prefs.edit().putStringSet(KEY_FOLDERS, newFolders.mapNotNull { it.uri?.toString() }.toSet()).apply()
        _state.value = _state.value.copy(folders = newFolders)
        refreshGifs()
    }

    fun setMode(mode: TimingMode) { _state.value = _state.value.copy(mode = mode) }
    fun setFixedSeconds(v: Int) { _state.value = _state.value.copy(fixedSeconds = v) }
    fun setRandomMin(v: Int) {
        val s = _state.value
        _state.value = s.copy(randomMinSeconds = v, randomMaxSeconds = maxOf(v, s.randomMaxSeconds))
    }
    fun setRandomMax(v: Int) {
        val s = _state.value
        _state.value = s.copy(randomMaxSeconds = v, randomMinSeconds = minOf(v, s.randomMinSeconds))
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }

    /** Re-reads GIFs from every selected source on a background dispatcher. */
    fun refreshGifs(mediaStoreAllowed: Boolean = false) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val result = withContext(Dispatchers.IO) {
                val fromTrees = _state.value.folders
                    .filter { !it.useMediaStore && it.uri != null }
                    .flatMap { GifRepository.loadGifsFromTree(app, it.uri!!) }
                val fromStore =
                    if (mediaStoreAllowed) GifRepository.loadGifsFromMediaStore(app) else emptyList()
                (fromTrees + fromStore).distinct()
            }
            _state.value = _state.value.copy(
                loading = false,
                gifs = result,
                error = if (result.isEmpty()) "No se encontraron archivos .gif en las carpetas seleccionadas." else null
            )
        }
    }

    fun includeMediaStore() {
        val app = getApplication<Application>()
        val folder = FolderSource(null, "Galería del dispositivo (MediaStore)", useMediaStore = true)
        val newFolders = _state.value.folders.filter { !it.useMediaStore } + folder
        _state.value = _state.value.copy(folders = newFolders)
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val result = withContext(Dispatchers.IO) {
                val fromTrees = newFolders.filter { !it.useMediaStore && it.uri != null }
                    .flatMap { GifRepository.loadGifsFromTree(app, it.uri!!) }
                (fromTrees + GifRepository.loadGifsFromMediaStore(app)).distinct()
            }
            _state.value = _state.value.copy(loading = false, gifs = result)
        }
    }

    private fun lastSegment(uriOrLabel: String): String =
        uriOrLabel.substringAfterLast('/').ifBlank { uriOrLabel }

    companion object { private const val KEY_FOLDERS = "folders" }
}
