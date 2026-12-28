package n7.ad2.ios

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The screen of an iPhone Pro goes from 60 frames a second to 120 and back while nothing is wrong. */
internal class FramesTest {

    private val usual = 1.0 / 60
    private val fast = 1.0 / 120

    @Test
    fun `a screen that becomes faster has no late frame`() = assertFalse(isLate(passed = usual, before = usual, next = fast))

    @Test
    fun `a screen that becomes slower has no late frame`() = assertFalse(isLate(passed = usual, before = fast, next = usual))

    @Test
    fun `a missed frame is late`() {
        assertTrue(isLate(passed = usual * 2, before = usual, next = usual))
        assertTrue(isLate(passed = fast * 2, before = fast, next = fast))
    }
}
