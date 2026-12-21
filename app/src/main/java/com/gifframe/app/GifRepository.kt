package com.gifframe.app

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Reads real .gif files from the device using ContentResolver.
 *
 * Two sources are supported:
 *  1. SAF document trees chosen by the user (OpenDocumentTree), including subfolders.
 *  2. The system MediaStore (all GIF images on the device), used when the
 *     user grants READ_MEDIA_IMAGES (API 33+) / READ_EXTERNAL_STORAGE (older).
 */
object GifRepository {

    /**
     * GIFs inside a SAF tree and all its subfolders.
     * Returns null if the chosen folder itself can't be read.
     * [visited] is shared between calls so overlapping trees don't repeat files.
     */
    suspend fun loadGifsFromTree(
        context: Context,
        treeUri: Uri,
        visited: MutableSet<String>
    ): List<Uri>? {
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrNull() ?: return null
        val gifs = ArrayList<Uri>(64)
        val pending = ArrayDeque<String>()
        pending.add(rootId)
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE
        )

        while (pending.isNotEmpty()) {
            coroutineContext.ensureActive()
            val folderId = pending.removeLast()
            val read = runCatching {
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
                context.contentResolver.query(children, projection, null, null, null)
                    ?.use { cursor ->
                        while (cursor.moveToNext()) {
                            val id = cursor.getString(0) ?: continue
                            val name = cursor.getString(1).orEmpty()
                            val isFolder = cursor.getString(2) == Document.MIME_TYPE_DIR
                            val isGif = name.endsWith(".gif", ignoreCase = true)
                            if (!isFolder && !isGif) continue
                            if (!visited.add("${treeUri.authority}/$id")) continue
                            if (isFolder) {
                                pending.add(id)
                            } else {
                                gifs.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                            }
                        }
                        true
                    } ?: false
            }.getOrDefault(false)

            // An unreadable subfolder is skipped; an unreadable root is an error.
            if (!read && folderId == rootId) return null
        }
        return gifs
    }

    /** All GIF images known to the system MediaStore. */
    fun loadGifsFromMediaStore(context: Context): List<Uri> {
        val gifs = ArrayList<Uri>(256)
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val selection = "${MediaStore.Images.Media.MIME_TYPE} = ?"
        val args = arrayOf("image/gif")
        context.contentResolver.query(
            collection, projection, selection, args, null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                gifs.add(
                    ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                )
            }
        }
        return gifs
    }
}
