package io.github.itzaeksia.proteus.video

import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import io.github.itzaeksia.proteus.model.MB
import io.github.itzaeksia.proteus.model.Plan
import io.github.itzaeksia.proteus.model.Video
import io.github.itzaeksia.proteus.model.sizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Makes smaller copies with the phone's own video chip. The original is only ever read. */
@OptIn(UnstableApi::class)
class Shrinker(private val context: Context) {
    private val folder = File(context.cacheDir, "shrinking")

    /** Clears anything left from a time the app was closed halfway. */
    fun clean() {
        folder.deleteRecursively()
    }

    /**
     * Gives back a file no bigger than the plan's target, or throws a [Problem]. [onProgress] gets which try this is,
     * from 1, and how much of it is done.
     */
    suspend fun shrink(chosen: Chosen, first: Plan, onProgress: (Int, Float) -> Unit): File = withContext(Dispatchers.Main) {
        checkSpace(first.target)
        var plan = first
        var smallest = Long.MAX_VALUE
        for (attempt in 1..TRIES) {
            onProgress(attempt, 0f)
            val file = export(chosen, plan) { onProgress(attempt, it) }
            if (file.length() <= plan.target) return@withContext file
            smallest = minOf(smallest, file.length())
            plan = plan.tighter(file.length())
            file.delete()
        }
        throw Problem("This one won't go under ${sizeText(first.target)}. The closest was ${sizeText(smallest)}, so try a size a bit above that.")
    }

    private fun checkSpace(target: Long) {
        folder.mkdirs()
        // Room for the working copy, then the saved one.
        val short = target * 2 + 50 * MB - folder.usableSpace
        if (short > 0) throw Problem("There isn't enough free space. Clear about ${sizeText(short)} and try again.")
    }

    private suspend fun export(chosen: Chosen, plan: Plan, onProgress: (Float) -> Unit): File {
        if (!chosen.video.hdr) return export(chosen, plan, Composition.HDR_MODE_KEEP_HDR, onProgress)
        if (Build.VERSION.SDK_INT < 29) throw Problem("This is an HDR video, and turning those into normal colour needs Android 10 or newer.")
        return try {
            export(chosen, plan, Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL, onProgress)
        } catch (e: Problem) {
            // Some phones only manage it with the video chip itself.
            if (Build.VERSION.SDK_INT < 31 || e.cause !is ExportException) throw e
            export(chosen, plan, Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC, onProgress)
        }
    }

    private suspend fun export(chosen: Chosen, plan: Plan, hdrMode: Int, onProgress: (Float) -> Unit): File = coroutineScope {
        val file = File(folder, "copy.mp4")
        file.delete()
        val transformer = transformer(plan)
        val watching = launch {
            val holder = ProgressHolder()
            while (true) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress / 100f)
                delay(200)
            }
        }
        try {
            suspendCancellableCoroutine<Unit> { waiting ->
                transformer.addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) = waiting.resume(Unit)

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) =
                        waiting.resumeWithException(explain(exportException))
                })
                transformer.start(composition(chosen, plan, hdrMode), file.path)
            }
        } catch (e: Throwable) {
            // Does nothing if it has already stopped. This is still the main thread, as it needs to be.
            transformer.cancel()
            file.delete()
            throw e
        } finally {
            watching.cancel()
        }
        file
    }

    private fun transformer(plan: Plan): Transformer {
        val encoders = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(plan.videoRate).build())
            .apply { plan.soundRate?.let { setRequestedAudioEncoderSettings(AudioEncoderSettings.Builder().setBitrate(it).build()) } }
            .build()
        return Transformer.Builder(context)
            // H.264 and AAC, because they play almost everywhere.
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoders)
            // Drops where it was filmed and anything else hidden in the original. The writer's own notes, such as which
            // way up it goes, aren't in this list. Leaving out room for streaming saves 400 KB.
            .setMuxerFactory(InAppMp4Muxer.Factory { it.clear() }.setAttemptStreamableOutputEnabled(false))
            // A hot phone can slow right down, which isn't the same as being stuck.
            .setMaxDelayBetweenMuxerSamplesMs(60_000)
            .build()
    }

    private fun composition(chosen: Chosen, plan: Plan, hdrMode: Int): Composition {
        val effects = buildList<Effect> {
            if (plan.lowersFps) add(FrameDropEffect.createDefaultFrameDropEffect(plan.fps.toFloat()))
            if (plan.lowersResolution) add(Presentation.createForShortSide(plan.shortSide))
        }
        val item = EditedMediaItem.Builder(MediaItem.fromUri(chosen.uri)).setEffects(Effects(emptyList(), effects)).build()
        val sequence = if (chosen.video.hasSound) EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item)) else EditedMediaItemSequence.withVideoFrom(listOf(item))
        return Composition.Builder(sequence).setHdrMode(hdrMode).build()
    }

    private fun explain(e: ExportException): Problem {
        val text = when {
            folder.usableSpace < 20 * MB -> "Your phone ran out of space. Clear some and try again."
            e.errorCode == ExportException.ERROR_CODE_IO_FILE_NOT_FOUND || e.errorCode == ExportException.ERROR_CODE_IO_NO_PERMISSION ->
                "The video can't be opened any more. Choose it again."
            e.errorCode in 3000..3999 -> "This phone can't play this kind of video, so it can't shrink it either."
            e.errorCode in 4000..4999 -> "The phone's video chip couldn't make this copy. Close other video or camera apps and try again, or pick a different size."
            else -> "The shrinking stopped partway. Your original hasn't been changed."
        }
        return Problem("$text (${e.errorCodeName.removePrefix("ERROR_CODE_").lowercase().replace('_', ' ')})", e)
    }

    private companion object {
        const val TRIES = 4
    }
}
