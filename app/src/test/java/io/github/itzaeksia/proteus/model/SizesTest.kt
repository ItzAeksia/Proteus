package io.github.itzaeksia.proteus.model

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SizesTest {
    @Test
    fun `sizes never read bigger than they are`() {
        assertEquals("9.9 MB", sizeText(9_960_000))
        assertEquals("10 MB", sizeText(10_999_999))
        assertEquals("5 MB", sizeText(5 * MB))
        assertEquals("4.5 GB", sizeText(4_500 * MB))
        assertEquals("80 KB", sizeText(80_500))
    }

    @Test
    fun `typed sizes`() {
        assertEquals(8 * MB, parseSize(" 8 "))
        assertEquals(2_500_000, parseSize("2,5"))
        for (bad in listOf("", "0", "-4", "ten", "1.2.3", "NaN")) assertNull(parseSize(bad), bad)
    }

    @Test
    fun `lengths and resolutions`() {
        assertEquals("0:42", lengthText(42_300))
        assertEquals("1:02:05", lengthText(3_725_000))
        assertEquals(listOf("4K", "1080p", "8K"), listOf(2160, 1080, 4320).map(::resolutionText))
    }

    @Test
    fun `time left waits until there's enough to go on`() {
        assertNull(timeLeftText(1000, 0.5f))
        assertNull(timeLeftText(9000, 0.01f))
        assertEquals("About 30 seconds left", timeLeftText(10_000, 0.25f))
        assertEquals("About 3 minutes left", timeLeftText(60_000, 0.25f))
        assertEquals("Nearly done", timeLeftText(60_000, 0.95f))
    }
}
