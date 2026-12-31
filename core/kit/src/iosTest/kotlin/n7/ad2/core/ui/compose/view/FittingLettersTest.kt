package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** On the iPhone itself: there Compose never says that a line ended with "…", on Android it does. */
@OptIn(ExperimentalComposeUiApi::class)
class FittingLettersTest {

    @Test
    fun `a name that is wider than its place is made smaller and is read whole`() {
        val shown = show("Keeper of the Light", width = 120)
        assertFalse(shown.multiParagraph.didExceedMaxLines)
        assertTrue(shown.layoutInput.style.fontSize.value in 10f..<20f)
    }

    @Test
    fun `a name that has its place is not made smaller`() = assertEquals(20.sp, show("Axe", width = 120).layoutInput.style.fontSize)

    @Test
    fun `the letters are never smaller than the smallest`() = assertEquals(10.sp, show("Keeper of the Light", width = 40).layoutInput.style.fontSize)

    @Test
    fun `two lines are filled before the letters are made smaller`() = assertEquals(20.sp, show("Keeper of the Light", width = 120, lines = 2).layoutInput.style.fontSize)

    /** The long explanations of a patch are folded: without it the iPhone has no way to read them to the end. */
    @Test
    fun `it is known that a text has more lines than are shown`() {
        val table = List(30) { "Level $it" }.joinToString("\n")
        assertTrue(show(table, width = 120, lines = 4).isCut())
        assertFalse(show("Level 1", width = 120, lines = 4).isCut())
    }

    private fun show(text: String, width: Int, lines: Int = 1): TextLayoutResult {
        var shown: TextLayoutResult? = null
        val scene = ImageComposeScene(400, 200, Density(1f)) {
            BasicText(text, Modifier.width(width.dp), onTextLayout = { shown = it }, overflow = TextOverflow.Ellipsis, maxLines = lines, autoSize = FittingLetters(smallest = 10.sp, largest = 20.sp))
        }
        scene.render()
        scene.close()
        return checkNotNull(shown)
    }
}
