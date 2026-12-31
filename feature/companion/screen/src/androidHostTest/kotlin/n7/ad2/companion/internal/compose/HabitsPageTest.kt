package n7.ad2.companion.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.PlayedMatch
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What is repeated from match to match: the row above the list and its page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class HabitsPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private var state: CompanionState by mutableStateOf(CompanionState.Intro)

    /** One place for every side. */
    private val top = MapShare(.5f, .25f)
    private val bottom = MapShare(.5f, .75f)

    private fun match(number: Int, isRadiant: Boolean, vararg causes: DeathCause): PlayedMatch {
        val deaths = causes.map { StoryDeath(600, if (isRadiant) top else bottom, 30, 4000, listOf(it)) }
        return played(LEGION, "$number/${deaths.size}/0", true, now - number, story = story.copy(deaths = deaths, isRadiant = isRadiant))
    }

    /** Seven deaths, four of them alone; five for Radiant and two for Dire. */
    private val matches = listOf(
        match(1, isRadiant = true, DeathCause.ALONE, DeathCause.GOLD_UNSPENT, DeathCause.ALONE),
        match(2, isRadiant = false, DeathCause.ALONE, DeathCause.LOW_HEALTH),
        match(3, isRadiant = true, DeathCause.ALONE, DeathCause.GOLD_UNSPENT),
    )

    private fun show(matches: List<PlayedMatch> = this.matches) {
        state = home(matches)
        compose.setContent { CompanionScreen(state, RecordedActions(), catalog) }
        compose.waitForIdle()
    }

    private fun text(id: StringResource, vararg args: Any) = runBlocking { getString(id, *args) }
    private fun plural(id: PluralStringResource, count: Int, vararg args: Any) = runBlocking { getPluralString(id, count, *args) }
    private fun row() = compose.onNodeWithText(text(Res.string.companion_habit_alone))
    private fun gone(id: StringResource) = compose.onNodeWithText(text(id), useUnmergedTree = true).assertDoesNotExist()
    private fun map() = compose.onNodeWithContentDescription(text(Res.string.companion_death_map))

    /** How many red points are around a place of the map. */
    private fun red(place: MapShare): Int {
        val pixels = map().performScrollTo().captureToImage().toPixelMap()
        val (x, y) = onPicture(place) * pixels.width.toFloat()
        return (-20..20).sumOf { dx -> (-20..20).count { dy -> pixels[x.toInt() + dx, y.toInt() + dy].run { red > .6f && green < .4f && blue < .4f } } }
    }

    @Test
    fun `the habit is above the matches`() {
        show()
        row().assertIsDisplayed().assertTextContains(plural(Res.plurals.companion_habit_times, 7, 4, 7))
        val list = compose.onNodeWithText(text(Res.string.companion_home_matches)).getUnclippedBoundsInRoot()
        assertThat(row().getUnclippedBoundsInRoot().bottom).isAtMost(list.top)
    }

    @Test
    fun `nothing is repeated - nothing is said`() {
        show(matches.take(2))
        gone(Res.string.companion_habit_alone)
        gone(Res.string.companion_habit_title)
    }

    @Test
    fun `the page has all the causes, back leads to the list`() {
        show()
        row().performClick()
        fun cause(id: StringResource, times: Int) = compose.onNodeWithText(text(id)).performScrollTo().assertIsDisplayed().assertTextContains(plural(Res.plurals.companion_habit_times, 7, times, 7))
        compose.onNodeWithText(text(Res.string.companion_habit_matches, 3)).assertIsDisplayed()
        cause(Res.string.companion_death_alone, 4)
        cause(Res.string.companion_habit_death_gold, 2)
        cause(Res.string.companion_death_health, 1)
        gone(Res.string.companion_death_bar)

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        row().assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription(text(Res.string.companion_back)).performClick()
        row().assertIsDisplayed()
    }

    @Test
    fun `the deaths of the two sides are never on one map`() {
        show()
        row().performClick()
        // most of the matches were played for it
        compose.onNodeWithText(text(Res.string.companion_habit_radiant)).performScrollTo().assertIsSelected()
        assertThat(red(top)).isGreaterThan(50)
        assertThat(red(bottom)).isEqualTo(0)

        compose.onNodeWithText(text(Res.string.companion_habit_dire)).performScrollTo().performClick().assertIsSelected()
        assertThat(red(top)).isEqualTo(0)
        assertThat(red(bottom)).isGreaterThan(50)
    }

    @Test
    fun `the name of the base does not hide a death beside it`() {
        val base = MapShare(.12f, .9f)
        show(matches.map { match -> match.copy(story = match.story!!.copy(isRadiant = true, deaths = match.story.deaths.map { it.copy(place = base) })) })
        row().performClick()
        assertThat(red(base)).isGreaterThan(50)
    }

    @Test
    fun `always the same side - there is nothing to switch`() {
        show(matches.map { it.copy(story = it.story!!.copy(isRadiant = false)) })
        row().performClick()
        map().performScrollTo().assertIsDisplayed()
        gone(Res.string.companion_habit_dire)
    }

    @Test
    fun `the match that has just ended goes over the page`() {
        show()
        row().performClick()
        state = home(matches, justPlayed = matches.first().summary.matchId)
        compose.waitForIdle()
        compose.onNodeWithText(text(Res.string.companion_match_title)).assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText(text(Res.string.companion_habit_causes)).assertExists()
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the page fits a narrow phone with the largest letters`() {
        show()
        row().performScrollTo().performClick()
        listOf(Res.string.companion_habit_radiant, Res.string.companion_habit_dire).forEach { id ->
            val side = compose.onNodeWithText(text(id)).performScrollTo().getUnclippedBoundsInRoot()
            assertThat(side.right).isAtMost(320.dp)
            assertThat(side.bottom - side.top).isAtLeast(48.dp)
        }
    }

    @Test
    @Config(qualifiers = "w750dp-h360dp-land-xhdpi")
    fun `on its side the map and its switch fit the screen together`() {
        show()
        row().performScrollTo().performClick()
        map().performScrollTo()
        val map = map().getUnclippedBoundsInRoot()
        val sides = compose.onNodeWithText(text(Res.string.companion_habit_dire)).getUnclippedBoundsInRoot()
        assertThat(sides.top).isAtLeast(compose.onNodeWithContentDescription(text(Res.string.companion_back)).getUnclippedBoundsInRoot().bottom)
        assertThat(map.bottom).isAtMost(360.dp)
        assertThat(map.right - map.left).isAtLeast(160.dp)
    }

    @Test
    @Config(qualifiers = "w820dp-h1180dp-xhdpi")
    fun `on a tablet the map stands beside the causes`() {
        show()
        row().performClick()
        val causes = compose.onNodeWithText(text(Res.string.companion_death_alone)).getUnclippedBoundsInRoot()
        assertThat(map().getUnclippedBoundsInRoot().left).isAtLeast(causes.right)
    }
}
