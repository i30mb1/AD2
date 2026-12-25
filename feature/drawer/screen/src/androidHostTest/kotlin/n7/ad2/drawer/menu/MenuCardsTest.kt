package n7.ad2.drawer.menu

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import org.junit.Test

internal class MenuCardsTest {

    private val source = MenuInfoSourceFake()
    private val getInfo = GetMenuInfoUseCase(
        getHeroesUseCase = object : GetHeroesUseCase {
            override fun invoke(): Flow<List<Hero>> = flowOf(emptyList())
        },
        getItemsUseCase = object : GetItemsUseCase {
            override fun invoke(): Flow<List<Item>> = flowOf(emptyList())
        },
        getNewsUseCase = object : GetNewsUseCase {
            override suspend fun invoke(page: Int): Flow<List<News>> = flowOf(listOf(News("", "", page, "", 500L, "", "", false)))
        },
        source = source,
        io = Dispatchers.Unconfined,
        log = {},
    )
    private val items = listOf(VOMenu(VOMenuType.COMPANION, isNew = true), VOMenu(VOMenuType.HEROES, isSelected = true), VOMenu(VOMenuType.NEWS), VOMenu(VOMenuType.TOURNAMENTS))
    private val cards = MenuCards(CoroutineScope(Dispatchers.Unconfined), getInfo, source, items).also { it.load() }

    private fun card(type: VOMenuType) = cards.menu.value.first { it.type == type }

    @Test
    fun `the numbers asked for again are new and the open section stays`() {
        cards.pick(VOMenuType.TOURNAMENTS)
        assertThat(card(VOMenuType.TOURNAMENTS).info).isEqualTo(VOMenuInfo.LiveMatches(2))

        source.liveMatches = 0
        cards.load()

        assertThat(card(VOMenuType.TOURNAMENTS).info).isNull()
        assertThat(cards.menu.value.single { it.isSelected }.type).isEqualTo(VOMenuType.TOURNAMENTS)
    }

    @Test
    fun `the news are read once they are opened`() {
        assertThat(card(VOMenuType.NEWS).info).isEqualTo(VOMenuInfo.News(1))
        cards.pick(VOMenuType.NEWS)
        assertThat(card(VOMenuType.NEWS).info).isNull()
        cards.load()
        assertThat(card(VOMenuType.NEWS).info).isNull()
    }

    @Test
    fun `my match is not new any more and the section under it stays open`() {
        cards.onCompanionOpened()
        assertThat(cards.menu.value.none { it.isNew }).isTrue()
        assertThat(card(VOMenuType.HEROES).isSelected).isTrue()
        assertThat(source.isCompanionOpened).isTrue()
    }
}
