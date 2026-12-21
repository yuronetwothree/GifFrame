package com.gifframe.app

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile

/**
 * Reads real .gif files from the device using ContentResolver.
 *
 * Two sources are supported:
 *  1. SAF document trees chosen by the user (OpenDocumentTree).
 *  2. The system MediaStore (all GIF images on the device), used when the
 *     user grants READ_MEDIA_IMAGES (API 33+) / READ_EXTERNAL_STORAGE (older).
 */
object GifRepository {

    /** GIFs inside a SAF tree (folder picked with ACTION_OPEN_DOCUMENT_TREE). */
    fun loadGifsFromTree(context: Context, treeUri: Uri): List<Uri> {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        val gifs = ArrayList<Uri>(64)
        // Only files whose display name ends with .gif (case-insensitive).
        root.listFiles().forEach { doc ->
            if (doc.isFile) {
                val name = doc.name.orEmpty().lowercase()
                if (name.endsWith(".gif")) gifs.add(doc.uri)
            }
        }
        return gifs
    }

    /** All animated GIF images known to the system MediaStore. */
    fun loadGifsFromMediaStore(context: Context): List<Uri> {
        val gifs = ArrayList<Uri>(256)
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Images.Media._ID)
        // MIME type image/gif is exactly the animated GIF set.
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
