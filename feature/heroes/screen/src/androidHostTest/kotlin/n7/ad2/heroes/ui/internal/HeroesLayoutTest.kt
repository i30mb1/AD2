package n7.ad2.heroes.ui.internal

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.feature.heroes.ui.internal.HeroesScreen
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.HeroAttribute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The names on the portraits are read whole on every screen, the chips scroll from edge to edge. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class HeroesLayoutTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val names = listOf("Axe", "Centaur Warrunner", "Legion Commander", "Treant Protector", "Phantom Assassin", "Keeper of the Light", "Outworld Destroyer", "Ancient Apparition", "Nature's Prophet", "Bristleback")

    private var drafts = 0

    private fun show() = compose.setContent {
        AppTheme(isDarkTheme = true) { HeroesScreen(listOf(VOHero.Header(HeroAttribute.STRENGTH)) + names.map { VOHero.Body(it, "", viewedByUser = true) }, "", {}, {}, { drafts++ }, openPart = { 1f }) }
    }

    private fun layoutOf(name: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(name, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun isCut(name: String): Boolean = layoutOf(name).let { it.didOverflowHeight || it.isLineEllipsized(it.lineCount - 1) }

    private fun assertNamesAreWhole() {
        show()
        assertEquals(emptyList<String>(), names.filter(::isCut))
    }

    @Test
    fun `the names are whole on a phone`() = assertNamesAreWhole()

    @Test
    @Config(fontScale = 1.35f)
    fun `the names are whole with large letters`() = assertNamesAreWhole()

    @Test
    @Config(qualifiers = "w820dp-h1180dp-mdpi", fontScale = 1.35f)
    fun `the names are whole on a tablet`() = assertNamesAreWhole()

    @Test
    @Config(qualifiers = "w360dp-h763dp-mdpi", fontScale = 2f)
    fun `two lines of the largest letters stay inside of the tile`() {
        show()
        val tile = compose.onNodeWithText("Legion Commander").getUnclippedBoundsInRoot()
        val name = compose.onNodeWithText("Legion Commander", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertFalse("$name is outside of $tile", name.top < tile.top || name.bottom > tile.bottom)
    }

    @Test
    @Config(qualifiers = "w360dp-h763dp-mdpi", fontScale = 2f)
    fun `the names are whole with the largest letters of Android`() {
        assertNamesAreWhole()
        assertEquals("a word is broken", 1, layoutOf("Bristleback").lineCount)
    }

    @Test
    fun `the chips scroll from edge to edge`() {
        show()
        val row = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).getUnclippedBoundsInRoot()
        assertEquals(0f, row.left.value, .1f)
        assertEquals(390f, row.right.value, .1f)
    }

    /** On a narrow phone the search has only the place that the title leaves it. */
    @Test
    @Config(qualifiers = "ru-w320dp-h568dp-mdpi", fontScale = 2f)
    fun `the way to the draft is under the search and takes nothing from it`() {
        show()
        val title = compose.onNodeWithText("Герои").getUnclippedBoundsInRoot()
        val search = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        val draft = compose.onNodeWithText("Подобрать героя против врагов")
        val bounds = draft.getUnclippedBoundsInRoot()

        // the icon of the search and the edges are the rest
        assertTrue("the search $search", search.right > 260.dp && search.left - title.right < 60.dp)
        assertTrue("$bounds is under $search", bounds.top >= search.bottom)
        assertTrue("$bounds is for a finger", bounds.height >= 48.dp && bounds.width > 290.dp)
        assertFalse("it is cut", isCut("Подобрать героя против врагов"))

        draft.performClick()
        assertEquals(1, drafts)
    }
}
