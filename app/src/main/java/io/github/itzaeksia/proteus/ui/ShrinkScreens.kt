package io.github.itzaeksia.proteus.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.itzaeksia.proteus.Stage
import io.github.itzaeksia.proteus.model.Answer
import io.github.itzaeksia.proteus.model.MB
import io.github.itzaeksia.proteus.model.Plan
import io.github.itzaeksia.proteus.model.Video
import io.github.itzaeksia.proteus.model.answer
import io.github.itzaeksia.proteus.model.lengthText
import io.github.itzaeksia.proteus.model.parseSize
import io.github.itzaeksia.proteus.model.resolutionText
import io.github.itzaeksia.proteus.model.sizeText
import io.github.itzaeksia.proteus.model.timeLeftText
import io.github.itzaeksia.proteus.theme.LocalShades
import io.github.itzaeksia.proteus.video.Chosen
import io.github.itzaeksia.proteus.video.SAVED_IN
import kotlin.math.roundToInt

/** Something in the middle, with buttons at the bottom. Scrolls if large text needs it to. */
@Composable
private fun Centred(buttons: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            content = content,
        )
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = buttons,
        )
    }
}

@Composable
private fun Headline(text: String) {
    Text(text, Modifier.semantics { heading() }, color = LocalShades.current.text, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Under(text: String) {
    Text(text, Modifier.widthIn(max = 340.dp), color = LocalShades.current.muted, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

@Composable
fun StartScreen(onPick: () -> Unit, onSettings: () -> Unit) {
    Box {
        Centred(buttons = { BigButton("Choose a video", Modifier.fillMaxWidth(), glyph = Glyph.VIDEO, onClick = onPick) }) {
            DriftingShapes(Modifier.size(220.dp))
            Spacer(Modifier.height(14.dp))
            Headline("Make it fit")
            Under("Pick a video and the size it needs to be. You get a smaller copy, and the original stays as it is.")
        }
        RoundButton(Glyph.SETTINGS, "Settings", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), onSettings)
    }
}

@Composable
fun ReadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = "Reading the video" }, color = LocalShades.current.main, trackColor = LocalShades.current.raised)
    }
}

private val quickSizes = listOf(5, 10, 25, 50, 100, 250, 500, 1000).map { it * MB }

