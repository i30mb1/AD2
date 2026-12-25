package n7.ad2.sections.internal

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-mdpi")
internal class SlidingMenuTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val state = SlidingMenuState()
    private var built = 0
    private var menuTouches = 0
    private var menuWidth = 210

    private fun show() = compose.setContent {
        SlidingMenu(state, menuWidth = menuWidth.dp, menu = { Box(Modifier.fillMaxSize().clickable { menuTouches++ }) { Text("the card") } }) {
            SideEffect { built++ }
            Column(Modifier.testTag("screen").fillMaxSize().verticalScroll(rememberScrollState())) { repeat(50) { Text("line $it", Modifier.fillMaxWidth().height(40.dp)) } }
        }
    }

    private fun screen() = compose.onNodeWithTag("screen").getBoundsInRoot()
    private fun touch(touch: TouchInjectionScope.() -> Unit) {
        compose.onRoot().performTouchInput(touch)
        compose.waitForIdle()
    }

    /** Slow: where the finger lets go decides, not how fast it went. */
    private fun drag(from: Float, by: Float) = touch {
        down(Offset(from, 400f))
        repeat(20) {
            advanceEventTime(50)
            moveBy(Offset(by / 20, 0f))
        }
        advanceEventTime(300)
        up()
    }

    @Test
    fun `at first the screen lies small on the right as on Android`() {
        show()
        // 60 percent of 400 in the middle and 130 to the right
        assertEquals(210f, screen().left.value, 1f)
        assertEquals(0f, state.openPart, 0f)
        assertTrue(state.isMenuSeen)
    }

    @Test
    fun `the screen is pulled over the menu and pushed back`() {
        show()
        drag(from = 300f, by = -110f)
        assertEquals(1f, state.openPart, 0f)
        assertEquals(0f, screen().left.value, 0f)
        assertEquals(400f, screen().width.value, 0f)
        assertEquals(false, state.isMenuSeen)

        drag(from = 100f, by = 110f)
        assertEquals(0f, state.openPart, 0f)
        assertEquals(210f, screen().left.value, 1f)
    }

    @Test
    fun `a finger that changed its mind leaves everything as it was`() {
        show()
        drag(from = 300f, by = -40f)
        assertEquals(0f, state.openPart, 0f)
    }

    @Test
    fun `a quick short flick is enough`() {
        show()
        touch {
            down(Offset(300f, 400f))
            repeat(4) {
                advanceEventTime(10)
                moveBy(Offset(-14f, 0f))
            }
            up()
        }
        assertEquals(1f, state.openPart, 0f)
    }

    @Test
    fun `a list is scrolled and the menu does not move`() {
        show()
        compose.runOnUiThread { state.openAtOnce() }
        compose.waitForIdle()
        touch {
            down(Offset(200f, 600f))
            repeat(10) {
                advanceEventTime(16)
                moveBy(Offset(4f, -40f))
            }
            up()
        }
        assertEquals(1f, state.openPart, 0f)
    }

    @Test
    fun `what the screen covers is neither touched nor read aloud`() {
        show()
        touch { click(Offset(100f, 400f)) }
        assertEquals(1, menuTouches)
        compose.onAllNodesWithText("the card").assertCountEquals(1)
        compose.runOnUiThread { state.openAtOnce() }
        compose.waitForIdle()
        touch { click(Offset(100f, 400f)) }
        assertEquals(1, menuTouches)
        compose.onAllNodesWithText("the card").assertCountEquals(0)
    }

    /** Of a player with large letters or of a phone whose camera is at the left edge. */
    @Test
    fun `the screen leaves a wide menu whole`() {
        menuWidth = 270
        show()
        assertEquals(270f, screen().left.value, 1f)
        drag(from = 350f, by = -170f)
        assertEquals(1f, state.openPart, 0f)
    }

    @Test
    fun `the screen is not built anew while it moves`() {
        show()
        compose.waitForIdle()
        val before = built
        drag(from = 300f, by = -110f)
        assertEquals(before, built)
    }
}
