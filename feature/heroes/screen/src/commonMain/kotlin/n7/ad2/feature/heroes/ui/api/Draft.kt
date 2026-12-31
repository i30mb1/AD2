package n7.ad2.feature.heroes.ui.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import n7.ad2.feature.heroes.ui.internal.domain.usecase.FilterHeroesUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.GetVOHeroesListUseCase
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.feature.heroes.ui.internal.draft.DraftActions
import n7.ad2.feature.heroes.ui.internal.draft.DraftScreen
import n7.ad2.feature.heroes.ui.internal.draft.DraftViewModel
import n7.ad2.heroes.domain.usecase.GetCounterpicksUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase

/** Whom to pick against the enemies the player has marked. */
@Composable
fun DraftPage(viewModel: DraftViewModel, onBack: () -> Unit, onHero: (name: String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val choice by viewModel.choice.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnHero by rememberUpdatedState(onHero)
    val actions = remember(viewModel) {
        DraftActions({ currentOnBack() }, viewModel::search, viewModel::add, viewModel::remove, viewModel::reset, viewModel::pickRole, { currentOnHero(it) })
    }
    DraftScreen(state, choice, query, actions)
}

fun draftViewModel(getHeroes: GetHeroesUseCase, getCounterpicks: GetCounterpicksUseCase, io: CoroutineDispatcher, log: (text: String) -> Unit) =
    DraftViewModel(GetVOHeroesListUseCase(getHeroes, io, log), FilterHeroesUseCase(io), getCounterpicks, enemies)

/** One for the whole app: the page is opened from the list of the heroes and from "My match". */
private val enemies = MutableStateFlow(emptyList<VOHero.Body>())
