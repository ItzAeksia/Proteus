package io.github.itzaeksia.proteus

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.itzaeksia.proteus.data.Settings
import io.github.itzaeksia.proteus.model.MB
import io.github.itzaeksia.proteus.model.Plan
import io.github.itzaeksia.proteus.model.Video
import io.github.itzaeksia.proteus.theme.Palette
import io.github.itzaeksia.proteus.theme.ProteusTheme
import io.github.itzaeksia.proteus.ui.Ask
import io.github.itzaeksia.proteus.ui.ReadyScreen
import io.github.itzaeksia.proteus.video.Chosen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The warning before lowering the quality, at both ends of the text size. */
@RunWith(AndroidJUnit4::class)
class DialogsTest {
    @get:Rule
    val compose = createComposeRule()

    private val chosen = Chosen(Uri.EMPTY, Video("clip", 390 * MB, 42_000, 3840, 2160, 60f, hdr = true, soundRate = 256_000), null)

    private fun warn(name: String, settings: Settings) {
        val began = mutableListOf<Plan>()
        compose.setContent { ProteusTheme(settings, Palette.NIGHT) { ReadyScreen(chosen, {}) { began += it } } }
        // 100 MB is chosen to begin with, which needs fewer pixels than 4K.
        compose.onNodeWithText("Shrink to 100 MB").performClick()
        compose.onNodeWithText("Shrink anyway").assertIsDisplayed()
        compose.onNodeWithText("Go back").assertIsDisplayed()
        InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { folder ->
            val picture = compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
            File(folder, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue(began.isEmpty())
        compose.onNodeWithText("Shrink anyway").performClick()
        compose.waitForIdle()
        assertTrue(began.single().lowers)
    }

    @Test
    fun theWarning() = warn("warning", Settings())

    @Test
    fun theWarningInLargeText() = warn("warning-large", Settings(textScale = 1.6f))

    @Test
    fun popUpsFollowTheTextSize() {
        var settings by mutableStateOf(Settings())
        compose.setContent { ProteusTheme(settings, Palette.NIGHT) { Ask("Title", "About", "Yes", "No", {}) {} } }
        val before = compose.onNodeWithText("Title").fetchSemanticsNode().size.height
        settings = Settings(textScale = 1.6f)
        compose.waitForIdle()
        val after = compose.onNodeWithText("Title").fetchSemanticsNode().size.height
        // Newer Android makes large text grow less than small text, so a heading doesn't reach the full 1.6.
        assertTrue("$before to $after", after > before * 1.2)
    }
}
