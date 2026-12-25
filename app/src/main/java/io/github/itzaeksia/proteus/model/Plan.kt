package io.github.itzaeksia.proteus.model

import kotlin.math.max
import kotlin.math.min

/** What's known about a chosen video. [width] and [height] are as it's seen, already turned the right way up. */
data class Video(
    val name: String,
    val bytes: Long,
    val millis: Long,
    val width: Int,
    val height: Int,
    val fps: Float,
    val hdr: Boolean = false,
    val hasSound: Boolean = true,
    /** Bits a second, if the sound is already a kind that can be kept. */
    val soundRate: Int? = null,
) {
    val shortSide get() = min(width, height)
}

/** How to shrink one video. Rates are in bits a second. */
data class Plan(
    val target: Long,
    val shortSide: Int,
    val fps: Int,
    val videoRate: Int,
    /** Null keeps the sound exactly as it is. */
    val soundRate: Int?,
    val lowersResolution: Boolean,
    val lowersFps: Boolean,
    /** Even the smallest picture will look rough at this size. */
    val rough: Boolean,
) {
    val lowers get() = lowersResolution || lowersFps
    val expected get() = (target * AIM).toLong()

    /** The same picture at a lower rate, after a try that came out at [actual] bytes. */
    fun tighter(actual: Long) = copy(videoRate = (videoRate * (target * AIM / actual) * 0.96).toInt())

    internal companion object {
        /** Phones don't hit a rate exactly, so aim a little under the target. */
        const val AIM = 0.96
    }
}

sealed interface Answer {
    /** The original is already this small. */
    data object AlreadyFits : Answer

    /** [keepsPicture] is the smallest target that wouldn't lower anything, or null if none under the original's size would. */
    data class Works(val plan: Plan, val keepsPicture: Long?) : Answer

    /** Nothing watchable is this small. [smallest] is. */
    data class TooSmall(val smallest: Long) : Answer
}

/** Bits for each pixel of each frame. H.264 from a phone looks fine at the first, and poor below it. */
private const val FINE = 0.06
private const val ROUGH = 0.03

private val steps = listOf(2160, 1440, 1080, 720, 540, 480, 360, 240)

/** The best picture that fits in [target] bytes. */
fun answer(video: Video, target: Long): Answer {
    if (target >= video.bytes) return Answer.AlreadyFits
    val fullFps = min(video.fps, 60f).toInt().coerceAtLeast(1)
    val calmFps = min(fullFps, 30)
    val fullSide = min(video.shortSide, steps.first())

    // Fewer frames go before fewer pixels: 60 to 30 is hard to notice, but softness isn't.
    val choices = buildList {
        add(fullSide to fullFps)
        if (calmFps < fullFps) add(fullSide to calmFps)
        for (step in steps) if (step < fullSide) add(step to calmFps)
    }
    for ((side, fps) in choices) plan(video, target, side, fps, FINE)?.let { return Answer.Works(it, keepsPicture(video)) }

    val (side, fps) = choices.last()
    plan(video, target, side, fps, ROUGH)?.let { return Answer.Works(it.copy(rough = true), keepsPicture(video)) }
    return Answer.TooSmall(needed(video, side, fps, ROUGH))
}

/** Null if there aren't enough bits to give each pixel [least]. */
private fun plan(video: Video, target: Long, side: Int, fps: Int, least: Double): Plan? {
    val total = (target * Plan.AIM - overhead(video, fps)) * 8 / seconds(video)
    val sound = soundRate(video, total)
    val rate = total - (sound ?: video.soundRate ?: 0)
    if (rate < pixels(video, side) * fps * least) return null
    return Plan(
        target, side, fps, min(rate, 120e6).toInt(), sound,
        lowersResolution = side < video.shortSide, lowersFps = fps < video.fps.toInt(), rough = false,
    )
}

private fun keepsPicture(video: Video): Long? =
    needed(video, video.shortSide, video.fps.toInt().coerceAtLeast(1), FINE).takeIf { it < video.bytes && video.shortSide <= steps.first() && video.fps < 61 }

/** The fewest bytes that give each pixel [least], rounded up to a size that's easy to type. */
private fun needed(video: Video, side: Int, fps: Int, least: Double): Long {
    val picture = pixels(video, side) * fps * least
    // The sound's share depends on the total, so settle it in a few passes.
    var total = picture
    repeat(4) { total = picture + (soundRate(video, total) ?: video.soundRate ?: 0) }
    val bytes = (total * seconds(video) / 8 + overhead(video, fps)) / Plan.AIM
    val step = if (bytes < 10 * MB) MB / 10 else MB
    return (bytes.toLong() / step + 1) * step
}

/** The new rate for the sound, or null to leave it alone. */
private fun soundRate(video: Video, total: Double): Int? {
    if (!video.hasSound) return null
    val most = when {
        total >= 2_000_000 -> 128_000
        total >= 900_000 -> 96_000
        total >= 350_000 -> 64_000
        else -> 48_000
    }
    return if (video.soundRate != null && video.soundRate <= most) null else most
}

/** An MP4 keeps a note of where each frame and each slice of sound is. */
private fun overhead(video: Video, fps: Int): Double = 6000 + seconds(video) * (fps * 16 + if (video.hasSound) 50 * 12 else 0)

private fun seconds(video: Video) = max(video.millis, 200) / 1000.0

private fun pixels(video: Video, side: Int): Double {
    val scale = side.toDouble() / video.shortSide
    return video.width * scale * video.height * scale
}
