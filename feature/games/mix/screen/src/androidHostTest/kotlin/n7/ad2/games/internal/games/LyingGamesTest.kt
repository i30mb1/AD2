package n7.ad2.games.internal.games

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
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
import n7.ad2.games.internal.games.show.BuildQuestion
import n7.ad2.games.internal.games.show.BuildTile
import n7.ad2.games.internal.games.show.CompareStat
import n7.ad2.games.internal.games.show.RecipeItem
import n7.ad2.games.internal.games.show.RoundAnswer
import n7.ad2.games.internal.games.show.ShowKind
import n7.ad2.games.internal.games.show.ShowOption
import n7.ad2.games.internal.games.show.ShowPlan
import n7.ad2.games.internal.games.show.ShowQuestion
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.games.show.compose.ShowActions
import n7.ad2.games.internal.games.show.compose.ShowScreen
import n7.ad2.games.internal.games.show.showSample
import n7.ad2.games.internal.games.xo.Mark
import n7.ad2.games.internal.games.xo.XoGame
import n7.ad2.games.internal.games.xo.XoResult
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

/** Everything a player taps is on the screen whole, however the phone or the iPad is held. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyingGamesTest(private val window: String) {

    init {
        // before the rule makes the activity
        RuntimeEnvironment.setQualifiers(window)
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val xo = XoViewModel.State(GameMode.SOLO, XoGame(), Mark.X, peerName = null, peerReady = true)

    @Test
    fun `the boards of the tic-tac-toe and the buttons under them`() {
        show { XoScreen(xo, XoActions()) }

        // small boards are tapped to come closer, on a large screen the cells themselves are
        val places = compose.onAllNodes(hasClickAction() and !hasText("Resign"))
        val boards = List(places.fetchSemanticsNodes().size) { whole(places[it], "a place on the field", atLeast = 40.dp) }
        assertWithMessage("$window: the places on the field").that(boards.size).isAtLeast(9)
        listOf("Tic-tac-toe 9×9", "Radiant vs Dire", "Your move · any open board", "Resign").forEach { text ->
            val words = whole(compose.onNodeWithText(text), text)
            assertWithMessage("$window: '$text' lies on the field").that(boards.filter { it overlaps words }).isEmpty()
        }
        whole(compose.onNodeWithText("Resign"), "Resign", atLeast = 47.dp)
    }

    @Test
    fun `a draw that is offered in the tic-tac-toe can be answered`() {
        show { XoScreen(xo.copy(mode = GameMode.VERSUS, peerName = "Pixel 8", drawOffer = XoViewModel.DrawOffer.RECEIVED), XoActions()) }

        listOf("Accept", "Decline").forEach { whole(compose.onNodeWithText(it), it, atLeast = 47.dp) }
    }

    @Test
    fun `the result of the tic-tac-toe`() {
        show { XoScreen(xo.copy(result = XoResult(Mark.O, XoResult.Reason.RESIGN)), XoActions()) }

        listOf("Tic-tac-toe 9×9", "Play again", "Another game").forEach { whole(compose.onNodeWithText(it), it) }
    }

    @Test
    fun `four heroes to pick from`() {
        ask(showSample())

        listOf("Pudge", "Axe", "Lion", "Zeus").forEach {
            // the card with the picture and the name on it
            whole(compose.onNodeWithText(it), it, atLeast = 72.dp)
            whole(compose.onNodeWithText(it, useUnmergedTree = true), it)
        }
        listOf("50/50 · 1", "Freeze · 1").forEach { whole(compose.onNodeWithText(it), it) }
    }

    @Test
    fun `four numbers to pick from`() {
        val options = listOf("85", "90", "110", "125").map { ShowOption(it, imageUrl = null, isRight = it == "90") }
        val question = ShowQuestion.Pick(ShowKind.MANA, spellImage = "", spellLevel = 2, voice = null, options = options)
        ask(showSample().copy(question = question))

        options.forEach { whole(compose.onNodeWithText(it.label), it.label, atLeast = 64.dp) }
    }

    @Test
    fun `the button of the final`() {
        val sample = showSample()
        val question = ShowQuestion.Pick(ShowKind.MANA, spellImage = "", spellLevel = 2, voice = null, options = emptyList())
        ask(sample.copy(match = sample.match.copy(round = ShowPlan.ROUNDS - 1), question = question))

        whole(compose.onNodeWithText("I'm first!"), "I'm first!", atLeast = 64.dp)
    }

    @Test
    fun `two heroes to compare and their numbers after the answer`() {
        val options = listOf("Pudge", "Axe").map { ShowOption(it, imageUrl = "", isRight = it == "Axe") }
        val question = ShowQuestion.Compare(CompareStat.entries.first(), options, values = listOf("2101", "2202"))
        val answered = showSample(ShowViewModel.State.Phase.REVEAL).copy(question = question, picked = 1, myAnswer = RoundAnswer(correct = true, points = 150))
        show { ShowScreen(answered, ShowActions(), online = true, clock = { 0 }) }

        listOf("Pudge", "Axe", "2101", "2202").forEach { whole(compose.onNodeWithText(it), it) }
    }

    @Test
    fun `the parts of an item and the button that builds it`() {
        fun item(cost: Int) = RecipeItem("item_$cost", "Item $cost", cost, emptyList())
        val costs = listOf(101, 102, 103, 104, 105, 106, 107, 108)
        val build = BuildQuestion(item(3_000), slots = 4, tiles = costs.map { BuildTile(item(it), isCorrect = it < 105) })
        show { ShowScreen(showSample().copy(question = ShowQuestion.Build(build)), ShowActions(), online = true, clock = { 0 }) }

        val button = whole(compose.onNodeWithText("Build"), "Build", atLeast = 40.dp)
        // a list that scrolls cuts what does not fit; a small phone that stands has no place for all of them
        if (window == "w360dp-h616dp-port" || window == "w375dp-h647dp-port") return
        val parts = costs.map { whole(compose.onNodeWithText("$it"), "the part for $it", atLeast = 40.dp) }
        assertWithMessage("$window: the button lies on the parts").that(parts.filter { it overlaps button }).isEmpty()
        val visible = costs.map { compose.onNodeWithText("$it").fetchSemanticsNode() }
        visible.forEach { assertWithMessage("$window: a part is cut").that(it.boundsInRoot.height).isWithin(1f).of(it.size.height.toFloat()) }
    }

    @Test
    fun `the orbs of the invoker`() {
        show { InvokerScreen(InvokerViewModel.State.start(GameMode.SOLO, InvokerRun(spellQueue(3)), rivals = emptyList()), elapsedMs = { 0 }, countdown = { 0 }, actions = InvokerActions()) }

        listOf("Quas", "Wex", "Exort", "Invoke").forEach { whole(compose.onNodeWithContentDescription(it), it, atLeast = 60.dp) }
        listOf("next", "orbs now · a new one pushes out the oldest", "hint · half the points").forEach { whole(compose.onNodeWithText(it), it) }
    }

    @Test
    fun `the heroes of the lane and the levels of the bot`() {
        show { MidScreen(midSample(MidViewModel.State.Phase.PICK), LaneSim(seed = 4), elapsedMs = { 0 }, countdown = { 0 }, actions = MidActions()) }

        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val cards = listOf("Juggernaut", "Sniper", "Shadow Fiend", "Lina").map { compose.onNodeWithText(it).getUnclippedBoundsInRoot() }
        cards.forEach { assertWithMessage("$window: the picture is a strip, the card is $it").that(it.width / it.height).isLessThan(1.6f) }
        // beside the heroes of a phone on its side stands the choice of the bot
        val isLow = screen.height < 480.dp
        if (screen.width > screen.height) assertWithMessage("$window: the rows of the heroes").that(cards.map { it.top }.distinct()).hasSize(if (isLow) 2 else 1)
        // the page scrolls on a phone that stands
        if (!isLow && screen.height < 700.dp) return
        val go = whole(compose.onNodeWithText("To the lane"), "To the lane")
        listOf("easy", "medium", "pro").forEach {
            assertWithMessage("$window: '$it' is above the button").that(whole(compose.onNodeWithText(it), it, atLeast = 36.dp).bottom).isAtMost(go.top)
        }
    }

    @Test
    fun `the lane has all the height of a lying screen`() {
        show { MidScreen(midSample(MidViewModel.State.Phase.PLAYING), LaneSim(seed = 4), elapsedMs = { 12_000 }, countdown = { 0 }, actions = MidActions()) }

        val hint = whole(compose.onNodeWithText("tap a creep", substring = true), "the hint")
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        if (screen.width > screen.height) assertWithMessage("$window: the hint $hint").that(hint.left).isGreaterThan(screen.width / 2)
    }

    /** As in a game: the question comes after the intro and the fuse unfolds under it. */
    private fun ask(asked: ShowViewModel.State) {
        var state by mutableStateOf(asked.copy(phase = ShowViewModel.State.Phase.INTRO, question = null))
        show { ShowScreen(state, ShowActions(), online = true, clock = { 0 }) }
        state = asked
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(2_000)
    }

    /** The clocks of the games never stop. */
    private fun show(screen: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { screen() } }
        compose.mainClock.advanceTimeBy(2_000)
    }

    private fun whole(node: SemanticsNodeInteraction, name: String, atLeast: Dp = 8.dp): DpRect {
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val bounds = node.getUnclippedBoundsInRoot()
        val isInside = bounds.left >= screen.left - 1.dp && bounds.top >= screen.top - 1.dp && bounds.right <= screen.right + 1.dp && bounds.bottom <= screen.bottom + 1.dp
        assertWithMessage("$window: '$name' $bounds is on the screen $screen").that(isInside).isTrue()
        assertWithMessage("$window: the size of '$name' $bounds").that(minOf(bounds.width, bounds.height)).isAtLeast(atLeast)
        return bounds
    }

    private infix fun DpRect.overlaps(other: DpRect) = left < other.right && other.left < right && top < other.bottom && other.top < bottom

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun windows(): List<String> = listOf(
            // an iPhone, an iPad mini, an iPad Air and the largest one on their sides, two windows of an iPad, then upright
            "w734dp-h372dp-land", "w1133dp-h744dp-land", "w1180dp-h820dp-land", "w1376dp-h1032dp-land",
            "w900dp-h700dp-land", "w800dp-h850dp-port", "w1080dp-h810dp-land",
            "w393dp-h800dp-port", "w744dp-h1133dp-port", "w1032dp-h1376dp-port",
            // small phones without the bars of the system: on their sides, then upright
            "w688dp-h354dp-land", "w640dp-h312dp-land", "w375dp-h647dp-port", "w360dp-h616dp-port",
        )
    }
}
