package io.github.itzaeksia.proteus.model

import java.util.Locale
import kotlin.math.roundToInt

/** A million bytes, as Android counts. It's the smaller kind of megabyte, so a file that fits here fits everywhere. */
const val MB = 1_000_000L

fun sizeText(bytes: Long): String {
    fun one(value: Double) = String.format(Locale.UK, "%.1f", value).removeSuffix(".0")
    return when {
        bytes >= 1000 * MB -> "${String.format(Locale.UK, "%.2f", bytes / 1e9).trimEnd('0').trimEnd('.')} GB"
        // Under 10, the part after the point matters. 9.96 would round up to a 10 that isn't true.
        bytes >= 10 * MB -> "${bytes / MB} MB"
        bytes >= 100_000 -> "${one(bytes / 100_000 / 10.0)} MB"
        else -> "${(bytes / 1000).coerceAtLeast(1)} KB"
    }
}

/** What someone typed as a size in MB, or null if it isn't one. */
fun parseSize(typed: String): Long? =
    typed.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it < 1_000_000 }?.let { (it * MB).toLong() }

/** What people call a picture whose shorter side is this many pixels. */
fun resolutionText(shortSide: Int): String = when (shortSide) {
    in 4300..4400 -> "8K"
    in 2140..2180 -> "4K"
    else -> "${shortSide}p"
}

fun lengthText(millis: Long): String {
    val seconds = (millis / 1000.0).roundToInt()
    val minutes = seconds / 60
    return if (minutes >= 60) String.format(Locale.UK, "%d:%02d:%02d", minutes / 60, minutes % 60, seconds % 60)
    else String.format(Locale.UK, "%d:%02d", minutes, seconds % 60)
}

/** How long is left, from how long the first part took. Null until there's enough to go on. */
fun timeLeftText(elapsedMillis: Long, done: Float): String? {
    if (done < 0.04f || elapsedMillis < 2500) return null
    val seconds = elapsedMillis / 1000.0 * (1 - done) / done
    return when {
        seconds < 10 -> "Nearly done"
        seconds < 55 -> "About ${(seconds / 10).roundToInt() * 10} seconds left"
        seconds < 90 -> "About a minute left"
        else -> "About ${(seconds / 60).roundToInt()} minutes left"
    }
}
