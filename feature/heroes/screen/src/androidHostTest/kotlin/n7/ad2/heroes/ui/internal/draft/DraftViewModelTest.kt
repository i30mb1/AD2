package n7.ad2.heroes.ui.internal.draft

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import n7.ad2.feature.heroes.ui.internal.domain.usecase.FilterHeroesUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.GetVOHeroesListUseCase
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.feature.heroes.ui.internal.draft.DraftViewModel
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.domain.model.Counterpicks
import n7.ad2.heroes.domain.model.Role
import n7.ad2.heroes.domain.usecase.GetCounterpicksUseCase
import n7.ad2.heroes.ui.internal.GetHeroesUseCaseFake
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class DraftViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val marked = MutableStateFlow(emptyList<VOHero.Body>())
    private var advised = listOf(pick("Lion", Role.SUPPORT, Role.DISABLER), pick("Sven", Role.CARRY), pick("Lich", Role.SUPPORT))
    private val viewModel by lazy { viewModel() }

    private fun pick(name: String, vararg roles: Role) = Counterpick(name, "", roles.toSet(), strong = listOf("Axe"), weak = emptyList())
    private fun hero(name: String) = VOHero.Body(name, "", viewedByUser = false)

    private fun viewModel() = DraftViewModel(
        getVOHeroesList = GetVOHeroesListUseCase(GetHeroesUseCaseFake(), dispatcher, log = {}),
        filterHeroes = FilterHeroesUseCase(dispatcher),
        getCounterpicks = object : GetCounterpicksUseCase {
            override suspend fun invoke(enemies: List<String>) = Counterpicks("2026-12-31", advised)
        },
        enemies = marked,
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun choice() = viewModel.choice.value.flatMap { it.heroes }.map { it.name }
    private fun picks() = viewModel.state.value.advice?.picks?.map { it.heroName }

    @Test
    fun `nobody is advised until the first enemy`() {
        assertThat(viewModel.state.value.advice).isNull()

        viewModel.add(hero("Axe"))

        assertThat(viewModel.state.value.enemies.map { it.name }).containsExactly("Axe")
        assertThat(picks()).containsExactly("Lion", "Sven", "Lich").inOrder()
    }

    @Test
    fun `an enemy is marked once, the sixth one has no place`() {
        listOf("Axe", "Axe", "Lina", "Zeus", "Bane", "Doom", "Io").forEach { viewModel.add(hero(it)) }

        assertThat(marked.value.map { it.name }).containsExactly("Axe", "Lina", "Zeus", "Bane", "Doom").inOrder()
    }

    @Test
    fun `an enemy is taken back, or all of them at once`() {
        listOf("Axe", "Lina", "Zeus").forEach { viewModel.add(hero(it)) }

        viewModel.remove(hero("Lina"))
        assertThat(viewModel.state.value.enemies.map { it.name }).containsExactly("Axe", "Zeus").inOrder()

        viewModel.reset()
        assertThat(viewModel.state.value).isEqualTo(DraftViewModel.State(emptyList()))
    }

    /** The page is closed and opened again while the heroes are being picked. */
    @Test
    fun `the enemies wait for the next page`() {
        viewModel.add(hero("Axe"))

        assertThat(viewModel().state.value.enemies.map { it.name }).containsExactly("Axe")
    }

    @Test
    fun `a role leaves its heroes, only the roles that are there are offered`() {
        viewModel.add(hero("Axe"))
        assertThat(viewModel.state.value.advice?.roles).containsExactly(Role.CARRY, Role.SUPPORT, Role.DISABLER).inOrder()

        viewModel.pickRole(Role.SUPPORT)
        assertThat(picks()).containsExactly("Lion", "Lich").inOrder()
        assertThat(viewModel.state.value.advice?.role).isEqualTo(Role.SUPPORT)

        // the picked role stays to be seen and switched off
        advised = listOf(pick("Sven", Role.CARRY))
        viewModel.add(hero("Lina"))
        assertThat(picks()).isEmpty()
        assertThat(viewModel.state.value.advice?.roles).containsExactly(Role.CARRY, Role.SUPPORT).inOrder()

        viewModel.pickRole(null)
        assertThat(picks()).containsExactly("Sven")
    }

    @Test
    fun `only the best are shown`() {
        advised = List(60) { pick("Hero $it") }
        viewModel.add(hero("Axe"))

        assertThat(picks()).hasSize(20)
        assertThat(picks()?.first()).isEqualTo("Hero 0")
    }

    @Test
    fun `the marked ones are not in the choice, the rest are searched by letters alone`() {
        assertThat(choice()).containsExactly("Axe", "Anti-Mage", "Crystal Maiden")

        viewModel.add(hero("Axe").copy(viewedByUser = false))
        assertThat(choice()).containsExactly("Anti-Mage", "Crystal Maiden")

        viewModel.search("antima")
        assertThat(choice()).containsExactly("Anti-Mage")
    }

    @Test
    fun `the next search begins anew`() {
        viewModel.search("axe")
        assertThat(viewModel.query.value).isEqualTo("axe")

        viewModel.add(hero("Axe"))

        assertThat(viewModel.query.value).isEmpty()
    }
}
