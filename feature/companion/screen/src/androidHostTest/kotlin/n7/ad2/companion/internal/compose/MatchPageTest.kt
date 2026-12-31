package n7.ad2.companion.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.ReplayHero
import n7.ad2.companion.engine.ReplaySide
import n7.ad2.companion.engine.Role
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.engine.StoryPurchase
import n7.ad2.companion.engine.benchmarks
import n7.ad2.companion.engine.compare
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.OpenReplay
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
internal class MatchPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private var state: CompanionState by mutableStateOf(CompanionState.Intro)

    private val actions = RecordedActions()

    private fun show(story: MatchStory?, score: String = "11/4/17", isWin: Boolean? = true, justPlayed: Boolean = true, isBeingRead: Boolean = false, hero: String = LEGION, replay: MatchReplay? = null, isAddressOld: Boolean = false) {
        val match = played(hero, score, isWin, now, listOf("blink", "phase_boots"), story)
        val id = match.summary.matchId
        state = home(listOf(match), isAddressOld, justPlayed = id.takeIf { justPlayed }, untold = if (isBeingRead) setOf(id) else emptySet(), replay = OpenReplay(id, replay))
        compose.setContent { CompanionScreen(state, actions, catalog) }
        compose.waitForIdle()
    }

    private fun text(id: StringResource, vararg args: Any) = runBlocking { getString(id, *args) }
    private fun seen(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    private fun seen(id: StringResource, vararg args: Any) = seen(text(id, *args))
    private fun gone(id: StringResource, vararg args: Any) = compose.onNodeWithText(text(id, *args), useUnmergedTree = true).assertDoesNotExist()

    @Test
    fun `a match of the list opens and back leads to the list`() {
        show(story, justPlayed = false)
        gone(Res.string.companion_match_title)
        compose.onNodeWithText("Legion Commander").performClick()
        compose.onNodeWithText(text(Res.string.companion_match_title)).assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText(text(Res.string.companion_home_matches)).assertIsDisplayed()
    }

    @Test
    fun `the match that has just ended opens by itself once`() {
        show(story)
        compose.onNodeWithText(text(Res.string.companion_match_title)).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(Res.string.companion_back)).performClick()
        assertThat(actions.calls).containsExactly("shown", "open ${(state as CompanionState.Home).matches.single().summary.matchId}")
        // the view model has forgotten it, the screen was away for a moment
        val home = (state as CompanionState.Home).copy(justPlayed = null)
        state = CompanionState.NoNetwork
        compose.waitForIdle()
        state = home
        compose.waitForIdle()
        gone(Res.string.companion_match_title)
    }

    @Test
    fun `the next match begins - its screen is there by itself`() {
        show(story)
        state = live()
        compose.waitForIdle()
        gone(Res.string.companion_match_title)
    }

    @Test
    fun `the advice, the deaths and the purchases`() {
        show(story)
        seen(Res.string.companion_advice_missing)
        seen(runBlocking { getPluralString(Res.plurals.companion_advice_times, 2, 2, 4) })
        seen("14:03")
        seen(Res.string.companion_death_gold, "1,240")
        assertThat(compose.onAllNodesWithText(text(Res.string.companion_death_missing), useUnmergedTree = true).fetchSemanticsNodes()).hasSize(2)
        seen(Res.string.companion_death_away, 71)
        compose.onNodeWithContentDescription(text(Res.string.companion_death_map)).performScrollTo().assertIsDisplayed()
        seen("Black King Bar")
        seen("26:10")
        seen(Res.string.companion_own_base)
        // it was bought while the phone was away
        seen("Overwhelming Blink")
        gone(Res.string.companion_deaths_seen, 4, 4)
    }

    @Test
    fun `a lost match where the buyback was spent`() {
        val spent = StoryDeath(2700, MapShare(.5f, .5f), 95, 600, listOf(DeathCause.NO_BUYBACK))
        show(story.copy(deaths = story.deaths + spent, until = 2760), isWin = false)
        seen(Res.string.companion_advice_buyback)
        seen(Res.string.companion_death_buyback)
    }

    @Test
    fun `purchases go by their time, the time is first`() {
        val usual = catalog.hero(LEGION)!!.builds.minutes
        fun at(valve: String, late: Int) = StoryPurchase(valve, (usual.getValue(valve) + late) * 60 + 59)
        show(story.copy(deaths = emptyList(), purchases = listOf(at("phase_boots", 0), at("blink", 3), at("black_king_bar", -2))), score = "3/0/9")
        seen(Res.string.companion_purchase_same)
        seen(Res.string.companion_purchase_later, 3)
        seen(Res.string.companion_purchase_sooner, 2)
        fun left(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left
        assertThat(left("${usual.getValue("blink") + 3}:59")).isLessThan(left("Blink Dagger"))
    }

    @Test
    fun `in Turbo nothing is compared`() {
        show(story.copy(isTurbo = true))
        seen("Black King Bar")
        compose.onNodeWithText("pros", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `a place of the game is at the same place of the picture`() {
        assertThat(onPicture(MapShare(.5f, .5f))).isEqualTo(Offset(.5f, .5f))
        // the first tower of Radiant in the middle lane: where it stood in a real match and where the lane is on the picture
        val tower = onPicture(MapShare(.4308f, .5681f))
        assertThat(tower.x).isWithin(.002f).of(385f / 904)
        assertThat(tower.y).isWithin(.002f).of(518f / 904)
    }

    @Test
    fun `a big item that came late`() {
        val usual = catalog.hero(LEGION)!!.builds.minutes.getValue("blink")
        show(story.copy(deaths = emptyList(), purchases = listOf(StoryPurchase("blink", (usual + 6) * 60))), score = "3/0/9")
        seen(Res.string.companion_advice_sooner, "Blink Dagger")
        seen(Res.string.companion_advice_sooner_text, usual + 6, usual)
        seen(Res.string.companion_deaths_none)
    }

    private fun timeLine() = compose.onNodeWithContentDescription(text(Res.string.companion_replay_position))

    private fun goTo(clock: Int) {
        timeLine().performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(clock.toFloat()) }
        compose.waitForIdle()
    }

    @Test
    fun `the line of time goes back and forth`() {
        show(story, replay = replay)
        seen(Res.string.companion_replay_title)
        seen(Res.string.companion_replay_hint)
        goTo(605)
        seen("10:05")
        seen(Res.string.companion_replay_tower_own)
        goTo(1310)
        seen(Res.string.companion_replay_tower_enemy)
        goTo(705)
        seen("11:45")
        seen(Res.string.companion_replay_kill)
        goTo(1160)
        seen(text(Res.string.companion_replay_bought, "Blink Dagger"))
        goTo(845)
        seen(Res.string.companion_replay_death)
        // nothing new for a minute
        goTo(1000)
        seen("16:40")
        gone(Res.string.companion_replay_death)
        gone(Res.string.companion_replay_hint)
    }

    @Test
    fun `a finger on the line moves the match`() {
        show(story, replay = replay)
        timeLine().performScrollTo().performTouchInput { swipe(Offset(width * .1f, centerY), Offset(width * .5f, centerY)) }
        compose.waitForIdle()
        seen("20:00")
    }

    @Test
    fun `it plays to the end and shows the whole match again`() {
        show(story, replay = replay)
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).performClick()
        compose.mainClock.advanceTimeBy(10_100)
        compose.onNodeWithText("3:2", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_pause)).performClick()
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("3:2", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).performClick()
        compose.mainClock.advanceTimeBy(112_000)
        compose.mainClock.autoAdvance = true
        seen(Res.string.companion_replay_hint)
    }

    @Test
    fun `a tap on a death shows how it came`() {
        show(story, replay = replay)
        compose.onNodeWithText("24:50").performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("24:50").performClick()
        compose.mainClock.advanceTimeBy(1_100)
        compose.onNodeWithText("24:3", substring = true, useUnmergedTree = true).assertExists()
        compose.mainClock.advanceTimeBy(8_000)
        // it stops right after the death
        compose.onNodeWithText("24:52", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).assertExists()
    }

    @Test
    fun `the screen does not go dark while a long match is played`() {
        val long = MatchReplay(0, listOf(ReplayHero(LEGION, ReplaySide.PLAYER, IntArray(2500) { 500_000 })), emptyList(), emptyList())
        show(story, replay = long)
        val play = compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).performScrollTo()
        compose.mainClock.autoAdvance = false
        play.performClick()
        compose.mainClock.advanceTimeBy(200_000)
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_pause)).assertExists()
        gone(Res.string.companion_home_dark)
        // it has ended, and the time without a touch begins from here
        compose.mainClock.advanceTimeBy(100_000)
        compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).assertExists()
        gone(Res.string.companion_home_dark)
        compose.mainClock.advanceTimeBy(140_000)
        compose.onNodeWithText(text(Res.string.companion_home_dark), useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the phone does not fall asleep while a match is played, with an old address too`() {
        show(story, replay = replay, isAddressOld = true)
        val play = compose.onNodeWithContentDescription(text(Res.string.companion_replay_play)).performScrollTo()
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isFalse()
        compose.mainClock.autoAdvance = false
        play.performClick()
        compose.mainClock.advanceTimeBy(500)
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isTrue()
    }

    private fun bounds(description: StringResource) = compose.onNodeWithContentDescription(text(description)).getUnclippedBoundsInRoot()

    @Test
    @Config(qualifiers = "w780dp-h340dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the map and the time fit a low screen together`() {
        show(story, replay = replay)
        compose.onNodeWithText("24:50").performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("24:50").performClick()
        compose.mainClock.advanceTimeBy(9_000)
        val clock = compose.onNodeWithText("24:52", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertThat(bounds(Res.string.companion_death_map).top).isAtLeast(bounds(Res.string.companion_back).bottom)
        assertThat(clock.bottom).isAtMost(340.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 2f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the words about the moment do not move the deaths`() {
        show(story, replay = replay)
        fun room() = compose.onNodeWithText(text(Res.string.companion_deaths), useUnmergedTree = true).getUnclippedBoundsInRoot().top - timeLine().getUnclippedBoundsInRoot().top
        val rooms = listOf(1160, 1000, 605).map { goTo(it); room().value }
        rooms.forEach { assertThat(it).isWithin(.5f).of(rooms.first()) }
    }

    @Test
    fun `a building that fell while the phone was away is not told about`() {
        val tower = replay.buildings.first()
        show(story, replay = MatchReplay(replay.from, replay.heroes, listOf(tower.copy(isFallSeen = false)), emptyList()))
        goTo(605)
        gone(Res.string.companion_replay_tower_own)
    }

    @Test
    fun `without a replay there is the map of the deaths only`() {
        show(story)
        compose.onNodeWithContentDescription(text(Res.string.companion_death_map)).assertExists()
        timeLine().assertDoesNotExist()
        gone(Res.string.companion_replay_hint)
    }

    @Test
    fun `no mistakes - no advice`() {
        show(story.copy(deaths = story.deaths.takeLast(1), purchases = story.purchases.take(1)), score = "3/1/9")
        gone(Res.string.companion_next_match)
        seen(Res.string.companion_deaths)
    }

    @Test
    fun `half of the match was not seen`() {
        show(story.copy(isWhole = false), score = "11/6/17")
        seen(Res.string.companion_part_story)
        seen(Res.string.companion_deaths_seen, 4, 6)
        gone(Res.string.companion_next_match)
    }

    @Test
    fun `an old match without a recording`() {
        show(null)
        seen(Res.string.companion_no_story)
        seen(Res.string.companion_final_items)
        compose.onNodeWithContentDescription("Blink Dagger").assertIsDisplayed()
        gone(Res.string.companion_deaths)
    }

    @Test
    fun `the recording is still being read`() {
        show(null, isBeingRead = true)
        seen(Res.string.companion_story_soon)
        gone(Res.string.companion_no_story)
    }

    @Test
    fun `the end was not seen - no praise and no advice`() {
        show(story.copy(deaths = emptyList()), score = "3/0/9", isWin = null)
        seen(Res.string.companion_part_story)
        gone(Res.string.companion_deaths_none)
        gone(Res.string.companion_next_match)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xhdpi")
    // without it every letter is one pixel wide
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a long name is not torn by the score`() {
        show(null, score = "12/10/25", hero = "npc_dota_hero_broodmother", justPlayed = false)
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(bounds("12/10/25").top).isAtLeast(bounds("Broodmother").bottom)
    }

    @Test
    fun `a gravestone stands in the place of the hero until the hero is back and then stays a little smaller`() {
        // 10:00, twenty seconds
        val death = story.deaths.first().copy(at = 600, seconds = 20, place = MapShare(.5f, .5f))
        assertThat(listOf(599f, 600f, 619f, 620f).map(death::isLyingAt)).containsExactly(false, true, true, false).inOrder()
        val sizes = listOf(null, 599f, 610f, 700f).map(death::graveSize)
        assertThat(sizes[0]).isEqualTo(1f)
        assertThat(sizes[1]).isEqualTo(0f)
        assertThat(sizes[2]).isEqualTo(1f)
        assertThat(sizes[3]).isGreaterThan(0f)
        assertThat(sizes[3]).isLessThan(1f)
        // nobody knows where to put it: the hero stays
        assertThat(death.copy(place = null).isLyingAt(610f)).isFalse()
    }

    @Test
    fun `deaths at one place are all seen on the map`() {
        val spot = Offset(.98f, .5f)
        val spread = spread(List(8) { spot } + null + Offset(.2f, .2f), distance = .08f, edge = .05f)
        assertThat(spread[8]).isNull()
        assertThat(spread[9]).isEqualTo(Offset(.2f, .2f))
        val marks = spread.take(8).filterNotNull()
        assertThat(marks.all { it.x in .05f..<.951f && it.y in .05f..<.951f }).isTrue()
        marks.forEachIndexed { i, one -> marks.drop(i + 1).forEach { assertThat((it - one).getDistance()).isGreaterThan(.06f) } }
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-xhdpi")
    fun `two columns on a wide screen`() {
        show(story)
        fun left(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left
        assertThat(left(text(Res.string.companion_purchases))).isGreaterThan(left(text(Res.string.companion_deaths)) + 400)
    }

    // ---- how good it was

    private val usual get() = benchmarks((state as CompanionState.Home).matches.first().summary, story)!!
    private fun compared(role: Role) = usual.getValue(role).compare((state as CompanionState.Home).matches.first().summary)
    private fun role(id: StringResource) = compose.onNodeWithText(text(id))

    @Test
    fun `the gold and the last hits are compared with others on the hero`() {
        show(story)
        role(Res.string.companion_role_core).performScrollTo().assertIsSelected()
        val core = compared(Role.CORE)
        val gold = compose.onNodeWithText(text(Res.string.companion_match_gold)).fetchSemanticsNode()
        assertThat(gold.config[SemanticsProperties.Text].map { it.text }).containsExactly("500", text(Res.string.companion_match_gold), text(Res.string.companion_benchmark_more, core.gold!!)).inOrder()

        role(Res.string.companion_role_support).performClick().assertIsSelected()
        role(Res.string.companion_role_core).assertIsNotSelected()
        val support = compared(Role.SUPPORT)
        assertThat(support.gold).isGreaterThan(core.gold)
        compose.onNodeWithText(text(Res.string.companion_match_gold)).assertTextContains(text(Res.string.companion_benchmark_more, support.gold!!))
        compose.onNodeWithText(text(Res.string.companion_match_last_hits)).assertTextContains(text(Res.string.companion_benchmark_more, support.lastHits!!))
    }

    @Test
    fun `the role of the hero is remembered for its next match`() {
        val matches = listOf(played(LEGION, "1/2/3", true, now, story = story), played(LEGION, "4/5/6", true, now - 1, story = story), played("npc_dota_hero_axe", "7/8/9", true, now - 2, story = story))
        state = home(matches)
        compose.setContent { CompanionScreen(state, actions, catalog) }
        fun open(score: String) = compose.onNodeWithText(score).performScrollTo().performClick()
        fun back() = compose.onNodeWithContentDescription(text(Res.string.companion_back)).performClick()
        open("1/2/3")
        role(Res.string.companion_role_support).performScrollTo().performClick()
        back()
        open("4/5/6")
        role(Res.string.companion_role_support).assertIsSelected()
        back()
        open("7/8/9")
        role(Res.string.companion_role_core).assertIsSelected()
    }

    @Test
    fun `there is nothing to compare Turbo with`() {
        show(story.copy(isTurbo = true))
        seen(Res.string.companion_match_gold)
        gone(Res.string.companion_benchmark_whom)
        gone(Res.string.companion_role_core)
    }

    @Test
    fun `a match without its story or its end is not compared`() {
        show(story, isWin = null)
        gone(Res.string.companion_benchmark_whom)
        state = home(listOf(played(LEGION, "11/4/17", isWin = true, now)))
        compose.waitForIdle()
        gone(Res.string.companion_benchmark_whom)
    }

    @Test
    fun `the poorest match is not compared at all`() {
        val match = played(LEGION, "0/9/1", isWin = false, now, story = story)
        state = home(listOf(match.copy(summary = match.summary.copy(goldPerMinute = 100, lastHits = 10))), justPlayed = match.summary.matchId)
        compose.setContent { CompanionScreen(state, actions, catalog) }
        seen(Res.string.companion_match_gold)
        gone(Res.string.companion_benchmark_whom)
        gone(Res.string.companion_role_core)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `with the largest letters the roles fit a narrow phone`() {
        show(story)
        listOf(Res.string.companion_role_core, Res.string.companion_role_support).forEach { id ->
            val node = compose.onNodeWithText(text(id), useUnmergedTree = true).performScrollTo()
            val results = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            assertThat(results.single().lineCount).isEqualTo(1)
            assertThat(results.single().hasVisualOverflow).isFalse()
            // the letters of an iPhone are a little wider
            assertThat(results.single().run { getLineRight(0) / layoutInput.constraints.maxWidth }).isLessThan(.94f)
            val button = compose.onNodeWithText(text(id)).getUnclippedBoundsInRoot()
            assertThat(button.bottom - button.top).isAtLeast(48.dp)
            assertThat(button.right).isAtMost(320.dp)
        }
    }
}
