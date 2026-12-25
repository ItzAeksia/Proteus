package io.github.itzaeksia.proteus

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.itzaeksia.proteus.model.Answer
import io.github.itzaeksia.proteus.model.answer
import io.github.itzaeksia.proteus.video.Chosen
import io.github.itzaeksia.proteus.video.Problem
import io.github.itzaeksia.proteus.video.Shrinker
import io.github.itzaeksia.proteus.video.readVideo
import io.github.itzaeksia.proteus.video.saveToGallery
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Really shrinks a made-up clip: 6 seconds of noisy 720p at 60 frames a second, with sound and a location. An emulator
 * has no video chip, so real phones still need trying.
 */
@RunWith(AndroidJUnit4::class)
class ShrinkTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clip = File(context.cacheDir, "clip.mp4")
    private val shrinker = Shrinker(context)
    private val working = File(context.cacheDir, "shrinking")

    @Before
    fun copyClip() {
        InstrumentationRegistry.getInstrumentation().context.assets.open("clip.mp4").use { from -> clip.outputStream().use { from.copyTo(it) } }
    }

    @After
    fun tidy() {
        clip.delete()
        shrinker.clean()
    }

    private fun works(chosen: Chosen, target: Long) = (answer(chosen.video, target) as Answer.Works).plan

    private fun shrink(target: Long): File = runBlocking {
        val chosen = readVideo(context, Uri.fromFile(clip))
        withTimeout(240_000) { shrinker.shrink(chosen, works(chosen, target)) { _, _ -> } }
    }

    private fun <T> facts(path: String, read: (MediaMetadataRetriever) -> T): T {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            return read(retriever)
        } finally {
            retriever.release()
        }
    }

    private fun kinds(path: String): List<String?> {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(path)
            return (0 until extractor.trackCount).map { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME) }.sortedBy { it }
        } finally {
            extractor.release()
        }
    }

    @Test
    fun readsWhatMatters() {
        val chosen = readVideo(context, Uri.fromFile(clip))
        val video = chosen.video
        assertEquals(listOf<Any>(clip.length(), 1280, 720, 60, false, true), listOf(video.bytes, video.width, video.height, video.fps.toInt(), video.hdr, video.hasSound))
        assertEquals(6000.0, video.millis.toDouble(), 100.0)
        assertNotNull(chosen.picture)
    }

    @Test
    fun aRoomyTargetFitsAndKeepsThePicture() {
        val before = clip.readBytes()
        val target = 3_000_000L
        val small = shrink(target)
        assertTrue("${small.length()} is over", small.length() <= target)
        assertTrue("${small.length()} is far under", small.length() > target / 2)
        assertEquals(listOf("audio/mp4a-latm", "video/avc"), kinds(small.path))
        facts(small.path) {
            assertEquals("720", it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
            assertEquals(6000.0, it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toDouble(), 150.0)
        }
        assertArrayEquals("The original changed", before, clip.readBytes())
    }

    @Test
    fun aSmallTargetFitsByLoweringThePicture() {
        val target = 600_000L
        val plan = works(readVideo(context, Uri.fromFile(clip)), target)
        assertTrue(plan.lowersResolution && plan.lowersFps)
        val small = shrink(target)
        assertTrue("${small.length()} is over", small.length() <= target)
        facts(small.path) {
            assertEquals(plan.shortSide.toString(), it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
            val frames = it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)!!.toInt()
            assertEquals(180.0, frames.toDouble(), 15.0)
        }
    }

    @Test
    fun whereItWasFilmedIsRemoved() {
        assertNotNull("The clip should have a location to lose", facts(clip.path) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION) })
        val small = shrink(2_000_000)
        assertNull(facts(small.path) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION) })
        // Not 1904, which is what a missing date turns into.
        assertTrue(facts(small.path) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE) }!!.startsWith("20"))
    }

    @Test
    fun theCopyLandsInTheGallery() {
        val small = shrink(2_000_000)
        val uri = saveToGallery(context, small, "Proteus test")!!
        try {
            assertEquals(small.length(), context.contentResolver.openInputStream(uri)!!.use { it.readBytes().size.toLong() })
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }

    @Test
    fun aCopyStoppedAtTheLastMomentIsTakenBack() {
        assertNull(saveToGallery(context, clip, "Proteus unwanted") { false })
        val columns = arrayOf(MediaStore.Video.Media._ID)
        context.contentResolver.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, columns, "${MediaStore.Video.Media.DISPLAY_NAME} LIKE 'Proteus unwanted%'", null, null)!!.use {
            assertEquals(0, it.count)
        }
    }

    @Test
    fun stoppingHalfwayLeavesNothingBehind() = runBlocking {
        val chosen = readVideo(context, Uri.fromFile(clip))
        val moving = CompletableDeferred<Unit>()
        val job = launch(Dispatchers.Default) { shrinker.shrink(chosen, works(chosen, 3_000_000)) { _, done -> if (done > 0f) moving.complete(Unit) } }
        withTimeout(60_000) { moving.await() }
        job.cancelAndJoin()
        assertEquals(emptyList<String>(), working.list().orEmpty().toList())
        assertTrue(clip.exists())
    }

    @Test
    fun aFileThatIsNotAVideoIsExplained() {
        val fake = File(context.cacheDir, "fake.mp4").apply { writeText("not a video at all") }
        try {
            val problem = assertThrows(Problem::class.java) { readVideo(context, Uri.fromFile(fake)) }
            assertFalse(problem.message.isNullOrBlank())
        } finally {
            fake.delete()
        }
    }
}
