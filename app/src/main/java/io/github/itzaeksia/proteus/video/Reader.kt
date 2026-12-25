package io.github.itzaeksia.proteus.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import io.github.itzaeksia.proteus.model.Video

/** Something went wrong that's worth telling the person about, in words they can use. */
class Problem(message: String, cause: Throwable? = null) : Exception(message, cause)

class Chosen(val uri: Uri, val video: Video, val picture: Bitmap?)

/** Looks inside a video without changing it. Slow, so never on the main thread. */
fun readVideo(context: Context, uri: Uri): Chosen {
    val unreadable = "This video can't be read. It may be damaged, or a kind this phone doesn't know."
    var name = "video"
    var bytes = 0L
    val retriever = MediaMetadataRetriever()
    val extractor = MediaExtractor()
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { row ->
            if (row.moveToFirst()) {
                row.getString(0)?.let { name = it }
                bytes = row.getLong(1)
            }
        }
        if (bytes <= 0) bytes = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0
        if (bytes <= 0) throw Problem(unreadable)

        retriever.setDataSource(context, uri)
        extractor.setDataSource(context, uri, null)
        val tracks = (0 until extractor.trackCount).map { extractor.getTrackFormat(it) }
        fun kind(start: String) = tracks.firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith(start) == true }
        val picture = kind("video/") ?: throw Problem("There's no video in this file.")
        val sound = kind("audio/")

        fun fact(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()
        val millis = fact(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: 0
        val wide = fact(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 0
        val tall = fact(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 0
        if (millis <= 0 || wide <= 0 || tall <= 0) throw Problem(unreadable)
        val sideways = (fact(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0) % 180 != 0L

        return Chosen(
            uri,
            Video(
                name = name.substringBeforeLast('.').ifBlank { "video" },
                bytes = bytes,
                millis = millis,
                width = if (sideways) tall else wide,
                height = if (sideways) wide else tall,
                fps = frameRate(retriever, picture, millis),
                hdr = isHdr(retriever, picture),
                hasSound = sound != null,
                soundRate = sound?.takeIf { it.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC }?.number(MediaFormat.KEY_BIT_RATE),
            ),
            thumbnail(retriever, wide, tall),
        )
    } catch (e: Problem) {
        throw e
    } catch (e: Exception) {
        // Each of the calls above has its own way of failing on a file it doesn't like.
        throw Problem(unreadable, e)
    } finally {
        extractor.release()
        retriever.release()
    }
}

private fun MediaFormat.number(key: String): Int? = if (containsKey(key)) getInteger(key).takeIf { it > 0 } else null

/** Counted if possible, because the number written in the file is often only what the camera was aiming for. */
private fun frameRate(retriever: MediaMetadataRetriever, format: MediaFormat, millis: Long): Float {
    if (Build.VERSION.SDK_INT >= 28) {
        val frames = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull()
        // The half allows for the length leaving out part of the last frame.
        if (frames != null && frames > 1) return (frames * 1000f / millis + 0.5f).coerceIn(1f, 1000f)
    }
    return format.number(MediaFormat.KEY_FRAME_RATE)?.toFloat() ?: 30f
}

private fun isHdr(retriever: MediaMetadataRetriever, format: MediaFormat): Boolean {
    val curve = format.number(MediaFormat.KEY_COLOR_TRANSFER)
        ?: if (Build.VERSION.SDK_INT >= 30) retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull() else null
    return curve == MediaFormat.COLOR_TRANSFER_HLG || curve == MediaFormat.COLOR_TRANSFER_ST2084
}

/** Only for show, so no picture is better than no video. */
private fun thumbnail(retriever: MediaMetadataRetriever, wide: Int, tall: Int): Bitmap? = runCatching {
    val scale = minOf(1f, 960f / maxOf(wide, tall))
    if (Build.VERSION.SDK_INT >= 27) {
        retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, (wide * scale).toInt(), (tall * scale).toInt())
    } else {
        retriever.frameAtTime?.let { Bitmap.createScaledBitmap(it, (it.width * scale).toInt(), (it.height * scale).toInt(), true) }
    }
}.getOrNull()
