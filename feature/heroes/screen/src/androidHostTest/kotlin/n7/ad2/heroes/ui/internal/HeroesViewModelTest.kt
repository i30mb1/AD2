package n7.ad2.heroes.ui.internal

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import n7.ad2.feature.heroes.ui.internal.domain.usecase.FilterHeroesUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.GetVOHeroesListUseCase
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.usecase.UpdateStateViewedForHeroUseCase
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class HeroesViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel() = n7.ad2.feature.heroes.ui.internal.HeroesViewModel(
        getVOHeroesListUseCase = GetVOHeroesListUseCase(GetHeroesUseCaseFake(), dispatcher, log = {}),
        filterHeroesUseCase = FilterHeroesUseCase(dispatcher),
        updateStateViewedForHeroUseCase = object : UpdateStateViewedForHeroUseCase {
            override suspend fun invoke(name: String) = Unit
        },
    )

    @Test
    fun `должен вернуть героев при инициализации с пустым фильтром`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        val heroes = heroesViewModel.heroes.value
        assertThat(heroes).isNotEmpty()
    }

    @Test
    fun `должен загрузить список героев с непустым фильтром`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        heroesViewModel.filterHeroes("a")

        val heroes = heroesViewModel.heroes.value
        assertThat(heroes).isNotEmpty()

        val bodyHeroes = heroes.filterIsInstance<VOHero.Body>()
        assertThat(bodyHeroes).hasSize(3)
        assertThat(bodyHeroes.map { it.name }).containsExactly("Anti-Mage", "Axe", "Crystal Maiden")
    }

    @Test
    fun `должен фильтровать героев по имени`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        heroesViewModel.filterHeroes("Axe")

        val filtered = heroesViewModel.heroes.value
        val bodyHeroes = filtered.filterIsInstance<VOHero.Body>()
        assertThat(bodyHeroes).hasSize(1)
        assertThat(bodyHeroes.first().name).isEqualTo("Axe")
    }

    @Test
    fun `должен вернуть всех героев при пустом фильтре`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        heroesViewModel.filterHeroes("")

        val heroes = heroesViewModel.heroes.value
        assertThat(heroes).isNotEmpty()
    }

    @Test
    fun `должен обновить героев при вызове refresh`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        heroesViewModel.filterHeroes("Anti")
        val heroesBefore = heroesViewModel.heroes.value
        assertThat(heroesBefore.filterIsInstance<VOHero.Body>()).hasSize(1)

        heroesViewModel.refresh()

        val heroesAfter = heroesViewModel.heroes.value
        assertThat(heroesAfter.filterIsInstance<VOHero.Body>()).hasSize(1)
    }

    @Test
    fun `должен оставить заголовок атрибута только если в нём нашёлся герой`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        heroesViewModel.filterHeroes("Axe")

        val heroes = heroesViewModel.heroes.value
        assertThat(heroes.first()).isInstanceOf(VOHero.Header::class.java)
        assertThat(heroes.filterIsInstance<VOHero.Header>()).hasSize(1)
    }

    @Test
    fun `должен вернуть пустой список если никто не нашёлся`() = runTest(dispatcher) {
        val heroesViewModel = createViewModel()

        heroesViewModel.filterHeroes("zzz")

        assertThat(heroesViewModel.heroes.value).isEmpty()
    }
}
