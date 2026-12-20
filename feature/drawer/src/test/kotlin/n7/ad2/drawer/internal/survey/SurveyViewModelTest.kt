package n7.ad2.drawer.internal.survey

import LoggerFake
import PreferenceFake
import ResourcesFake
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import n7.ad2.coroutines.CoroutineTestRule
import n7.ad2.drawer.internal.MenuInfoSourceFake
import n7.ad2.drawer.internal.SettingsApiFake
import n7.ad2.drawer.internal.data.remote.model.Menu
import n7.ad2.drawer.internal.data.remote.model.VOMenuType
import n7.ad2.drawer.internal.domain.usecase.GetMenuItemsUseCase
import n7.ad2.drawer.internal.survey.SurveyForm.Reply
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class SurveyViewModelTest {

    @get:Rule val coroutineRule = CoroutineTestRule(StandardTestDispatcher())

    private val store = SurveyStoreFake()
    private val form = SurveyFormFake()
    private val settingsApi = SettingsApiFake()

    private fun viewModel() = SurveyViewModel(
        GetMenuItemsUseCase(ResourcesFake(), PreferenceFake(), settingsApi, MenuInfoSourceFake(), LoggerFake(), coroutineRule.dispatchers),
        Survey(store, form, SurveyPhone("1", isRobot = false)),
        coroutineRule.dispatchers,
    )

    @Test
    fun `sections that are in the menu and work, with the votes of before`() = runTest {
        store.votes = mapOf("Герои" to Vote.KEEP)
        settingsApi.menu = listOf(Menu(VOMenuType.HEROES), Menu(VOMenuType.NEWS, isEnable = false), Menu(VOMenuType.UNKNOWN), Menu(VOMenuType.GAMES))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertThat(viewModel.state.value.sections.map { it.type to it.vote })
            .containsExactly(VOMenuType.COMPANION to null, VOMenuType.HEROES to Vote.KEEP, VOMenuType.GAMES to null).inOrder()
        assertThat(viewModel.state.value.isClosed).isFalse()
    }

    @Test
    fun `a vote is seen at once and leaves a little later with the last mind`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onVote(VOMenuType.HEROES, Vote.REMOVE)
        assertThat(viewModel.state.value.sections.first { it.type == VOMenuType.HEROES }.vote).isEqualTo(Vote.REMOVE)
        advanceTimeBy(1_000)
        viewModel.onVote(VOMenuType.HEROES, Vote.REDO, "быстрее")
        viewModel.onIdea("тише")
        advanceTimeBy(2_000)
        assertThat(form.taken).isEmpty()
        assertThat(store.queue).hasSize(2)
        advanceUntilIdle()
        assertThat(form.taken.map { Triple(it.section, it.vote, it.text) }).containsExactly(Triple("Герои", Vote.REDO, "быстрее"), Triple(Survey.IDEA, null, "тише")).inOrder()
    }

    @Test
    fun `the closed survey says so`() = runTest {
        form.reply = Reply.CLOSED
        val viewModel = viewModel()
        advanceUntilIdle()
        assertThat(viewModel.state.value.isClosed).isTrue()
    }
}
