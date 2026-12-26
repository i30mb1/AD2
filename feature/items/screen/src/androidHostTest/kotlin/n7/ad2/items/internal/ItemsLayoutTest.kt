package n7.ad2.items.internal

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.items.internal.model.ItemUI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The names and the prices on the tiles are read whole on every screen, the chips scroll from edge to edge. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ItemsLayoutTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // eight of three in a row are two rows of four
    private val names = listOf("Faerie Fire", "Dust of Appearance", "Tango", "Healing Salve", "Town Portal Scroll", "Bottle", "Aghanim's Shard", "Infused Raindrops")

    private fun show(count: Int = names.size, titles: List<String> = names) = compose.setContent {
        val items = listOf(ItemUI.Header("Consumables")) + List(count) { ItemUI.Body("item_$it", titles.getOrElse(it) { "Item $it" }, "", viewedByUser = true, cost = 1400 + it) }
        AppTheme(isDarkTheme = true) { ItemsScreen(items, "", {}, {}, openPart = { 1f }) }
    }

    private fun layout(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun isWhole(name: String): Boolean = layout(name).let { layout ->
        val isWordBroken = (0 until layout.lineCount - 1).any { name[layout.getLineEnd(it) - 1] != ' ' }
        !layout.didOverflowHeight && !layout.isLineEllipsized(layout.lineCount - 1) && !isWordBroken
    }

    private fun width(name: String): Float = compose.onNodeWithText(name).getUnclippedBoundsInRoot().run { right - left }.value

    @Test
    fun `the names are whole on a phone`() {
        show()
        assertEquals(emptyList<String>(), names.filterNot(::isWhole))
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the names are whole with large letters`() {
        show()
        assertEquals(emptyList<String>(), names.filterNot(::isWhole))
    }

    @Test
    @Config(qualifiers = "w360dp-h763dp-mdpi", fontScale = 2f)
    fun `the names are whole and not under the price with the largest letters of Android`() {
        show()
        assertEquals(emptyList<String>(), names.filterNot(::isWhole))
        val price = compose.onNodeWithText("1,401", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val name = compose.onNodeWithText("Dust of Appearance", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$name is under $price", name.top >= price.bottom)
    }

    @Test
    @Config(qualifiers = "w360dp-h763dp-mdpi")
    fun `the longest word is not broken in a row of four`() {
        val titles = listOf("Overwhelming Blink") + names.drop(1)
        show(titles = titles)
        assertEquals(emptyList<String>(), titles.filterNot(::isWhole))
        assertEquals("the names beside it are not made smaller", 12f, layout("Tango").layoutInput.style.fontSize.value, .01f)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the longest names are whole with large letters`() {
        val titles = listOf("Aghanim's Shard - Consumable", "Aghanim's Blessing - Roshan")
        show(count = 2, titles = titles)
        assertEquals(emptyList<String>(), titles.filterNot(::isWhole))
        val price = compose.onNodeWithText("1,400", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val name = compose.onNodeWithText(titles[0], useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$name is under $price", name.top >= price.bottom)
    }

    @Test
    @Config(qualifiers = "w820dp-h1180dp-mdpi")
    fun `on a tablet every row has tiles of one size`() {
        show(count = 14)
        assertEquals(width("Faerie Fire"), width("Item 13"), 1.1f)
        assertEquals("six in a row, as wide as the tiles of a section that divides evenly", (820f - 8 - 6 * 5) / 6, width("Faerie Fire"), 1.1f)
    }

    @Test
    fun `the price is written as on the page of the item`() {
        show()
        compose.onNodeWithText("1,400", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the chips scroll from edge to edge`() {
        show()
        val row = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).getUnclippedBoundsInRoot()
        assertEquals(0f, row.left.value, .1f)
        assertEquals(390f, row.right.value, .1f)
    }
}
