package n7.ad2.feature.heroes.ui.internal.draft

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import n7.ad2.feature.heroes.ui.internal.HeroGroup
import n7.ad2.feature.heroes.ui.internal.domain.usecase.FilterHeroesUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.GetVOHeroesListUseCase
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.feature.heroes.ui.internal.heroGroups
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.domain.model.Counterpicks
import n7.ad2.heroes.domain.model.Role
import n7.ad2.heroes.domain.usecase.GetCounterpicksUseCase

/** @param enemies live longer than the page: it is closed and opened again while the heroes are being picked */
@OptIn(ExperimentalCoroutinesApi::class)
class DraftViewModel internal constructor(
    getVOHeroesList: GetVOHeroesListUseCase,
    filterHeroes: FilterHeroesUseCase,
    getCounterpicks: GetCounterpicksUseCase,
    private val enemies: MutableStateFlow<List<VOHero.Body>>,
) : ViewModel() {

    /** @property advice null until there is an enemy */
    internal data class State(val enemies: List<VOHero.Body>, val advice: Advice? = null)

    /**
     * @property day when the numbers were collected
     * @property roles of all the advised heroes, [role] is the picked one, null shows every hero
     */
    internal data class Advice(val day: String, val picks: List<Counterpick>, val roles: List<Role> = emptyList(), val role: Role? = null)

    private val role = MutableStateFlow<Role?>(null)
    private val mutableQuery = MutableStateFlow("")

    internal val state: StateFlow<State> = enemies
        .mapLatest { enemies -> enemies to if (enemies.isEmpty()) null else getCounterpicks(enemies.map { it.name }) }
        .combine(role) { (enemies, counterpicks), role -> State(enemies, counterpicks?.advice(role)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, State(enemies.value))

    internal val query: StateFlow<String> = mutableQuery.asStateFlow()

    /** The heroes the next enemy is chosen from. */
    internal val choice: StateFlow<List<HeroGroup>> = combine(getVOHeroesList(), mutableQuery, enemies) { heroes, query, enemies ->
        val marked = enemies.map { it.name }
        heroGroups(filterHeroes(heroes, query).filterNot { it is VOHero.Body && it.name in marked })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    internal fun search(text: String) {
        mutableQuery.value = text
    }

    internal fun add(enemy: VOHero.Body) {
        search("")
        enemies.update { marked -> if (marked.size == TEAM || marked.any { it.name == enemy.name }) marked else marked + enemy }
    }

    internal fun remove(enemy: VOHero.Body) = enemies.update { marked -> marked.filterNot { it.name == enemy.name } }

    internal fun reset() {
        enemies.value = emptyList()
    }

    internal fun pickRole(role: Role?) {
        this.role.value = role
    }
}

private fun Counterpicks.advice(role: Role?) = DraftViewModel.Advice(
    day = day,
    picks = heroes.filter { role == null || role in it.roles }.take(SHOWN),
    // the picked one stays to be switched off
    roles = Role.entries.filter { it == role || heroes.any { hero -> it in hero.roles } },
    role = role,
)

internal const val TEAM = 5

/** Further down the advantage is small, and nobody reads so much between two picks. */
private const val SHOWN = 20
