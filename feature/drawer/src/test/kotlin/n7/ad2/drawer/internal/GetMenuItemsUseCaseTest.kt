package n7.ad2.drawer.internal

import LoggerFake
import PreferenceFake
import ResourcesFake
import com.google.common.truth.Truth
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import n7.ad2.coroutines.CoroutineTestRule
import n7.ad2.drawer.internal.data.remote.model.Menu
import n7.ad2.drawer.internal.data.remote.model.VOMenuType
import n7.ad2.drawer.internal.domain.usecase.GetMenuItemsUseCase
import n7.ad2.feature.drawer.R
import org.junit.Rule
import org.junit.Test

internal class GetMenuItemsUseCaseTest {

    @get:Rule val coroutineRule = CoroutineTestRule(StandardTestDispatcher())

    private val settingsApi = SettingsApiFake()
    private val source = MenuInfoSourceFake()
    private val useCase = GetMenuItemsUseCase(ResourcesFake(), PreferenceFake(), settingsApi, source, LoggerFake(), coroutineRule.dispatchers)

    @Test
    fun `every section has its own subtitle`() = runTest {
        settingsApi.isError = true
        val subtitles = useCase().single().associate { it.type to it.subtitle }
        Truth.assertThat(subtitles).containsExactly(
            VOMenuType.COMPANION, R.string.companion_subtitle,
            VOMenuType.HEROES, R.string.heroes_subtitle,
            VOMenuType.ITEMS, R.string.items_subtitle,
            VOMenuType.NEWS, R.string.news_subtitle,
            VOMenuType.TOURNAMENTS, R.string.tournaments_subtitle,
            VOMenuType.STREAMS, R.string.streams_subtitle,
            VOMenuType.GAMES, R.string.games_subtitle,
        )
    }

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
    fun `disabled section says it is disabled`() = runTest {
        val news = useCase().single().first { it.type == VOMenuType.NEWS }
        Truth.assertThat(news.isEnable).isFalse()
        Truth.assertThat(news.subtitle).isEqualTo(R.string.menu_disabled)
    }
}
