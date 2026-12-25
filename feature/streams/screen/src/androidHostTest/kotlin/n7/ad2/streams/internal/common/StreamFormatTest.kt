package n7.ad2.streams.internal.common

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru")
internal class StreamFormatTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the time on air has two digits after the hours`() {
        assertEquals("5:41:12", uptimeText(1_000, 1_000 + ((5 * 60 + 41) * 60 + 12) * 1_000L))
        assertEquals("100:00:05", uptimeText(1, 360_005_001))
        assertEquals("the clocks do not agree", "0:00:00", uptimeText(5_000, 1_000))
        assertEquals("", uptimeText(0, 1_000))
    }

    @Test
    fun `many viewers are thousands`() {
        Locale.setDefault(Locale("ru"))
        val texts = mutableMapOf<Int, String>()
        compose.setContent { listOf(7, 9_841, 10_150, 48_250).forEach { texts[it] = viewersText(it) } }
        compose.waitForIdle()
        assertEquals(mapOf(7 to "7", 9_841 to "9\u00a0841", 10_150 to "10,1 тыс.", 48_250 to "48,3 тыс."), texts)
    }
}
