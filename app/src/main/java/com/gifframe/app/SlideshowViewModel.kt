package com.gifframe.app

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Playback timing mode. */
enum class TimingMode { FIXED, RANDOM }
enum class MosaicLayout(val rows: Int, val columns: Int, val label: String) { TWO_BY_TWO(2, 2, "2×2"), THREE_BY_TWO(2, 3, "3×2"), THREE_BY_THREE(3, 3, "3×3") }
enum class TileTransition(val label: String) { FADE("Difuminado"), SLIDE("Deslizar"), ZOOM("Zoom"), WIPE("Barrido"), ROTATE("Giro") }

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
    val layout: MosaicLayout = MosaicLayout.TWO_BY_TWO,
    val transitions: Set<TileTransition> = TileTransition.entries.toSet(),
    val error: String? = null,
)

class SlideshowViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(SlideshowState())
    val state: StateFlow<SlideshowState> = _state.asStateFlow()

    private val prefs = app.getSharedPreferences("gifframe", Context.MODE_PRIVATE)
    private var scanJob: Job? = null

    init {
        // Restore the chosen sources and scan them right away.
        val trees = prefs.getStringSet(KEY_FOLDERS, emptySet()).orEmpty()
            .filter { it.startsWith("content://") } // drops the "null" entry older versions saved
            .map { treeFolder(Uri.parse(it)) }
        val gallery =
            if (prefs.getBoolean(KEY_MEDIASTORE, false)) listOf(galleryFolder()) else emptyList()
        _state.value = _state.value.copy(
            folders = trees + gallery,
            mode = if (prefs.getString("mode", null) == TimingMode.RANDOM.name) TimingMode.RANDOM
                else TimingMode.FIXED,
            fixedSeconds = prefs.getInt("fixed", 10),
            randomMinSeconds = prefs.getInt("min", 5),
            randomMaxSeconds = prefs.getInt("max", 20),
            layout = runCatching { MosaicLayout.valueOf(prefs.getString("layout", MosaicLayout.TWO_BY_TWO.name)!!) }.getOrDefault(MosaicLayout.TWO_BY_TWO),
            transitions = prefs.getStringSet("transitions", TileTransition.entries.map { it.name }.toSet()).orEmpty().mapNotNull { runCatching { TileTransition.valueOf(it) }.getOrNull() }.toSet().ifEmpty { setOf(TileTransition.FADE) }
        )
        rescan()
    }

    /** Adds a SAF tree chosen with OpenDocumentTree. */
    fun addTreeFolder(treeUri: Uri) {
        try {
            // Persist permission so the folder survives reboots.
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // The provider didn't offer a persistable grant; usable for this session.
        }
        updateFolders(_state.value.folders.filter { it.uri != treeUri } + treeFolder(treeUri))
    }

    /** Adds the device gallery. Call only once the media permission is granted. */
    fun includeMediaStore() {
        updateFolders(_state.value.folders.filter { !it.useMediaStore } + galleryFolder())
    }

    fun removeFolder(folder: FolderSource) {
        updateFolders(_state.value.folders - folder)
    }

    fun setMode(mode: TimingMode) = saveTiming(_state.value.copy(mode = mode))
    fun setFixedSeconds(v: Int) = saveTiming(_state.value.copy(fixedSeconds = v))
    fun setRandomRange(min: Int, max: Int) =
        saveTiming(_state.value.copy(randomMinSeconds = min, randomMaxSeconds = max))
    fun setLayout(layout: MosaicLayout) {
        _state.value = _state.value.copy(layout = layout)
        prefs.edit().putString("layout", layout.name).apply()
    }
    fun toggleTransition(effect: TileTransition) {
        val current = _state.value.transitions
        val updated = if (effect in current && current.size > 1) current - effect else current + effect
        _state.value = _state.value.copy(transitions = updated)
        prefs.edit().putStringSet("transitions", updated.map { it.name }.toSet()).apply()
    }

    private fun saveTiming(new: SlideshowState) {
        _state.value = new
        prefs.edit()
            .putString("mode", new.mode.name)
            .putInt("fixed", new.fixedSeconds)
            .putInt("min", new.randomMinSeconds)
            .putInt("max", new.randomMaxSeconds)
            .apply()
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }

    /** Re-reads GIFs from every selected source on a background dispatcher. */
    fun rescan() {
        val app = getApplication<Application>()
        val folders = _state.value.folders
        scanJob?.cancel() // only the latest selection counts
        scanJob = viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val (gifs, problem) = withContext(Dispatchers.IO) { scan(app, folders) }
            _state.value = _state.value.copy(loading = false, gifs = gifs, error = problem)
        }
    }

    private suspend fun scan(app: Application, folders: List<FolderSource>): Pair<List<Uri>, String?> {
        val gifs = ArrayList<Uri>()
        val visited = HashSet<String>()
        var problem: String? = null

        for (folder in folders) {
            val found = when {
                !folder.useMediaStore ->
                    folder.uri?.let { GifRepository.loadGifsFromTree(app, it, visited) }
                hasMediaPermission(app) ->
                    runCatching { GifRepository.loadGifsFromMediaStore(app) }.getOrNull()
                else -> null
            }
            if (found != null) {
                gifs.addAll(found)
            } else {
                problem = "No se pudo leer \"${folder.label}\". Quítala y vuelve a añadirla."
            }
        }

        if (problem == null && folders.isNotEmpty() && gifs.isEmpty()) {
            problem = "No se encontraron archivos .gif en las carpetas seleccionadas."
        }
        return gifs.distinct() to problem
    }

    private fun updateFolders(folders: List<FolderSource>) {
        prefs.edit()
            .putStringSet(KEY_FOLDERS, folders.mapNotNull { it.uri?.toString() }.toSet())
            .putBoolean(KEY_MEDIASTORE, folders.any { it.useMediaStore })
            .apply()
        _state.value = _state.value.copy(folders = folders)
        rescan()
    }

    private fun treeFolder(uri: Uri): FolderSource {
        // Tree ids look like "primary:DCIM/Gifs"; show just the last folder name.
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrDefault(uri.toString())
        val name = id.substringAfterLast(':').substringAfterLast('/').ifBlank { id }
        return FolderSource(uri, name)
    }

    private fun galleryFolder() =
        FolderSource(null, "Galería del dispositivo (MediaStore)", useMediaStore = true)

    private fun hasMediaPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, mediaPermission()) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val KEY_FOLDERS = "folders"
        const val KEY_MEDIASTORE = "use_media_store"
    }
}

/** The permission needed to read the gallery on this Android version. */
fun mediaPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE
