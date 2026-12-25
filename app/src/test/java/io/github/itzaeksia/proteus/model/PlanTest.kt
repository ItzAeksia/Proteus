package io.github.itzaeksia.proteus.model

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanTest {
    private val phone = Video("clip", 390 * MB, 42_000, 3840, 2160, 60f, hdr = true, soundRate = 256_000)
    private val short = Video("short", 40 * MB, 20_000, 1080, 1920, 30f, soundRate = 128_000)

    private fun works(video: Video, target: Long) = assertIs<Answer.Works>(answer(video, target))

    /** What the plan would come to if the phone hit its rates exactly. */
    private fun size(video: Video, plan: Plan): Double {
        val sound = if (video.hasSound) plan.soundRate ?: video.soundRate ?: 0 else 0
        return (plan.videoRate + sound).toDouble() * video.millis / 8000
    }

    @Test
    fun `every plan lands under its target but not far under`() {
        for (video in listOf(phone, short, phone.copy(hasSound = false, soundRate = null), short.copy(soundRate = null, millis = 600_000, bytes = 900 * MB))) {
            for (target in listOf(5, 10, 25, 50, 100, 250).map { it * MB }) {
                val plan = (answer(video, target) as? Answer.Works)?.plan ?: continue
                val size = size(video, plan)
                assertTrue(size < target * 0.96, "${sizeText(target)} came to $size")
                assertTrue(size > target * 0.85, "${sizeText(target)} only came to $size")
            }
        }
    }

    @Test
    fun `a roomy target changes nothing about the picture`() {
        val plan = works(short, 25 * MB).plan
        assertEquals(listOf<Any>(1080, 30, false, false), listOf(plan.shortSide, plan.fps, plan.lowersResolution, plan.lowersFps))
    }

    @Test
    fun `frames go before pixels`() {
        val plan = works(phone, 130 * MB).plan
        assertEquals(listOf<Any>(2160, 30, false, true), listOf(plan.shortSide, plan.fps, plan.lowersResolution, plan.lowersFps))
    }

    @Test
    fun `a small target lowers the resolution, and says what would keep it`() {
        val answer = works(phone, 25 * MB)
        assertEquals(1080, answer.plan.shortSide)
        assertTrue(answer.plan.lowers)
        val keeps = assertNotNull(answer.keepsPicture)
        assertTrue(!works(phone, keeps).plan.lowers, "$keeps should keep everything")
        assertTrue(works(phone, keeps - 3 * MB).plan.lowers, "$keeps should be the least that does")
    }

    @Test
    fun `nothing is promised that isn't smaller than the original`() {
        assertNull(works(phone.copy(bytes = 60 * MB), 25 * MB).keepsPicture)
    }

    @Test
    fun `an impossible target gives the smallest that works`() {
        val film = Video("film", 4_500 * MB, 7_200_000, 1920, 1080, 24f)
        val smallest = assertIs<Answer.TooSmall>(answer(film, 10 * MB)).smallest
        val plan = works(film, smallest).plan
        assertTrue(plan.rough)
        assertEquals(240, plan.shortSide)
    }

    @Test
    fun `a file that already fits is left alone`() {
        assertEquals(Answer.AlreadyFits, answer(short, 40 * MB))
        assertEquals(Answer.AlreadyFits, answer(short, 100 * MB))
    }

    @Test
    fun `slow motion and 8K come down to what a phone can write`() {
        val slow = works(short.copy(fps = 240f, bytes = 500 * MB), 400 * MB).plan
        assertEquals(listOf<Any>(60, true), listOf(slow.fps, slow.lowersFps))
        val huge = works(phone.copy(width = 7680, height = 4320, bytes = 900 * MB, fps = 30f), 800 * MB)
        assertEquals(listOf<Any>(2160, true), listOf(huge.plan.shortSide, huge.plan.lowersResolution))
        assertNull(huge.keepsPicture)
    }

    @Test
    fun `sound that's already small is kept as it is`() {
        assertNull(works(short, 25 * MB).plan.soundRate)
        assertEquals(128_000, works(short.copy(soundRate = 320_000), 25 * MB).plan.soundRate)
        // Not a kind that can be kept.
        assertEquals(128_000, works(short.copy(soundRate = null), 25 * MB).plan.soundRate)
        assertNull(works(short.copy(hasSound = false, soundRate = null), 25 * MB).plan.soundRate)
    }

    @Test
    fun `a try that came out too big gets a lower rate`() {
        val plan = works(short, 10 * MB).plan
        val next = plan.tighter(12 * MB)
        assertEquals(0.768, next.videoRate.toDouble() / plan.videoRate, 0.001)
        assertEquals(plan.copy(videoRate = 0), next.copy(videoRate = 0))
    }

    @Test
    fun `a tiny picture is never made bigger`() {
        val plan = works(Video("old", 3 * MB, 10_000, 176, 144, 15f), 2 * MB).plan
        assertEquals(listOf<Any>(144, 15, false), listOf(plan.shortSide, plan.fps, plan.lowers))
    }
}
