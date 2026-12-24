package n7.ad2.feature.heroes.ui.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import n7.ad2.heroes.domain.usecase.UpdateStateViewedForHeroUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.FilterHeroesUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.GetVOHeroesListUseCase
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero

@OptIn(ExperimentalCoroutinesApi::class)
class HeroesViewModel internal constructor(
    private val getVOHeroesListUseCase: GetVOHeroesListUseCase,
    private val filterHeroesUseCase: FilterHeroesUseCase,
    private val updateStateViewedForHeroUseCase: UpdateStateViewedForHeroUseCase,
) : ViewModel() {

    private val refreshTrigger = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
    private val filterQuery = MutableStateFlow("")
    internal val query: StateFlow<String> = filterQuery.asStateFlow()

    internal val heroes: StateFlow<List<VOHero>> = refreshTrigger
        .flatMapLatest { getVOHeroesListUseCase() }
        .combine(filterQuery) { heroes, query -> Pair(heroes, query) }
        .mapLatest { (heroes, query) ->
            filterHeroesUseCase(heroes, query)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Until there is something to show. */
    suspend fun awaitHeroes() {
        heroes.first { it.isNotEmpty() }
    }

    internal fun refresh() = viewModelScope.launch {
        refreshTrigger.emit(Unit)
    }

    internal fun filterHeroes(filter: String) {
        filterQuery.value = filter
    }

    internal fun updateViewedByUserFieldForHero(name: String) = viewModelScope.launch {
        updateStateViewedForHeroUseCase(name)
    }
}
