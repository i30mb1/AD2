package n7.ad2.drawer.menu

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.performance.ResourceUsage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class DrawerMenuTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val clicked = mutableListOf<VOMenuType>()
    private val menu = listOf(
        VOMenu(VOMenuType.COMPANION, isNew = true),
        VOMenu(VOMenuType.HEROES, isSelected = true, info = VOMenuInfo.Heroes(127)),
        VOMenu(VOMenuType.ITEMS, info = VOMenuInfo.Items(231)),
        VOMenu(VOMenuType.NEWS, info = VOMenuInfo.News(3)),
        VOMenu(VOMenuType.TOURNAMENTS, info = VOMenuInfo.LiveMatches(2)),
        VOMenu(VOMenuType.STREAMS, info = VOMenuInfo.Viewers(48_250)),
        VOMenu(VOMenuType.GAMES),
    )
    private val performance = VOPerformance.Kind.entries.map { VOPerformance(it, 60, ResourceUsage.Status.GOOD, listOf(0.5f, 1f)) }

    @Before
    fun setUp() = Locale.setDefault(Locale("ru"))

    private fun show(menu: List<VOMenu> = this.menu) = compose.setContent {
        AppTheme(isDarkTheme = true) { DrawerMenu(menu, performance, isJank = false, version = "v1.0", onMenuClicked = { clicked += it.type }) }
    }

    private fun cutWords(): List<String> = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        layouts.firstOrNull { layout -> (0 until layout.lineCount).any(layout::isLineEllipsized) }?.layoutInput?.text?.text
    }

    @Test
    fun `every section has a card with what is going on in it`() {
        show()
        listOf(
            "Мой матч" to "Подсказки в игре",
            "Герои" to "127 героев",
            "Предметы" to "231 предмет",
            "Новости" to "3 новые",
            "Турниры" to "LIVE · 2 матча",
            "Стримы" to "LIVE · смотрят 48 тыс.",
            "Игры" to "Викторины и рекорды",
        ).forEach { (title, info) -> compose.onNode(hasText(title) and hasText(info)).assertIsDisplayed() }
        compose.onNode(hasText("Герои")).assertIsSelected()
        compose.onNodeWithText("УСТРОЙСТВО").assertIsDisplayed()
        assertThat(cutWords()).isEmpty()
        compose.onNodeWithText("Турниры", substring = true).performClick()
        assertThat(clicked).containsExactly(VOMenuType.TOURNAMENTS)
    }

    /** An iPhone 17e without its clock and its home line. */
    @Test
    @Config(qualifiers = "ru-w390dp-h763dp")
    fun `on a usual phone all the cards are seen whole at once with the tile`() {
        show()
        val cards = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).fetchSemanticsNodes()
        assertThat(cards).hasSize(7)
        // the last one is not cut by the edge of the list
        assertThat(cards.map { it.boundsInRoot.height }.distinct()).hasSize(1)
        assertThat(cards.last().boundsInRoot.bottom).isLessThan(compose.onNodeWithText("УСТРОЙСТВО").fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    @Config(qualifiers = "ru-w390dp-h763dp")
    fun `with large letters the sections are more important than the tile`() {
        RuntimeEnvironment.setFontScale(1.35f)
        compose.activityRule.scenario.recreate()
        show()
        compose.onAllNodesWithText("УСТРОЙСТВО").assertCountEquals(0)
        val cards = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).fetchSemanticsNodes()
        assertThat(cards.map { it.boundsInRoot.height }.distinct()).hasSize(1)
        assertThat(cards).hasSize(7)
    }

    @Test
    fun `few viewers are told to the last one and a million is not a thousand thousands`() {
        show(listOf(841, 1_250, 999_999, 1_200_000).map { VOMenu(VOMenuType.STREAMS, info = VOMenuInfo.Viewers(it)) })
        listOf("841", "1,2 тыс.", "999 тыс.", "1,2 млн").forEach { compose.onNodeWithText("LIVE · смотрят $it", substring = true).assertExists() }
    }

    @Test
    fun `a section that is turned off says so`() {
        show(listOf(VOMenu(VOMenuType.NEWS, isEnable = false)))
        compose.onNode(hasText("Новости") and hasText("Временно недоступно")).assertIsDisplayed()
    }

    @Test
    fun `on a phone that lies the cards take the place of the tile and the last one can be reached`() {
        RuntimeEnvironment.setQualifiers("+w844dp-h390dp-land")
        compose.activityRule.scenario.recreate()
        show()
        compose.onAllNodesWithText("УСТРОЙСТВО").assertCountEquals(0)
        compose.onNodeWithText("Предметы", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Новости", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Игры", substring = true).performScrollTo().assertIsDisplayed()
    }
}
