package n7.ad2.sections.internal

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class SectionFrameTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var window by mutableStateOf(IntSize(400, 850))

    /** On the iPhone nothing is saved and brought back: what is built anew has lost its scroll, its filter and the match that was open. */
    @Test
    fun `a turn moves the bar and keeps the section as it is`() {
        var built = 0
        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides info()) {
                SectionFrame(Section.HEROES, onPick = {}) { Text("the section " + remember { ++built }) }
            }
        }
        val section = compose.onNodeWithText("the section 1")
        section.assertLeftPositionInRootIsEqualTo(0.dp)
        assertEquals(1, tabs().map { it.top }.distinct().size)

        window = IntSize(850, 400)
        compose.waitForIdle()

        section.assertLeftPositionInRootIsEqualTo(80.dp)
        assertEquals(1, tabs().map { it.left }.distinct().size)

        window = IntSize(400, 850)
        compose.waitForIdle()

        section.assertLeftPositionInRootIsEqualTo(0.dp)
    }

    /** The monitor of the first screen of the match is drawn wider than its place. */
    @Test
    fun `what sticks out of a section does not cover the bar`() {
        window = IntSize(850, 400)
        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides info()) {
                SectionFrame(Section.MATCH, onPick = {}) { Box(Modifier.offset((-60).dp).size(200.dp).background(Color.Green)) }
            }
        }

        val pixels = compose.onRoot().captureToImage().toPixelMap()

        assertEquals(0, (0 until 80).count { x -> (0 until pixels.height).any { y -> pixels[x, y] == Color.Green } })
        assertEquals(Color.Green, pixels[100, 100])
    }

    private fun info() = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize = window
    }

    private fun tabs() = listOf("Heroes", "Items", "My match", "News", "Games").map { compose.onNodeWithText(it).getUnclippedBoundsInRoot() }
}
