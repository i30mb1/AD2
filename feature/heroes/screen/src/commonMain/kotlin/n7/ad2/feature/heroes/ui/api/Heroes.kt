package n7.ad2.feature.heroes.ui.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineDispatcher
import n7.ad2.feature.heroes.ui.internal.HeroesScreen
import n7.ad2.feature.heroes.ui.internal.HeroesViewModel
import n7.ad2.feature.heroes.ui.internal.domain.usecase.FilterHeroesUseCase
import n7.ad2.feature.heroes.ui.internal.domain.usecase.GetVOHeroesListUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.heroes.domain.usecase.UpdateStateViewedForHeroUseCase

/**
 * The whole section of the heroes.
 *
 * @param onDraft whom to pick against the enemies of a match
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun Heroes(viewModel: HeroesViewModel, onHero: (name: String) -> Unit, onDraft: () -> Unit, openPart: () -> Float = { 1f }) {
    val heroes by viewModel.heroes.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    HeroesScreen(
        heroes = heroes,
        query = query,
        onQueryChange = viewModel::filterHeroes,
        onHeroClick = { hero ->
            onHero(hero.name)
            if (!hero.viewedByUser) viewModel.updateViewedByUserFieldForHero(hero.name)
        },
        onDraft = onDraft,
        openPart = openPart,
    )
}

fun heroesViewModel(getHeroes: GetHeroesUseCase, updateViewed: UpdateStateViewedForHeroUseCase, io: CoroutineDispatcher, log: (text: String) -> Unit) =
    HeroesViewModel(GetVOHeroesListUseCase(getHeroes, io, log), FilterHeroesUseCase(io), updateViewed)
