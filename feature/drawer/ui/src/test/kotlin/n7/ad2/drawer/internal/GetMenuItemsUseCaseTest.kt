package n7.ad2.drawer.internal

import LoggerFake
import PreferenceFake
import com.google.common.truth.Truth
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import n7.ad2.coroutines.CoroutineTestRule
import n7.ad2.drawer.internal.data.remote.model.Menu
import n7.ad2.drawer.menu.VOMenuType
import n7.ad2.drawer.internal.domain.usecase.GetMenuItemsUseCase
import org.junit.Rule
import org.junit.Test

internal class GetMenuItemsUseCaseTest {

    @get:Rule val coroutineRule = CoroutineTestRule(StandardTestDispatcher())

    private val settingsApi = SettingsApiFake()
    private val source = MenuInfoSourceFake()
    private val useCase = GetMenuItemsUseCase(PreferenceFake(), settingsApi, source, LoggerFake(), coroutineRule.dispatchers)

    @Test
    fun `my match comes first whatever the server sends, and only once`() = runTest {
        settingsApi.menu = listOf(Menu(VOMenuType.HEROES), Menu(VOMenuType.COMPANION, isEnable = false))
        val menu = useCase().single()
        Truth.assertThat(menu.map { it.type }).containsExactly(VOMenuType.COMPANION, VOMenuType.HEROES).inOrder()
        Truth.assertThat(menu.first().isEnable).isTrue()
    }

    @Test
    fun `heroes stay the section the app opens with`() = runTest {
        Truth.assertThat(useCase().single().single { it.isSelected }.type).isEqualTo(VOMenuType.HEROES)
    }

    @Test
    fun `my match is marked new until it was opened`() = runTest {
        Truth.assertThat(useCase().single().single { it.isNew }.type).isEqualTo(VOMenuType.COMPANION)
        source.isCompanionOpened = true
        Truth.assertThat(useCase().single().none { it.isNew }).isTrue()
    }

    @Test
    fun `a section that is turned off or not known to this version can not be opened`() = runTest {
        settingsApi.menu = listOf(Menu(VOMenuType.HEROES), Menu(VOMenuType.NEWS, isEnable = false), Menu(VOMenuType.UNKNOWN))
        Truth.assertThat(useCase().single().filterNot { it.isEnable }.map { it.type }).containsExactly(VOMenuType.NEWS, VOMenuType.UNKNOWN)
    }
}
