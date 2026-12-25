package io.github.itzaeksia.proteus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import io.github.itzaeksia.proteus.theme.LocalShades
import io.github.itzaeksia.proteus.theme.Shades
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** The icon's three shapes. They spring into place, then drift a little. */
@Composable
fun DriftingShapes(modifier: Modifier = Modifier) {
    val shades = LocalShades.current
    val arrive = remember { List(3) { Animatable(0f) } }
    arrive.forEachIndexed { i, shape ->
        LaunchedEffect(Unit) {
            delay(120L * i)
            shape.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
        }
    }
    val turn by rememberInfiniteTransition(label = "drift").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "drift")
    Canvas(modifier) { shapes(shades) { i -> Pose(arrive[i].value, 5f * wave(turn, i)) } }
}

/** A ring that fills as the shapes inside it shrink. */
@Composable
fun ShrinkingShapes(done: Float, modifier: Modifier = Modifier) {
    val shades = LocalShades.current
    val turn by rememberInfiniteTransition(label = "spin").animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    Canvas(modifier) {
        val thick = size.minDimension * 0.045f
        val room = Size(size.width - thick, size.height - thick)
        val corner = Offset(thick / 2, thick / 2)
        drawArc(shades.raised, 0f, 360f, false, corner, room, style = Stroke(thick))
        drawArc(shades.bars, -90f, 360f * done, false, corner, room, style = Stroke(thick, cap = StrokeCap.Round))
        scale(0.62f * (1f - 0.55f * done)) { shapes(shades) { i -> Pose(1f, 9f * wave(turn, i)) } }
    }
}

private fun wave(turn: Float, shape: Int) = sin((turn + shape / 3f) * 2 * PI).toFloat()

private class Pose(val size: Float, val tilt: Float)

/** Drawn on the same grid as the icon, trimmed to the part the shapes fill. */
private fun DrawScope.shapes(shades: Shades, pose: (Int) -> Pose) {
    val unit = size.minDimension / 56f
    fun each(i: Int, x: Float, y: Float, draw: DrawScope.(Stroke) -> Unit) {
        val now = pose(i)
        if (now.size <= 0f) return
        translate((x - 26.5f) * unit, (y - 26f) * unit) {
            rotate(now.tilt, Offset.Zero) { scale(now.size, Offset.Zero) { draw(Stroke(4.4f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
        }
    }
    fun Color.soft() = copy(alpha = 0.14f)
    each(0, 44f, 63f) { line ->
        val box = Size(28 * unit, 28 * unit)
        val round = CornerRadius(6 * unit)
        drawRoundRect(shades.link.soft(), Offset(-14 * unit, -14 * unit), box, round)
        drawRoundRect(shades.link, Offset(-14 * unit, -14 * unit), box, round, line)
    }
    each(1, 65f, 62f) { line ->
        drawCircle(shades.pop.soft(), 14.5f * unit, Offset.Zero)
        drawCircle(shades.pop, 14.5f * unit, Offset.Zero, style = line)
    }
    each(2, 54f, 45f) { line ->
        val triangle = Path().apply {
            moveTo(0f, -14 * unit)
            lineTo(14.5f * unit, 10 * unit)
            lineTo(-14.5f * unit, 10 * unit)
            close()
        }
        drawPath(triangle, shades.main.soft())
        drawPath(triangle, shades.main, style = line)
    }
}
