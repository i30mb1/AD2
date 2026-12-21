package n7.ad2.drawer.internal.survey

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.drawer.internal.data.remote.model.VOMenuType
import n7.ad2.feature.drawer.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru-w360dp-h740dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class SurveyPageTest {

    @get:Rule val compose = createComposeRule()

    private val restoration = StateRestorationTester(compose)
    private val votes = mutableListOf<Triple<VOMenuType, Vote, String>>()
    private val ideas = mutableListOf<String>()
    private var isLeft = false
    private var state by mutableStateOf(
        SurveyState(listOf(SurveyState.Section(VOMenuType.HEROES, "Герои", vote = null), SurveyState.Section(VOMenuType.GAMES, "Игры", Vote.KEEP))),
    )

    private fun show() = restoration.setContent {
        AppTheme {
            SurveyPage(
                state,
                onVote = { type, vote, text ->
                    votes += Triple(type, vote, text)
                    state = state.copy(sections = state.sections.map { if (it.type == type) it.copy(vote = vote) else it })
                },
                onIdea = { ideas += it },
                onBack = { isLeft = true },
            )
        }
    }

    private fun vote(section: VOMenuType, title: String) = compose.onNode(hasText(title) and hasAnyAncestor(hasTestTag(section.name)))

    @Test
    fun `remove and keep are said with one tap`() {
        show()
        vote(VOMenuType.GAMES, "Оставить").assertIsSelected()
        vote(VOMenuType.HEROES, "Убрать").performClick()
        assertThat(votes).containsExactly(Triple(VOMenuType.HEROES, Vote.REMOVE, ""))
        vote(VOMenuType.HEROES, "Убрать").assertIsSelected()
    }

    @Test
    fun `redo asks what, the words survive a turn and may be left empty`() {
        show()
        vote(VOMenuType.HEROES, "Переделать").performClick()
        assertThat(votes).isEmpty()
        vote(VOMenuType.HEROES, "Переделать").assertIsSelected()
        compose.onNodeWithTag("redo").performTextInput("быстрее")
        restoration.emulateSavedInstanceStateRestore()
        vote(VOMenuType.HEROES, "Отправить").performScrollTo().performClick()
        assertThat(votes).containsExactly(Triple(VOMenuType.HEROES, Vote.REDO, "быстрее"))
        compose.onNodeWithTag("redo").assertDoesNotExist()
        // one more time, without words
        vote(VOMenuType.GAMES, "Переделать").performClick()
        vote(VOMenuType.GAMES, "Отправить").performScrollTo().performClick()
        assertThat(votes.last()).isEqualTo(Triple(VOMenuType.GAMES, Vote.REDO, ""))
    }

    @Test
    fun `a changed mind closes the field and takes its words away`() {
        show()
        vote(VOMenuType.HEROES, "Переделать").performClick()
        compose.onNodeWithTag("redo").performTextInput("x")
        vote(VOMenuType.HEROES, "Оставить").performClick()
        compose.onNodeWithTag("redo").assertDoesNotExist()
        assertThat(votes).containsExactly(Triple(VOMenuType.HEROES, Vote.KEEP, ""))
        vote(VOMenuType.GAMES, "Переделать").performClick()
        vote(VOMenuType.GAMES, "Отправить").performScrollTo().performClick()
        assertThat(votes.last().third).isEmpty()
    }

    @Test
    fun `every section keeps its own words`() {
        show()
        vote(VOMenuType.HEROES, "Переделать").performClick()
        compose.onNodeWithTag("redo").performTextInput("быстрее")
        vote(VOMenuType.GAMES, "Переделать").performScrollTo().performClick()
        vote(VOMenuType.HEROES, "Отправить").performScrollTo().performClick()
        assertThat(votes).containsExactly(Triple(VOMenuType.HEROES, Vote.REDO, "быстрее"))
        vote(VOMenuType.GAMES, "Отправить").assertExists()
    }

    @Test
    fun `a turn leaves the cursor where it was`() {
        show()
        vote(VOMenuType.HEROES, "Переделать").performClick()
        vote(VOMenuType.GAMES, "Переделать").performScrollTo().performClick()
        compose.onNodeWithTag("idea").performScrollTo().performTextInput("тише")
        compose.onNodeWithTag("idea").assertIsFocused()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("idea").assertIsFocused()
    }

    @Test
    @Config(qualifiers = "en-w360dp-h740dp")
    fun `the title is whole in English`() {
        show()
        val layouts = mutableListOf<TextLayoutResult>()
        val title = ApplicationProvider.getApplicationContext<Context>().getString(R.string.survey_title)
        compose.onNodeWithText(title).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertThat(layouts.single().getLineEnd(0, visibleEnd = true)).isEqualTo(title.length)
    }

    @Test
    fun `who leaves without sending has voted, the words stay unsent`() {
        show()
        vote(VOMenuType.HEROES, "Переделать").performClick()
        compose.onNodeWithTag("redo").performTextInput("не то")
        compose.onNodeWithContentDescription("Назад").performScrollTo().performClick()
        assertThat(votes).containsExactly(Triple(VOMenuType.HEROES, Vote.REDO, ""))
        assertThat(isLeft).isTrue()
    }

    @Test
    fun `the rows under a vote stay where they are`() {
        show()
        val before = compose.onNodeWithText("ИГРЫ").getUnclippedBoundsInRoot().top
        vote(VOMenuType.HEROES, "Убрать").performClick()
        assertThat(compose.onNodeWithText("ИГРЫ").getUnclippedBoundsInRoot().top).isEqualTo(before)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h740dp", fontScale = 1.5f)
    fun `the words are whole with a large font`() {
        show()
        Vote.entries.forEach { answer ->
            val layouts = mutableListOf<TextLayoutResult>()
            val title = ApplicationProvider.getApplicationContext<Context>().getString(answer.title)
            compose.onNode(hasText(title) and hasAnyAncestor(hasTestTag(VOMenuType.HEROES.name)), useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertThat(layouts.single().getLineEnd(0, visibleEnd = true)).isEqualTo(title.length)
            assertThat(layouts.single().hasVisualOverflow).isFalse()
        }
    }

    @Test
    fun `an idea is sent once and thanked for`() {
        state = state.copy(sections = state.sections.map { it.copy(vote = null) })
        show()
        compose.onNodeWithText("Спасибо!").assertDoesNotExist()
        compose.onNodeWithTag("idea").performScrollTo().performTextInput("больше игр")
        compose.onNodeWithTag("send idea").performScrollTo().performClick()
        assertThat(ideas).containsExactly("больше игр")
        compose.onNodeWithText("Спасибо!").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("send idea").assertDoesNotExist()
    }

    @Test
    fun `a closed survey has nothing to press`() {
        state = state.copy(isClosed = true)
        show()
        compose.onNodeWithText("Опрос сейчас закрыт.").assertIsDisplayed()
        compose.onNodeWithText("Герои").assertDoesNotExist()
        compose.onNodeWithTag("idea").assertDoesNotExist()
    }
}
