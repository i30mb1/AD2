package n7.ad2.itempage.internal.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.appColorDark
import n7.ad2.itempage.internal.ItemInfoViewModel
import n7.ad2.itempage.internal.domain.vo.VOAbility
import n7.ad2.itempage.internal.domain.vo.VOBonus
import n7.ad2.itempage.internal.domain.vo.VOFact
import n7.ad2.itempage.internal.domain.vo.VOHero
import n7.ad2.itempage.internal.domain.vo.VOItemLink
import n7.ad2.itempage.internal.domain.vo.VOItemPage
import n7.ad2.itempage.internal.domain.vo.VORecipe
import n7.ad2.itempage.internal.domain.vo.VORecommendation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where the parts of the item page stand on a narrow phone, on a phone on its side, on a tablet and with large letters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ItemPageLayoutTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val background = appColorDark.background.toArgb()
    private val parts = listOf("Perseverance", "Claymore", "Broadsword", "Quelling Blade").map { VOItemLink(it, it, "", 1000) }

    private val page = VOItemPage(
        title = "Battle Fury",
        imageUrl = "",
        cost = 3900,
        boughtFrom = null,
        description = "It cuts whole rows of enemies.",
        bonuses = listOf(VOBonus("+50", "damage"), VOBonus("+7.5", "health regeneration"), VOBonus("+2.75", "mana regeneration")),
        recipe = VORecipe(parts, recipeCost = 400),
        upgrades = emptyList(),
        abilities = listOf(VOAbility("Active", "Chop Tree", null, "3", null, listOf("Target: unit"), listOf("Cuts a tree."), emptyList(), emptyList(), emptyList())),
        properties = listOf(VOFact("Disassemble", "No"), VOFact("Stock in the shop", "Stock: 10, a new one comes every 120 sec.")),
        recommendations = emptyList(),
        sections = emptyList(),
        related = List(20) { VOItemLink("related_$it", "Related $it", "", 4350) },
    )

    private fun show(state: ItemInfoViewModel.State = ItemInfoViewModel.State.Content(page), camera: Int = 0, onBack: () -> Unit = {}) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, BAR, 0, 0))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(camera, 0, camera, 0))
            .build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                AppTheme(isDarkTheme = true) { ItemPageScreen(state, null, onBack, {}, {}, {}, {}) }
            }
        }
    }

    private fun scrollTo(key: String) = compose.onNode(hasScrollToKeyAction() and isVertical).performScrollToKey(key)

    private fun scrollBy(pixels: Float) {
        compose.onNode(hasScrollToKeyAction() and isVertical).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, pixels) }
        compose.waitForIdle()
    }

    private fun bounds(text: String): DpRect = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun pixel(x: Int, y: Int): Int = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false).getPixel(x, y)

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    @Test
    fun `nothing is seen behind the clock as soon as the page is scrolled`() {
        show()
        assertNotEquals("the header begins at the top edge", background, pixel(5, BAR / 2))
        scrollBy(20f)
        assertEquals(background, pixel(5, BAR / 2))
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the captions of the numbers stand in one column`() {
        show()
        assertEquals(bounds("health regeneration").left.value, bounds("mana regeneration").left.value, .1f)
        assertTrue("the number is not over its caption", bounds("+2.75").right <= bounds("mana regeneration").left)
    }

    @Test
    fun `the cooldown stands in one line with the words beside it`() {
        show()
        scrollTo("ability_Active_Chop Tree")
        assertEquals(bounds("Target: unit").middle, bounds("3 s").middle, .6f)
        assertEquals("the chips are of one height", bounds("Target: unit").run { bottom - top }.value, bounds("3 s").run { bottom - top }.value, .6f)
    }

    @Test
    @Config(qualifiers = "w1194dp-h834dp-mdpi")
    fun `on a tablet the page is as wide as a person can read`() {
        show()
        scrollTo("properties")
        assertTrue((bounds("No").right - bounds("Disassemble").left).value <= 720)
        assertEquals("it stands in the middle", bounds("Disassemble").left.value, 1194 - bounds("No").right.value, 1f)
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-mdpi")
    fun `on a phone on its side the header reaches the edges and the texts stay beside the camera`() {
        show(camera = CAMERA)
        assertNotEquals(background, pixel(1, 1))
        assertNotEquals(background, pixel(842, 1))
        assertTrue(compose.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot().left.value >= CAMERA)
        scrollTo("properties")
        assertTrue(bounds("Disassemble").left.value >= CAMERA)
        assertTrue(bounds("No").right.value <= 844 - CAMERA)
    }

    @Test
    fun `the row of the related items scrolls from edge to edge`() {
        show()
        scrollTo("related")
        val row = compose.onNode(hasScrollToKeyAction() and !isVertical).getUnclippedBoundsInRoot()
        assertEquals(0f, row.left.value, .1f)
        assertEquals(390f, row.right.value, .1f)
    }

    @Test
    fun `a page that failed has a way back`() {
        var backs = 0
        show(ItemInfoViewModel.State.Error(IllegalStateException("no such item")), onBack = { backs++ })
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `a page that is loading has a way back`() {
        // the circles of the loading never rest
        compose.mainClock.autoAdvance = false
        show(ItemInfoViewModel.State.Loading)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Back").assertExists()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the signs of the build are level with the pictures and never end a line`() {
        show()
        scrollTo("recipe")
        val pictures = parts.map { compose.onNodeWithContentDescription(it.name, useUnmergedTree = true).getUnclippedBoundsInRoot() } + bounds("Recipe")
        val signs = compose.onAllNodesWithText("+", useUnmergedTree = true)
        assertEquals(4, signs.fetchSemanticsNodes().size)
        repeat(4) { index ->
            val sign = signs[index].getUnclippedBoundsInRoot()
            val next = pictures[index + 1]
            assertEquals("sign $index", next.middle, sign.middle, 1f)
            assertTrue("sign $index is not before its picture", sign.right <= next.left)
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun `the word in the tile of the recipe is whole with the largest letters`() {
        show()
        scrollTo("recipe")
        val layout = compose.onNodeWithText("Recipe", useUnmergedTree = true).textLayout()
        assertEquals(1, layout.lineCount)
        assertFalse(layout.didOverflowHeight || layout.isLineEllipsized(0))
        assertTrue("${layout.getLineRight(0)} touches the edges", layout.getLineRight(0) <= 50)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `a long value leaves room for its name`() {
        show()
        scrollTo("properties")
        assertTrue(compose.onNode(hasText("Stock in the shop"), useUnmergedTree = true).textLayout().lineCount <= 2)
        assertEquals("a short value stays at the right edge", bounds("Stock: 10, a new one comes every 120 sec.").right.value, bounds("No").right.value, 1f)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the shop goes under the price when it does not fit beside it`() {
        show(ItemInfoViewModel.State.Content(page.copy(boughtFrom = "Secret shop far away")))
        assertEquals(1, compose.onNodeWithText("Secret shop far away").textLayout().lineCount)
    }

    @Test
    @Config(fontScale = 2f)
    fun `the largest letters fit into the chips of the heroes`() {
        show(ItemInfoViewModel.State.Content(page.copy(recommendations = listOf(VORecommendation("Good for", listOf(VOHero("Axe", "")))))))
        scrollTo("recommended")
        val chip = compose.onNodeWithText("Axe").getUnclippedBoundsInRoot().run { bottom - top }.value
        val letters = compose.onNodeWithText("Axe", useUnmergedTree = true).textLayout().multiParagraph.height
        assertTrue("$letters do not fit into $chip", letters <= chip)
    }

    @Test
    @Config(fontScale = 2f)
    fun `no word of the title and of the first number is broken with the largest letters`() {
        show(ItemInfoViewModel.State.Content(page.copy(title = "Perseverance", bonuses = listOf(VOBonus("+5.5", "к восстановлению здоровья")))))
        for (text in listOf("Perseverance", "К ВОССТАНОВЛЕНИЮ ЗДОРОВЬЯ")) {
            val layout = compose.onNodeWithText(text).textLayout()
            val lines = (0 until layout.lineCount).map { text.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim() }
            assertTrue("$lines", lines.all { it in text.split(' ') || ' ' in it })
        }
    }

    private val DpRect.middle: Float get() = ((top + bottom) / 2).value
}

private val isVertical = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
private const val BAR = 40
private const val CAMERA = 59
