package n7.ad2.games.internal.games

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import com.google.common.truth.Truth.assertWithMessage
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.games.invoker.InvokerRun
import n7.ad2.games.internal.games.invoker.InvokerViewModel
import n7.ad2.games.internal.games.invoker.compose.InvokerActions
import n7.ad2.games.internal.games.invoker.compose.InvokerScreen
import n7.ad2.games.internal.games.invoker.spellQueue
import n7.ad2.games.internal.games.mid.LaneSim
import n7.ad2.games.internal.games.mid.MidViewModel
import n7.ad2.games.internal.games.mid.compose.MidActions
import n7.ad2.games.internal.games.mid.compose.MidScreen
import n7.ad2.games.internal.games.mid.midSample
import n7.ad2.games.internal.games.show.compose.ShowActions
import n7.ad2.games.internal.games.show.compose.ShowScreen
import n7.ad2.games.internal.games.show.showSample
import n7.ad2.games.internal.games.xo.Mark
import n7.ad2.games.internal.games.xo.XoGame
import n7.ad2.games.internal.games.xo.XoViewModel
import n7.ad2.games.internal.games.xo.compose.XoActions
import n7.ad2.games.internal.games.xo.compose.XoScreen
import n7.ad2.games.room.GameMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Russian words are the longest ones, and on an iPad the text is often made larger in the settings: they are read whole all the same. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LargeTextTest(private val window: String, private val fontScale: Float) {

    init {
        // before the rule makes the activity
        RuntimeEnvironment.setQualifiers("ru-$window")
        RuntimeEnvironment.setFontScale(fontScale)
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the words of the tic-tac-toe`() {
        show { XoScreen(XoViewModel.State(GameMode.SOLO, XoGame(), Mark.X, peerName = null, peerReady = true), XoActions()) }

        nothingIsCut(oneLine = listOf("Крестики 9×9", "Вы · ходите"))
    }

    @Test
    fun `a board is said to come closer only where it does`() {
        show { XoScreen(XoViewModel.State(GameMode.SOLO, XoGame(), Mark.X, peerName = null, peerReady = true), XoActions()) }

        // the cells of an iPad are large, a tap on one is a move at once
        val isPhone = window == "w734dp-h372dp-land"
        assertWithMessage("$window: the hint").that(compose.onAllNodes(hasText("тап по доске увеличит её")).fetchSemanticsNodes().size).isEqualTo(if (isPhone) 1 else 0)
    }

    @Test
    fun `the heroes of the lane`() {
        show { MidScreen(midSample(MidViewModel.State.Phase.PICK), LaneSim(seed = 4), elapsedMs = { 0 }, countdown = { 0 }, actions = MidActions()) }

        nothingIsCut(oneLine = listOf("Shadow Fiend", "Juggernaut"))
    }

    @Test
    fun `the score of the lane`() {
        val sample = midSample(MidViewModel.State.Phase.PLAYING)
        // the longest name against me
        val state = sample.copy(botHero = sample.heroes.single { it.name == "Shadow Fiend" })
        show { MidScreen(state, LaneSim(seed = 4), elapsedMs = { 12_000 }, countdown = { 0 }, actions = MidActions()) }

        nothingIsCut(oneLine = listOf("Shadow Fiend", " / 0", "волна 1 из 5"))
        val portraits = compose.onAllNodes(hasContentDescription("Shadow Fiend") or hasContentDescription("Juggernaut")).fetchSemanticsNodes()
        assertWithMessage("$window x$fontScale: the portraits").that(portraits).isNotEmpty()
        portraits.forEach { assertWithMessage("$window x$fontScale: a portrait is round").that(it.size.width).isEqualTo(it.size.height) }
    }

    @Test
    fun `the quiz`() {
        show { ShowScreen(showSample(), ShowActions(), online = true, clock = { 0 }) }

        nothingIsCut()
    }

    @Test
    fun `the invoker`() {
        show { InvokerScreen(InvokerViewModel.State.start(GameMode.SOLO, InvokerRun(spellQueue(3)), rivals = emptyList()), elapsedMs = { 0 }, countdown = { 0 }, actions = InvokerActions()) }

        nothingIsCut(oneLine = listOf("Инвокер"))
    }

    private fun nothingIsCut(oneLine: List<String> = emptyList()) {
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { it.laidOut() }
        val cut = texts.filter { it.multiParagraph.didExceedMaxLines || (0 until it.lineCount).any(it::isLineEllipsized) }.map { it.layoutInput.text.text }
        assertWithMessage("$window x$fontScale: the words that are cut").that(cut).isEmpty()
        oneLine.forEach { words ->
            val found = texts.filter { it.layoutInput.text.text == words }
            assertWithMessage("$window x$fontScale: '$words'").that(found).isNotEmpty()
            assertWithMessage("$window x$fontScale: the lines of '$words'").that(found.maxOf { it.lineCount }).isEqualTo(1)
        }
    }

    private fun SemanticsNode.laidOut(): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.firstOrNull()
    }

    /** The clocks of the games never stop. */
    private fun show(screen: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { screen() } }
        compose.mainClock.advanceTimeBy(2_000)
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0} x{1}")
        fun windows(): List<Array<Any>> = listOf(
            // the usual iPad with the text of its owner, then with the text of a new one, and an iPhone on its side
            arrayOf("w1080dp-h810dp-land", 1.3f), arrayOf("w810dp-h1080dp-port", 1.3f),
            arrayOf("w1080dp-h810dp-land", 1f), arrayOf("w810dp-h1080dp-port", 1f),
            arrayOf("w734dp-h372dp-land", 1f),
        )
    }
}
