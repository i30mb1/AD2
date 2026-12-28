package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class SectionTitleTest {

    @get:Rule val compose = createComposeRule()

    private fun show(title: String, trailing: String?) = compose.setContent {
        AppTheme { SectionTitle(title, Modifier.width(300.dp), trailing) }
    }

    private fun isCut(text: String): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().let { it.didOverflowHeight || it.isLineEllipsized(it.lineCount - 1) }
    }

    @Test
    fun `a long note goes under the title and leaves it whole`() {
        show("Прокачка способностей", "популярная в про-матчах")
        assertFalse(isCut("ПРОКАЧКА СПОСОБНОСТЕЙ"))
        assertFalse(isCut("популярная в про-матчах"))
        val title = compose.onNodeWithText("ПРОКАЧКА СПОСОБНОСТЕЙ").getUnclippedBoundsInRoot()
        val note = compose.onNodeWithText("популярная в про-матчах").getUnclippedBoundsInRoot()
        assertTrue("$note is not under $title", note.top >= title.bottom)
        assertEquals("they begin at one line", 12f, note.left.value, 1f)
    }

    @Test
    fun `a short count stays at the right edge`() {
        show("Ловкость", "31")
        assertEquals(300f, compose.onNodeWithText("31").getUnclippedBoundsInRoot().right.value, 1f)
        assertTrue(compose.onNodeWithText("31").getUnclippedBoundsInRoot().top < compose.onNodeWithText("ЛОВКОСТЬ").getUnclippedBoundsInRoot().bottom)
    }

    @Test
    @Config(fontScale = 1.2f)
    fun `a short count stays at the right edge of a title of two lines`() {
        show("Дополнительная информация", "5")
        assertFalse(isCut("ДОПОЛНИТЕЛЬНАЯ ИНФОРМАЦИЯ"))
        val title = compose.onNodeWithText("ДОПОЛНИТЕЛЬНАЯ ИНФОРМАЦИЯ").getUnclippedBoundsInRoot()
        val count = compose.onNodeWithText("5").getUnclippedBoundsInRoot()
        assertEquals(300f, count.right.value, 1f)
        assertEquals("$count is not in the middle of $title", (title.top + title.bottom).value / 2, (count.top + count.bottom).value / 2, 1f)
    }

    @Test
    @Config(fontScale = 2f)
    fun `a word is not broken to make room for a count`() {
        show("Дополнительная информация", "31")
        val title = compose.onNodeWithText("ДОПОЛНИТЕЛЬНАЯ ИНФОРМАЦИЯ").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithText("31").getUnclippedBoundsInRoot().top >= title.bottom)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `a title longer than the screen takes the second line`() {
        show("Винрейт по длительности матча", null)
        assertFalse(isCut("ВИНРЕЙТ ПО ДЛИТЕЛЬНОСТИ МАТЧА"))
    }

    @Test
    @Config(fontScale = 2f, qualifiers = "w360dp-h640dp")
    fun `the longest title is whole with the largest letters`() {
        show("Винрейт по длительности матча", null)
        assertFalse(isCut("ВИНРЕЙТ ПО ДЛИТЕЛЬНОСТИ МАТЧА"))
    }

    @Test
    @Config(fontScale = 2f)
    fun `a chip grows with its letters`() {
        compose.setContent { AppTheme { FilterChip("Расходуемые", isSelected = false, onClick = {}) } }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Расходуемые", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().didOverflowHeight)
    }
}