private fun facts(video: Video) = listOfNotNull(
    sizeText(video.bytes),
    lengthText(video.millis),
    resolutionText(video.shortSide),
    "${video.fps.toInt()} fps",
    if (video.hdr) "HDR" else null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadyScreen(chosen: Chosen, onBack: () -> Unit, onShrink: (Plan) -> Unit) {
    val shades = LocalShades.current
    val video = chosen.video
    val offered = remember(video) { quickSizes.filter { it < video.bytes * 0.9 }.takeLast(6) }
    // Null means the size is being typed instead.
    var quick by rememberSaveable { mutableStateOf(offered.lastOrNull { it <= video.bytes / 2 } ?: offered.firstOrNull()) }
    var typed by rememberSaveable { mutableStateOf("") }
    var warning by rememberSaveable { mutableStateOf(false) }
    val target = quick ?: parseSize(typed)
    val answer = remember(video, target) { target?.let { answer(video, it) } }
    val works = answer as? Answer.Works

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Shrink a video", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (chosen.picture != null) {
                // A wide video fills the row. A tall one would fill the screen, so it's held to a height.
                val shape = if (video.width > video.height) Modifier.aspectRatio(video.width.toFloat() / video.height) else Modifier.height(260.dp)
                Box(Modifier.fillMaxWidth().then(shape).clip(CardShape).background(shades.surface)) {
                    Image(chosen.picture.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(video.name, color = shades.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(facts(video).joinToString("  ·  "), color = shades.muted, style = MaterialTheme.typography.bodyMedium)
            }

            SectionTitle("How small?", Modifier.padding(top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (size in offered) Pill(sizeText(size), size == quick) { quick = size }
                Pill("Other", quick == null) { quick = null }
            }
            if (quick == null) OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.take(8) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Size in MB") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = TileShape,
            )
            if (target != null && answer != null) Outcome(video, target, answer)
        }
        if (works != null) BigButton(
            "Shrink to ${sizeText(works.plan.target)}",
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            glyph = Glyph.SMALLER,
        ) { if (works.plan.lowers || works.plan.rough) warning = true else onShrink(works.plan) }
    }

    if (warning && works != null) Ask(
        title = "Lower the quality to fit?",
        about = warningText(video, works),
        yes = "Shrink anyway",
        no = "Go back",
        onNo = { warning = false },
    ) {
        warning = false
        onShrink(works.plan)
    }
}

/** What the picture goes from and to, such as "from 4K to 1080p". */
private fun changes(video: Video, plan: Plan) = listOfNotNull(
    if (plan.lowersResolution) "from ${resolutionText(video.shortSide)} to ${resolutionText(plan.shortSide)}" else null,
    if (plan.lowersFps) "from ${video.fps.toInt()} to ${plan.fps} frames a second" else null,
).joinToString(", and ")

internal fun warningText(video: Video, works: Answer.Works): String {
    val plan = works.plan
    return listOfNotNull(
        if (plan.lowers) "To fit ${sizeText(plan.target)}, this goes ${changes(video, plan)}." else null,
        if (plan.rough) "It will still look blocky, because that's very small for a video this long." else null,
        works.keepsPicture?.let { "To keep it as it is, choose ${sizeText(it)} or more." },
    ).joinToString(" ")
}

/** What will come out, before anything is done. */
@Composable
private fun Outcome(video: Video, target: Long, answer: Answer) {
    val shades = LocalShades.current
    Card {
        when (answer) {
            Answer.AlreadyFits -> Note(shades.link, Glyph.CHECK, "It's already under ${sizeText(target)}", "Choose something below ${sizeText(video.bytes)} to shrink it.")
            is Answer.TooSmall -> Note(shades.warn, Glyph.WARN, "Too small for this video", "At ${lengthText(video.millis)} long, the smallest that's still watchable is ${sizeText(answer.smallest)}.")
            is Answer.Works -> {
                val plan = answer.plan
                Text("You'll get", color = shades.muted, style = MaterialTheme.typography.bodyMedium)
                Text("About ${sizeText(plan.expected)}", color = shades.text, style = MaterialTheme.typography.headlineMedium)
                Text("${resolutionText(plan.shortSide)}  ·  ${plan.fps} fps  ·  MP4", color = shades.text, style = MaterialTheme.typography.bodyLarge)
                if (plan.lowers || plan.rough) Spacer(Modifier.height(12.dp))
                if (plan.lowers || plan.rough) Note(shades.warn, Glyph.WARN, if (plan.rough) "This will look blocky" else "Lower quality than the original", warningText(video, answer))
                if (video.hdr) {
                    Spacer(Modifier.height(12.dp))
                    Note(shades.link, Glyph.VIDEO, "HDR becomes normal colour", "The copy can't hold HDR, and would look washed out if it was left.")
                }
            }
        }
    }
}

@Composable
private fun Note(colour: Color, glyph: Glyph, title: String, about: String) {
    val shades = LocalShades.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlyphIcon(glyph, colour, Modifier.padding(top = 1.dp), size = 22.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colour, style = MaterialTheme.typography.titleSmall)
            Text(about, color = shades.muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun WorkingScreen(working: Stage.Working, onStop: () -> Unit) {
    val shades = LocalShades.current
    val view = LocalView.current
    var asking by rememberSaveable { mutableStateOf(false) }
    val done by animateFloatAsState(working.done, tween(300), label = "done")
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { asking = true }

    val percent = "${(working.done * 100).roundToInt()}%"
    Centred(buttons = { QuietButton("Stop", Modifier.fillMaxWidth()) { asking = true } }) {
        ShrinkingShapes(done, Modifier.size(240.dp))
        Spacer(Modifier.height(18.dp))
        Text(percent, Modifier.says("$percent done"), color = shades.text, style = MaterialTheme.typography.displayMedium)
        Under(
            when {
                working.attempt > 1 -> "It came out a bit too big, so this is try ${working.attempt} at a lower rate."
                else -> timeLeftText(SystemClock.elapsedRealtime() - working.began, working.done) ?: "Shrinking to ${sizeText(working.plan.target)}"
            },
        )
        Text("Keep Proteus open until it's done.", color = shades.muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }

    if (asking) Ask(
        title = "Stop shrinking?",
        about = "What's done so far is thrown away. The original isn't touched.",
        yes = "Stop",
        no = "Keep going",
        onNo = { asking = false },
        danger = true,
        onYes = onStop,
    )
}

@Composable
fun DoneScreen(done: Stage.Done, onSave: () -> Unit, onWatch: () -> Unit, onShare: () -> Unit, onAnother: () -> Unit) {
    val shades = LocalShades.current
    val before = done.chosen.video.bytes
    val saved = done.saved != null
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    Centred(
        buttons = {
            if (!saved) BigButton("Save it", Modifier.fillMaxWidth(), glyph = Glyph.SAVE, onClick = onSave)
            else {
                BigButton("Share", Modifier.fillMaxWidth(), glyph = Glyph.SHARE, onClick = onShare)
                QuietButton("Watch it", Modifier.fillMaxWidth(), glyph = Glyph.PLAY, onClick = onWatch)
            }
            QuietButton("Shrink another", Modifier.fillMaxWidth(), glyph = Glyph.VIDEO, onClick = onAnother)
        },
    ) {
        Headline("It fits")
        Under(
            if (saved) "Saved as ${done.name}, in $SAVED_IN. The original is still where it was."
            else "Choose where to keep it. The original is still where it was.",
        )
        Spacer(Modifier.height(18.dp))
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Bar("Before", before, 1f, SolidColor(shades.muted))
                Bar("After", done.bytes, (done.bytes.toFloat() / before) * grow.value, shades.bars)
                val smaller = (100 - done.bytes * 100.0 / before).toInt()
                Text("$smaller% smaller", color = shades.main, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun Bar(label: String, bytes: Long, part: Float, colour: Brush) {
    val shades = LocalShades.current
    Column(Modifier.says("$label, ${sizeText(bytes)}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(label, Modifier.weight(1f), color = shades.muted, style = MaterialTheme.typography.bodyLarge)
            Text(sizeText(bytes), color = shades.text, style = MaterialTheme.typography.titleMedium)
        }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(shades.raised)) {
            // Never so thin that it disappears.
            Box(Modifier.fillMaxWidth(part.coerceIn(0.03f, 1f)).height(12.dp).clip(CircleShape).background(colour))
        }
    }
}

@Composable
fun FailedScreen(why: String, again: Boolean, onAgain: () -> Unit, onAnother: () -> Unit) {
    val shades = LocalShades.current
    Centred(
        buttons = {
            if (again) BigButton("Try a different size", Modifier.fillMaxWidth(), glyph = Glyph.SMALLER, onClick = onAgain)
            if (again) QuietButton("Choose another video", Modifier.fillMaxWidth(), glyph = Glyph.VIDEO, onClick = onAnother)
            else BigButton("Choose another video", Modifier.fillMaxWidth(), glyph = Glyph.VIDEO, onClick = onAnother)
        },
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(shades.warn.copy(alpha = 0.14f)).border(1.dp, shades.warn.copy(alpha = 0.4f), CircleShape), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.WARN, shades.warn, size = 44.dp)
        }
        Spacer(Modifier.height(10.dp))
        Headline("That didn't work")
        Under(why)
    }
}
