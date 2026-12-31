package n7.ad2.heroes.ui.internal.draft

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.feature.heroes.ui.internal.HeroGroup
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.feature.heroes.ui.internal.draft.DraftActions
import n7.ad2.feature.heroes.ui.internal.draft.DraftScreen
import n7.ad2.feature.heroes.ui.internal.draft.DraftViewModel
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.Role
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The page is whole on every phone: it is looked at for a moment between two picks. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DraftLookTest(private val window: String, private val fontScale: Float) {

    init {
        // before the rule makes the activity
        RuntimeEnvironment.setQualifiers("ru-$window-mdpi")
        RuntimeEnvironment.setFontScale(fontScale)
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val names = listOf("Axe", "Keeper of the Light", "Outworld Destroyer", "Nature's Prophet", "Bristleback")
    private val enemies = names.map(::hero)
    private val picks = listOf(
        Counterpick("Phantom Assassin", picture("Phantom Assassin"), setOf(Role.CARRY), strong = names.take(4), weak = listOf("Bristleback")),
        Counterpick("Dawnbreaker", picture("Dawnbreaker"), setOf(Role.CARRY), strong = listOf("Axe", "Bristleback"), weak = emptyList()),
        Counterpick("Necrophos", picture("Necrophos"), setOf(Role.CARRY), strong = listOf("Axe"), weak = emptyList()),
    )
    private val full = DraftViewModel.State(enemies, DraftViewModel.Advice("2026-12-31", picks, listOf(Role.CARRY, Role.SUPPORT, Role.INITIATOR), Role.CARRY))
    private val asked = mutableListOf<String>()
    private var state by mutableStateOf(full)
    private var query by mutableStateOf("")

    private fun picture(name: String) = "file:///android_asset/heroes/${name.lowercase().replace(' ', '_')}/full.webp"
    private fun hero(name: String) = VOHero.Body(name, picture(name), viewedByUser = false)

    private fun show(first: DraftViewModel.State) {
        state = first
        val actions = DraftActions(
            onBack = { asked += "back" },
            onSearch = {
                asked += "search $it"
                query = it
            },
            onAdd = { asked += "add ${it.name}" },
            onRemove = { asked += "remove ${it.name}" },
            onReset = { asked += "reset" },
            onRole = { asked += "role $it" },
            onHero = { asked += "hero $it" },
        )
        val choice = listOf(HeroGroup(HeroAttribute.STRENGTH, listOf("Doom", "Dragon Knight", "Centaur Warrunner", "Legion Commander", "Lifestealer").map(::hero)))
        compose.setContent { AppTheme(isDarkTheme = true) { Box(Modifier.background(AppTheme.color.background)) { DraftScreen(state, choice, query, actions) } } }
        compose.waitForIdle()
    }

    private fun list() = compose.onNode(hasScrollToNodeAction())

    @Test
    fun `five enemies stand in a row and each of them is taken back with a tap`() {
        show(full)
        shot("full")

        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val places = names.map { compose.onNodeWithContentDescription(it) }
        val bounds = places.map { it.getUnclippedBoundsInRoot() }
        assertThat(bounds.map { it.top }.distinct()).hasSize(1)
        bounds.zipWithNext { left, right -> assertThat(left.right).isAtMost(right.left) }
        assertThat(bounds.last().right).isAtMost(minOf(screen.right, 12.dp + 560.dp))
        bounds.forEach { assertWithMessage("$it is for a finger").that(minOf(it.width, it.height)).isAtLeast(48.dp) }

        places[1].performClick()
        assertThat(asked).containsExactly("remove Keeper of the Light")
        compose.onAllNodesWithContentDescription("Добавить врага").assertCountEquals(0)
    }

    @Test
    fun `an advised hero has his reasons in words and leads to his page`() {
        show(full)

        list().performScrollToNode(hasText("Dawnbreaker"))
        nothingIsCut()
        val hero = compose.onNode(hasText("Dawnbreaker") and hasText("Силён против Axe и Bristleback"))
        hero.performClick()
        assertThat(asked).containsExactly("hero Dawnbreaker")

        list().performScrollToNode(hasText("Phantom Assassin"))
        nothingIsCut()
        compose.onNode(
            hasText("Phantom Assassin") and hasText("Силён против Axe, Keeper of the Light, Outworld Destroyer и Nature's Prophet") and hasText("Слаб против Bristleback"),
        ).assertExists()

        // they are not the ones who win most often: a weak hero may be better than expected against these enemies
        list().performScrollToNode(hasText("чаще, чем можно ждать по\u00a0силе героев. Это не\u00a0шанс на\u00a0победу", substring = true))
        nothingIsCut()
    }

    @Test
    fun `all the enemies are taken back with one button`() {
        show(full)
        nothingIsCut()

        val reset = compose.onNodeWithText("Сбросить")
        assertThat(reset.getUnclippedBoundsInRoot().height).isAtLeast(48.dp)
        reset.performClick()
        assertThat(asked).containsExactly("reset")
        compose.onNodeWithText("Керри").performClick()
        compose.onNodeWithText("Все").performClick()
        assertThat(asked).containsExactly("reset", "role CARRY", "role null").inOrder()
    }

    @Test
    fun `an empty place opens the choice, a hero in it closes it`() {
        show(DraftViewModel.State(emptyList()))
        shot("empty")
        nothingIsCut()
        compose.onNodeWithText("Сбросить").assertDoesNotExist()
        compose.onNodeWithText("Отмечай врагов", substring = true).assertExists()

        compose.onAllNodesWithContentDescription("Добавить врага").onFirst().performClick()
        compose.waitForIdle()
        shot("choice")
        nothingIsCut()
        compose.onNode(hasSetTextAction()).performTextInput("doo")
        compose.onNodeWithText("Doom").performClick()
        compose.waitForIdle()

        assertThat(asked).containsExactly("search ", "search doo", "add Doom").inOrder()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Подобрать героя").assertExists()
    }

    @Test
    fun `back leads out of the choice first`() {
        show(DraftViewModel.State(enemies.take(1)))
        compose.onAllNodesWithContentDescription("Добавить врага").assertCountEquals(4).onFirst().performClick()
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        compose.onNodeWithText("Подобрать героя").assertExists()
        compose.onNodeWithContentDescription("Назад").performClick()
        assertThat(asked).containsExactly("search ", "back").inOrder()
    }

    @Test
    fun `when there is nobody to advise it is told why`() {
        show(full.copy(advice = DraftViewModel.Advice("2026-12-31", emptyList())))
        compose.onNodeWithText("совета пока нет", substring = true).assertExists()

        state = full.copy(advice = DraftViewModel.Advice("2026-12-31", emptyList(), listOf(Role.CARRY), Role.CARRY))
        compose.waitForIdle()
        compose.onNodeWithText("никто не\u00a0выделяется", substring = true).assertExists()
        nothingIsCut()
    }

    /** The player looks at the monitor and waits for the next pick, a phone that sleeps does not listen to the match. */
    @Test
    fun `the screen does not go out while the heroes are picked, a forgotten page lets it`() {
        show(full)
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isTrue()

        compose.mainClock.advanceTimeBy(5 * 60_000L + 100)
        compose.waitForIdle()
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isFalse()

        state = full.copy(enemies = enemies.take(2))
        compose.waitForIdle()
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isTrue()
    }

    private fun View.keepsScreenOn(): Boolean = keepScreenOn || (this as? ViewGroup)?.let { group -> (0..<group.childCount).any { group.getChildAt(it).keepsScreenOn() } } == true

    private fun nothingIsCut() {
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and SemanticsMatcher.keyNotDefined(SemanticsProperties.EditableText), useUnmergedTree = true).fetchSemanticsNodes()
        val broken = nodes.mapNotNull { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            val text = layout.layoutInput.text.text
            val isTorn = (1 until layout.lineCount).any { line -> layout.getLineStart(line).let { text[it - 1].isLetter() && text[it].isLetter() } }
            text.takeIf { layout.didOverflowHeight || layout.isLineEllipsized(layout.lineCount - 1) || isTorn }
        }
        assertWithMessage("the words that are cut or torn").that(broken).isEmpty()
    }

    private fun shot(name: String) {
        val folder = System.getenv("DRAFT_SHOTS") ?: return
        File(folder, "${window}_${fontScale}_$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0} x{1}")
        fun windows(): List<Array<Any>> = listOf(
            arrayOf("w320dp-h568dp-port", 1f), arrayOf("w320dp-h568dp-port", 1.3f), arrayOf("w320dp-h568dp-port", 2f),
            arrayOf("w393dp-h852dp-port", 1f), arrayOf("w750dp-h360dp-land", 1f), arrayOf("w640dp-h336dp-land", 2f),
            arrayOf("w820dp-h1180dp-port", 1.3f), arrayOf("w1180dp-h820dp-land", 1f),
        )
    }
}
