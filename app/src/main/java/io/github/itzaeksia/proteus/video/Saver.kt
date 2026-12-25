package io.github.itzaeksia.proteus.video

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException

const val SAVED_IN = "Movies/Proteus"

/**
 * Puts the finished copy in the gallery. Android 10 and newer let an app do this without asking for all your files.
 * If [wanted] has turned false by the end, the copy is taken out again.
 */
@RequiresApi(29)
fun saveToGallery(context: Context, file: File, name: String, wanted: () -> Boolean = { true }): Uri? {
    val resolver = context.contentResolver
    val row = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Proteus")
        // Hidden from other apps until it's whole.
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), row) ?: throw Problem(NOT_SAVED)
    try {
        copyTo(context, file, uri)
        if (!wanted()) {
            resolver.delete(uri, null, null)
            return null
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        return uri
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e as? Problem ?: Problem(NOT_SAVED, e)
    }
}

fun copyTo(context: Context, file: File, uri: Uri) {
    try {
        val out = context.contentResolver.openOutputStream(uri, "w") ?: throw Problem(NOT_SAVED)
        out.use { file.inputStream().use { from -> from.copyTo(it, 1 shl 20) } }
    } catch (e: IOException) {
        throw Problem(NOT_SAVED, e)
    }
}

/** Whether [saveToGallery] works here. Older phones ask where to put each file instead. */
val canSaveToGallery get() = Build.VERSION.SDK_INT >= 29

private const val NOT_SAVED = "The smaller copy couldn't be saved. Check there's free space and try again."
