package io.github.itzaeksia.proteus.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.itzaeksia.proteus.Stage
import io.github.itzaeksia.proteus.data.ReadingFont
import io.github.itzaeksia.proteus.data.Settings
import io.github.itzaeksia.proteus.model.MB
import io.github.itzaeksia.proteus.model.Answer
import io.github.itzaeksia.proteus.model.Plan
import io.github.itzaeksia.proteus.model.Video
import io.github.itzaeksia.proteus.model.answer
import io.github.itzaeksia.proteus.theme.LocalShades
import io.github.itzaeksia.proteus.theme.Palette
import io.github.itzaeksia.proteus.theme.ProteusTheme
import io.github.itzaeksia.proteus.video.Chosen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Uses the real screens with a made-up video, and saves a picture of each to build/screens. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class ScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val video = Video("20261224_181502", 390 * MB, 42_000, 3840, 2160, 60f, hdr = true, soundRate = 256_000)
    private val chosen = Chosen(Uri.parse("content://made/up"), video, sunset())
    private val plan get() = (answer(video, 25 * MB) as Answer.Works).plan

    private fun sunset(): Bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888).also {
        val sky = LinearGradient(0f, 0f, 0f, 540f, intArrayOf(0xFF2A1560.toInt(), 0xFFFF4FB0.toInt(), 0xFFFFC75A.toInt()), null, Shader.TileMode.CLAMP)
        Canvas(it).drawRect(0f, 0f, 960f, 540f, Paint().apply { shader = sky })
    }

    private fun show(palette: Palette, settings: Settings = Settings(), content: @Composable () -> Unit) {
        compose.setContent {
            ProteusTheme(settings, palette) { Box(Modifier.fillMaxSize().background(LocalShades.current.bg)) { content() } }
        }
        compose.waitForIdle()
    }

    private fun shoot(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `the first screen has one thing to do`() {
        var picked = false
        show(Palette.NIGHT) { StartScreen({ picked = true }, {}) }
        compose.mainClock.advanceTimeBy(2500)
        shoot("start")
        compose.onNodeWithText("Choose a video").performClick()
        assertTrue(picked)
    }

    @Test
    fun `lowering the quality is warned about first`() {
        var began: Plan? = null
        show(Palette.NIGHT) { ReadyScreen(chosen, {}) { began = it } }
        compose.onNodeWithText("25 MB").performClick().assertIsSelected()
        shoot("ready")
        compose.onNodeWithText("Shrink to 25 MB").performClick()
        compose.onNodeWithText("Lower the quality to fit?").assertIsDisplayed()
        assertNull(began)
        compose.onNodeWithText("Go back").performClick()
        assertNull(began)
        compose.onNodeWithText("Shrink to 25 MB").performClick()
        compose.onNodeWithText("Shrink anyway").performClick()
        assertEquals(25 * MB, assertNotNull(began).target)
    }

    @Test
    fun `a size that keeps the picture starts straight away`() {
        var began: Plan? = null
        val easy = Chosen(chosen.uri, video.copy(width = 1920, height = 1080, fps = 30f, hdr = false), chosen.picture)
        show(Palette.LIGHT) { ReadyScreen(easy, {}) { began = it } }
        compose.onNodeWithText("100 MB").performClick()
        shoot("ready-light")
        compose.onNodeWithText("Shrink to 100 MB").performClick()
        assertEquals(false, assertNotNull(began).lowers)
    }

    @Test
    fun `a size can be typed, and a hopeless one is explained`() {
        val film = Chosen(chosen.uri, Video("Wedding", 4_500 * MB, 7_200_000, 1920, 1080, 25f), null)
        show(Palette.POSEIDON) { ReadyScreen(film, {}) {} }
        compose.onNodeWithText("Other").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextInput("8")
        compose.onNodeWithText("Too small for this video").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Shrink to 8 MB").assertDoesNotExist()
        shoot("too-small")
    }

    @Test
    fun `stopping is asked about first`() {
        var stopped = false
        show(Palette.NIGHT) { WorkingScreen(Stage.Working(chosen, plan, 1, 0.42f, SystemClock.elapsedRealtime() - 20_000), { stopped = true }) }
        compose.mainClock.advanceTimeBy(600)
        shoot("working")
        compose.onNodeWithContentDescription("42% done").assertIsDisplayed()
        compose.onNodeWithText("Stop").performClick()
        compose.onNodeWithText("Keep going").performClick()
        assertEquals(false, stopped)
    }

    @Test
    fun `the end shows what was saved`() {
        val done = Stage.Done(chosen, plan, 23_800_000, "20261224_181502 25 MB", File("x"), Uri.parse("content://made/copy"))
        show(Palette.NIGHT) { DoneScreen(done, {}, {}, {}, {}) }
        compose.mainClock.advanceTimeBy(1500)
        shoot("done")
        compose.onNodeWithText("93% smaller").assertExists()
        compose.onNodeWithText("Save it").assertDoesNotExist()
    }

    @Test
    fun `older phones are asked where to save`() {
        var asked = false
        show(Palette.APOLLO) { DoneScreen(Stage.Done(chosen, plan, 23_800_000, "clip 25 MB", File("x"), null), { asked = true }, {}, {}, {}) }
        compose.onNodeWithText("Share").assertDoesNotExist()
        compose.onNodeWithText("Save it").performClick()
        assertTrue(asked)
    }

    @Test
    fun `a failure says why and offers a way on`() {
        show(Palette.HADES) { FailedScreen("There isn't enough free space. Clear about 120 MB and try again.", true, {}, {}) }
        shoot("failed")
        compose.onNodeWithText("Try a different size").assertIsDisplayed()
    }

    @Test
    fun `settings and look`() {
        var page by mutableStateOf(0)
        show(Palette.NIGHT) { if (page == 0) SettingsScreen(Settings(), {}, { page = 1 }, {}) else LookScreen(Settings(), {}, {}) }
        shoot("settings")
        compose.onNodeWithText("Look").performClick()
        compose.onNodeWithText("Match my phone").assertIsDisplayed()
        shoot("look")
    }

    // The largest text, on a small screen: every button still has to be reachable.
    private val large = Settings(textScale = 1.6f, font = ReadingFont.ATKINSON)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `large text, choosing a size`() {
        show(Palette.LIGHT, large) { ReadyScreen(chosen, {}) {} }
        compose.onNodeWithText("25 MB").performScrollTo().performClick()
        shoot("large-ready")
        compose.onNodeWithText("Shrink to 25 MB").assertIsDisplayed().performClick()
        compose.onNodeWithText("Shrink anyway").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `large text, the end`() {
        show(Palette.NIGHT, large) { DoneScreen(Stage.Done(chosen, plan, 23_800_000, "20261224_181502 25 MB", File("x"), Uri.EMPTY), {}, {}, {}, {}) }
        shoot("large-done")
        for (button in listOf("Share", "Watch it", "Shrink another")) compose.onNodeWithText(button).assertIsDisplayed()
    }
}
