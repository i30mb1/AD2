package n7.ad2.companion.internal.compose

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.ProfileState
import n7.ad2.companion.internal.data.Profile
import n7.ad2.companion.internal.data.ProfileHero
import n7.ad2.companion.internal.data.ProfileMatch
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

/** The own statistics: first the question, then the card above the matches and its page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ProfilePageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private val actions = RecordedActions()
    private var state: CompanionState by mutableStateOf(CompanionState.Intro)

    private val profile = Profile(
        rank = 53,
        place = null,
        wins = 700,
        losses = 534,
        matches = List(20) { ProfileMatch(id = 100L - it, hero = if (it == 0) 97 else 9999, isWin = it < 12, kills = 11, deaths = 5, assists = 17, seconds = 2601, startedAt = now - it * 1000) },
        heroes = listOf(ProfileHero(2, games = 100, wins = 56), ProfileHero(3, games = 7, wins = 7)),
    )
    private val agreed = ProfileState.Agreed(NUMBER, profile)

    private fun show(profile: ProfileState) {
        val deaths = List(4) { StoryDeath(600, MapShare(.5f, .25f), 30, 4000, listOf(DeathCause.ENEMIES_MISSING)) }
        val matches = (1..3).map { played(LEGION, "$it/4/0", true, now - it, story = story.copy(deaths = deaths)) }
        state = home(matches, profile = profile)
        compose.setContent { CompanionScreen(state, actions, catalog) }
        compose.waitForIdle()
    }

    private fun change(profile: ProfileState) {
        state = (state as CompanionState.Home).copy(profile = profile)
        compose.waitForIdle()
    }

    private fun text(id: StringResource, vararg args: Any) = runBlocking { getString(id, *args) }
    private fun plural(id: PluralStringResource, count: Int, vararg args: Any) = runBlocking { getPluralString(id, count, *args) }
    private fun node(text: String) = compose.onNodeWithText(text)
    private fun node(id: StringResource, vararg args: Any) = node(text(id, *args))
    private fun gone(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).assertDoesNotExist()
    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun scrollTo(text: String): SemanticsNodeInteraction {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        return node(text).assertIsDisplayed()
    }

    @Test
    fun `before anything is sent the page says what, to whom and what for`() {
        show(ProfileState.Asked(NUMBER))
        node(Res.string.companion_profile_title).assertIsDisplayed().performClick()
        node(Res.string.companion_profile_what_number, NUMBER).assertIsDisplayed()
        node(Res.string.companion_profile_whom_text).assertIsDisplayed()
        node(Res.string.companion_profile_why_text).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()

        node(Res.string.companion_profile_later).performScrollTo().performClick()
        node(Res.string.companion_home_matches).assertIsDisplayed()
        assertThat(actions.calls).isEmpty()

        node(Res.string.companion_profile_title).performClick()
        node(Res.string.companion_profile_agree).performScrollTo().performClick()
        assertThat(actions.calls).containsExactly("agree $NUMBER")
    }

    @Test
    fun `an unknown number is typed, a wrong one goes nowhere`() {
        show(ProfileState.Asked(null))
        node(Res.string.companion_profile_title).performClick()
        node(Res.string.companion_profile_agree).performScrollTo().performClick()
        node(Res.string.companion_profile_id_wrong).performScrollTo().assertIsDisplayed()
        // the long number of Steam is not the one
        compose.onNode(hasSetTextAction()).performTextInput("76561198262479756")
        gone(text(Res.string.companion_profile_id_wrong))
        node(Res.string.companion_profile_agree).performScrollTo().performClick()
        node(Res.string.companion_profile_id_wrong).performScrollTo().assertIsDisplayed()
        assertThat(actions.calls).isEmpty()
    }

    @Test
    fun `the typed number is what the player agrees to`() {
        show(ProfileState.Asked(null))
        node(Res.string.companion_profile_title).performClick()
        compose.onNodeWithContentDescription(text(Res.string.companion_profile_id)).performTextInput("ID 302214028")
        node(Res.string.companion_profile_agree).performScrollTo().performClick()
        assertThat(actions.calls).containsExactly("agree $NUMBER")
    }

    @Test
    fun `the card names the medal and the wins, its page tells the rest`() {
        show(agreed)
        assertThat(actions.calls).containsExactly("profile")
        node("Ранг: Легенда\u00a03").assertIsDisplayed().assertTextContains("12\u00a0побед из\u00a0последних\u00a020").performClick()

        node("Ранг: Легенда\u00a03").assertIsDisplayed()
        node("1\u00a0234\u00a0матча\u00a0· 57%\u00a0побед").assertIsDisplayed()
        scrollTo("Axe").assertTextContains("100\u00a0матчей\u00a0· 56%\u00a0побед")
        // seven wins of seven are not a hundred per cent yet
        compose.onNode(hasText("7\u00a0матчей\u00a0· ${text(Res.string.companion_profile_rate_few)}")).assertIsDisplayed()
        scrollTo("Magnus").assertTextContains("Победа, ${text(Res.string.companion_today)}, 43\u00a0мин")
        back()
        node(Res.string.companion_home_matches).assertIsDisplayed()
    }

    @Test
    fun `a hero that is newer than the app has a place too`() {
        show(agreed)
        node("Ранг: Легенда\u00a03").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(Res.string.companion_profile_new_hero)))
    }

    @Test
    fun `the best have a place, a newcomer has no rank`() {
        show(agreed.copy(profile = profile.copy(rank = 80, place = 4)))
        node("Ранг: Титан, 4\u2011е\u00a0место").assertIsDisplayed()
        change(agreed.copy(profile = profile.copy(rank = 80)))
        node("Ранг: Титан").assertIsDisplayed()
        change(agreed.copy(profile = profile.copy(rank = null, matches = profile.matches.take(3))))
        node(Res.string.companion_rank_none).assertIsDisplayed().assertTextContains(text(Res.string.companion_profile_few))
    }

    @Test
    fun `without the internet it may be tried again, what was loaded stays`() {
        show(ProfileState.Agreed(NUMBER, profile = null, problem = ProfileState.Problem.NO_INTERNET))
        node(Res.string.companion_profile_title).assertTextContains(text(Res.string.companion_profile_offline)).performClick()
        compose.waitForIdle()
        actions.calls.clear()
        node(Res.string.companion_profile_again).performClick()
        assertThat(actions.calls).containsExactly("profile")

        change(agreed.copy(problem = ProfileState.Problem.NO_INTERNET))
        node("Ранг: Легенда\u00a03").assertIsDisplayed()
        node(Res.string.companion_profile_old).assertIsDisplayed()
    }

    @Test
    fun `every other trouble has its words`() {
        show(ProfileState.Agreed(NUMBER, profile = null, isLoading = true))
        node(Res.string.companion_profile_title).assertTextContains(text(Res.string.companion_profile_loading)).performClick()
        node(Res.string.companion_profile_loading).assertIsDisplayed()

        change(ProfileState.Agreed(NUMBER, profile = null, problem = ProfileState.Problem.BUSY))
        node(Res.string.companion_profile_busy).assertIsDisplayed()
        node(Res.string.companion_profile_wait).assertIsDisplayed()
        // it would only make OpenDota angrier
        gone(text(Res.string.companion_profile_again))

        change(ProfileState.Agreed(NUMBER, profile = null, problem = ProfileState.Problem.SILENT))
        node(Res.string.companion_profile_silent).assertIsDisplayed()

        change(ProfileState.Agreed(NUMBER, Profile.EMPTY, isTyped = true))
        node(Res.string.companion_profile_hidden).assertIsDisplayed()
        node(Res.string.companion_profile_hidden_text).assertIsDisplayed()
        gone(text(Res.string.companion_rank_none))
        actions.calls.clear()
        node(Res.string.companion_profile_id_change).performClick()
        assertThat(actions.calls).containsExactly("forget")
    }

    // the phone lies here for hours, nothing else starts the page anew
    @Test
    fun `the one who comes back to the page later asks again`() {
        show(ProfileState.Agreed(NUMBER, profile = null, problem = ProfileState.Problem.BUSY))
        actions.calls.clear()
        node(Res.string.companion_profile_title).performClick()
        compose.waitForIdle()
        assertThat(actions.calls).containsExactly("profile")
    }

    @Test
    fun `a typed number without matches may be a mistake`() {
        show(ProfileState.Agreed(NUMBER, Profile.EMPTY, isTyped = true))
        node(Res.string.companion_profile_title).performClick()
        node(Res.string.companion_profile_hidden_typed).assertIsDisplayed()
        change(ProfileState.Agreed(NUMBER, Profile.EMPTY))
        gone(text(Res.string.companion_profile_hidden_typed))
    }

    @Test
    fun `the number that came from Dota is not to be corrected`() {
        show(ProfileState.Agreed(NUMBER, Profile.EMPTY))
        node(Res.string.companion_profile_title).assertTextContains(text(Res.string.companion_profile_hidden)).performClick()
        gone(text(Res.string.companion_profile_id_change))
    }

    @Test
    fun `the switch takes the agreement back, and asks before it is given again`() {
        show(agreed)
        node(Res.string.companion_settings).performClick()
        actions.calls.clear()
        node(Res.string.companion_profile_title).performScrollTo().assertIsOn().performClick()
        assertThat(actions.calls).containsExactly("forget")

        change(ProfileState.Asked(NUMBER))
        node(Res.string.companion_profile_title).assertIsOff().performClick()
        assertThat(actions.calls).containsExactly("forget")
        node(Res.string.companion_profile_question).assertIsDisplayed()
        back()
        node(Res.string.companion_profile_title).assertIsOff()
    }

    @Test
    fun `during a match there is nothing about the statistics in the settings`() {
        state = live()
        compose.setContent { CompanionScreen(state, actions, catalog) }
        node(Res.string.companion_settings).performClick()
        gone(text(Res.string.companion_profile_title))
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    fun `the matches still begin on the first screen of a small phone`() {
        show(agreed)
        node(Res.string.companion_habit_missing).assertIsDisplayed()
        node(Res.string.companion_home_matches).assertIsDisplayed()
        change(ProfileState.Asked(null))
        node(Res.string.companion_home_matches).assertIsDisplayed()
    }

    // ---- small, lying and large

    /** The words of the page that are cut or stand out of the screen. */
    private fun checkWords(width: Int, vararg texts: String) = texts.forEach { text ->
        val node = compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo()
        assertWithMessage(text).that(node.getUnclippedBoundsInRoot().right).isAtMost(width.dp)
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.single()
        assertWithMessage("$text is cut").that((0..<layout.lineCount).maxOf(layout::getLineRight)).isAtMost(layout.size.width + 1f)
        (0..<layout.lineCount - 1).map { layout.getLineEnd(it) }.forEach { end ->
            assertWithMessage("$text is torn at $end").that(text[end - 1].isLetter() && text[end].isLetter()).isFalse()
        }
    }

    private fun checkQuestion(width: Int) {
        show(ProfileState.Asked(null))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(Res.string.companion_profile_title)))
        node(Res.string.companion_profile_title).performClick()
        checkWords(
            width,
            text(Res.string.companion_profile_question),
            text(Res.string.companion_profile_what_text),
            text(Res.string.companion_profile_whom_text),
            text(Res.string.companion_profile_id_hint),
            text(Res.string.companion_profile_undo),
            text(Res.string.companion_profile_agree),
            text(Res.string.companion_profile_later),
        )
        listOf(Res.string.companion_profile_agree, Res.string.companion_profile_later).forEach { id ->
            val button = node(id).getUnclippedBoundsInRoot()
            assertThat(button.bottom - button.top).isAtLeast(48.dp)
        }
        val field = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        assertThat(field.right).isAtMost(width.dp)
        assertThat(field.bottom - field.top).isAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the question is whole on a narrow phone with the largest letters`() = checkQuestion(320)

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the name of the switch is not torn`() {
        show(agreed)
        node(Res.string.companion_settings).performClick()
        checkWords(320, text(Res.string.companion_profile_title), text(Res.string.companion_profile_switch))
    }

    @Test
    @Config(qualifiers = "ru-w750dp-h360dp-land-xhdpi", fontScale = 1.3f)
    fun `the question is whole on a phone that lies`() = checkQuestion(750)

    @Test
    @Config(qualifiers = "ru-w750dp-h360dp-land-xhdpi", fontScale = 2f)
    fun `a trouble is whole on a phone that lies, over the bar of the system`() {
        show(ProfileState.Agreed(NUMBER, profile = null, problem = ProfileState.Problem.NO_INTERNET))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(Res.string.companion_profile_title)))
        node(Res.string.companion_profile_title).performClick()
        cover(WindowInsetsCompat.Type.navigationBars(), 48)
        assertThat(endOf(Res.string.companion_profile_again)).isAtMost(312.dp)

        change(ProfileState.Agreed(NUMBER, Profile.EMPTY, isTyped = true))
        assertThat(endOf(Res.string.companion_profile_id_change)).isAtMost(312.dp)
    }

    /** The lower edge of the last button when the page is scrolled to its end. */
    private fun endOf(button: StringResource): Dp {
        repeat(3) { compose.onRoot().performTouchInput { swipeUp() } }
        return node(button).assertIsDisplayed().getUnclippedBoundsInRoot().bottom
    }

    @Test
    @Config(qualifiers = "ru-w750dp-h360dp-land-xhdpi")
    fun `the keyboard does not cover the number that is being typed`() {
        show(ProfileState.Asked(null))
        node(Res.string.companion_profile_title).performClick()
        compose.onNode(hasSetTextAction()).performScrollTo().performClick()
        cover(WindowInsetsCompat.Type.ime(), 200)
        assertThat(compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot().bottom).isAtMost(160.dp)
        node(Res.string.companion_profile_agree).performScrollTo()
        assertThat(node(Res.string.companion_profile_agree).getUnclippedBoundsInRoot().bottom).isAtMost(160.dp)
    }

    /** The system draws something of its own over the lower edge. */
    private fun cover(type: Int, height: Int) {
        compose.runOnUiThread {
            val pixels = (height * compose.density.density).toInt()
            val insets = WindowInsetsCompat.Builder().setInsets(type, Insets.of(0, 0, 0, pixels)).setVisible(type, true).build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), insets)
        }
        compose.waitForIdle()
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the statistics are whole on a narrow phone with the largest letters`() {
        show(agreed.copy(profile = profile.copy(rank = 63)))
        node("Ранг: Властелин\u00a03").performClick()
        compose.onNode(isHeading() and hasText("Ранг: Властелин\u00a03")).assertIsDisplayed()
        val score = compose.onNode(hasScrollToNodeAction()).run {
            performScrollToNode(hasText("Magnus") and hasText("11/5/17"))
            compose.onNode(hasText("Magnus") and hasText("11/5/17")).getUnclippedBoundsInRoot()
        }
        assertThat(score.right).isAtMost(320.dp)
    }

    private companion object {
        /** A professional from the public list of OpenDota. */
        const val NUMBER = "302214028"
    }
}
