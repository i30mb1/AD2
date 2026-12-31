package n7.ad2.news.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSection
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.model.PatchVersion
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase
import n7.ad2.news.api.PatchPage
import n7.ad2.news.api.patchViewModel
import n7.ad2.news.internal.patch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PatchScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private var answer: (version: String) -> Flow<Patch> = { flowOf(patch.copy(version = it)) }
    private val versions = listOf("7.42a", "7.42", "7.41f", "7.41e", "7.41d", "7.41c", "7.41b", "7.41a", "7.41", "7.40c", "7.40b", "7.40")

    /** As large as 7.42: every hero has a few lines. */
    private val large = Patch(
        version = "7.42a",
        date = patch.date,
        sections = listOf(
            PatchSection(
                PatchSectionKind.HEROES,
                List(120) { hero -> PatchEntry("Hero $hero", target = PatchTarget.Hero("Hero $hero"), parts = listOf(PatchPart(List(8) { PatchNote("Change $it of the hero $hero") }))) },
            ),
            PatchSection(PatchSectionKind.ITEMS, listOf(PatchEntry("Blink Dagger", parts = listOf(PatchPart(listOf(PatchNote("Is cheaper"))))))),
        ),
    )

    private fun show(target: PatchTarget? = null) {
        val viewModel = patchViewModel(
            version = "7.42a",
            target = target,
            getPatches = object : GetPatchesUseCase { override fun invoke() = flowOf(versions.map { PatchVersion(it, 0) }) },
            getPatch = object : GetPatchUseCase { override fun invoke(version: String) = answer(version) },
        )
        compose.setContent { AppTheme(isDarkTheme = true) { PatchPage(viewModel, onBack = { opened += "back" }, onHero = { opened += "hero $it" }, onItem = { opened += "item $it" }) } }
    }

    private val list get() = compose.onNode(hasScrollToIndexAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
    private fun chip(text: String) = compose.onNode(isSelectable() and hasText(text))
    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun layout(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    @Test
    fun `a hero and an item open their pages, what the app has no page for does not`() {
        show()
        compose.onNodeWithText("Axe").performClick()
        list.performScrollToNode(hasText("Eye of Skadi"))
        compose.onNodeWithText("Eye of Skadi").performClick()
        assertEquals(listOf("hero Axe", "item eye_of_skadi"), opened)
        list.performScrollToNode(hasText("Nemesis Curse"))
        compose.onAllNodes(hasText("Nemesis Curse") and hasClickAction()).assertCountEquals(0)
        compose.onNodeWithText("New item", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a line that tells more stands deeper than the one it tells about`() {
        show()
        assertTrue(bounds("With the talent too").left - bounds("Radius decreased").left >= 12.dp)
    }

    @Test
    fun `a section is picked over the list`() {
        show()
        chip("Items").performClick()
        chip("Items").assertIsSelected()
        compose.onNodeWithText("Axe").assertDoesNotExist()
        compose.onNodeWithText("Eye of Skadi").assertIsDisplayed()
        chip("All").performClick()
        compose.onNodeWithText("Axe").assertIsDisplayed()
    }

    @Test
    fun `another patch is picked over the list`() {
        show()
        chip("7.42a").assertIsSelected()
        chip("7.42").performClick()
        chip("7.42").assertIsSelected()
        compose.onNodeWithText("Patch\u00a07.42").assertIsDisplayed()
    }

    @Test
    fun `the page opens at its hero and the name of the section does not cover it`() {
        answer = { flowOf(large) }
        show(PatchTarget.Hero("Hero 77"))
        compose.onNodeWithText("Hero 77").assertIsDisplayed()
        assertTrue("${bounds("Hero 77")} is under ${bounds("HEROES")}", bounds("Hero 77").top >= bounds("HEROES").bottom)
        assertTrue("${bounds("Hero 77")} is not at the top", bounds("Hero 77").top < 200.dp)
    }

    @Test
    fun `the name of the section stays while its heroes go by`() {
        answer = { flowOf(large) }
        show()
        list.performScrollToNode(hasText("Hero 60"))
        compose.onNodeWithText("HEROES").assertIsDisplayed()
        compose.onNodeWithContentDescription("Scroll to top").performClick()
        chip("Items").assertIsDisplayed()
    }

    @Test
    fun `without the internet the patch can be asked for again`() {
        answer = { flow { throw IOException("no internet") } }
        show()
        compose.onNodeWithText("Could not load the patch").assertIsDisplayed()
        answer = { flowOf(patch) }
        compose.onNodeWithText("RETRY").performClick()
        compose.onNodeWithText("Axe").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("back"), opened)
    }

    /** The table of the experience of 7.42 is thirty lines long. */
    @Test
    fun `a long explanation is folded until it is asked for`() {
        val table = List(30) { "Level $it" }.joinToString("\n")
        answer = { flowOf(patch.copy(sections = listOf(PatchSection(PatchSectionKind.GENERAL, listOf(PatchEntry("Mechanics", isHeading = true, parts = listOf(PatchPart(listOf(PatchNote("More experience", info = table)))))))))) }
        show()
        assertTrue(bounds(table).let { it.bottom - it.top } < 120.dp)
        compose.onNodeWithText(table, useUnmergedTree = true).performClick()
        assertTrue(bounds(table).let { it.bottom - it.top } > 300.dp)
    }

    /** The lines of two patches lie in the same places. */
    @Test
    fun `a short explanation is not called long after a long one of another patch`() {
        val table = List(30) { "Level $it" }.joinToString("\n")
        answer = { version ->
            val note = PatchNote("More experience", info = if (version == "7.42a") table else "A little")
            flowOf(Patch(version, patch.date, listOf(PatchSection(PatchSectionKind.GENERAL, listOf(PatchEntry("Mechanics", isHeading = true, parts = listOf(PatchPart(listOf(note)))))))))
        }
        show()
        compose.onNodeWithText("Read all of it", useUnmergedTree = true).assertIsDisplayed()
        chip("7.42").performClick()
        compose.onNodeWithText("A little", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Read all of it", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 2f)
    fun `a long name of the section does not cover the item the page opens at`() {
        val items = List(40) { PatchEntry("Item $it", target = PatchTarget.Item("item_$it"), parts = listOf(PatchPart(listOf(PatchNote("Change $it"))))) }
        answer = { flowOf(Patch(it, patch.date, listOf(PatchSection(PatchSectionKind.NEUTRAL_ITEMS, items)))) }
        show(PatchTarget.Item("item_20"))
        assertTrue("${bounds("Item 20")} is under ${bounds("НЕЙТРАЛЬНЫЕ ПРЕДМЕТЫ")}", bounds("Item 20").top >= bounds("НЕЙТРАЛЬНЫЕ ПРЕДМЕТЫ").bottom)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 2f)
    fun `on a narrow phone with large letters nothing is cut and everything can be hit`() {
        show()
        compose.onNodeWithContentDescription("Назад").assertHeightIsAtLeast(48.dp)
        list.performScrollToNode(hasText("Axe"))
        compose.onNodeWithText("Axe").assertHeightIsAtLeast(48.dp)
        list.performScrollToNode(hasText("One\nTwo", substring = true))
        compose.onNodeWithText("Прочитать целиком").assertDoesNotExist()
        list.performScrollToNode(hasText("Strength increased"))
        assertTrue(bounds("Strength increased").right <= 320.dp)
        assertFalse(layout("Патч\u00a07.42a").hasVisualOverflow)
        list.performScrollToNode(hasText("Nemesis Curse"))
        assertTrue(bounds("Nemesis Curse").right <= 320.dp)
        assertFalse(layout("New item").didOverflowHeight)
    }

    @Test
    @Config(qualifiers = "w750dp-h360dp-land-mdpi")
    fun `on a lying phone the first hero is seen at once`() {
        show()
        assertTrue("${bounds("Abaddon")}", bounds("Abaddon").bottom <= 360.dp)
    }

    @Test
    @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
    fun `on a tablet the lines are not longer than the eyes read`() {
        show()
        compose.onNodeWithText("Axe").getUnclippedBoundsInRoot().let { assertTrue("$it", it.right - it.left <= 720.dp && it.left > 100.dp) }
    }

    @Test
    fun `only what is seen of a large patch is built`() {
        answer = { flowOf(large) }
        show()
        assertTrue(compose.onAllNodesWithText("Change", substring = true).fetchSemanticsNodes().size < 60)
    }
}
