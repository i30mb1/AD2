package n7.ad2.hero.page.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import n7.ad2.hero.page.internal.guides.GuideState
import n7.ad2.hero.page.internal.guides.domain.adapter.toVOGuide
import n7.ad2.hero.page.internal.info.InfoState
import n7.ad2.hero.page.internal.info.domain.vo.toVOHeroInfo
import n7.ad2.hero.page.internal.matchups.toVOMatchups
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase

/**
 * Everything the page shows about one hero. The texts come with the app, the guide comes from the internet later or never.
 *
 * @param changedIn the newest patch when it has touched the hero, null when it has not. It may never come
 */
class HeroPageViewModel(
    heroName: String,
    getDescription: GetHeroDescriptionUseCase,
    getGuide: GetGuideForHeroUseCase,
    getMatchups: GetMatchupsUseCase,
    changedIn: Flow<String?>,
    io: CoroutineDispatcher,
) : ViewModel() {

    private val _info = MutableStateFlow<InfoState>(InfoState.Loading)
    internal val info: StateFlow<InfoState> = _info.asStateFlow()

    private val _guide = MutableStateFlow<GuideState>(GuideState.Loading)
    internal val guide: StateFlow<GuideState> = _guide.asStateFlow()

    init {
        val matchups = viewModelScope.async(start = CoroutineStart.LAZY) { getMatchups(heroName)?.toVOMatchups() }

        getGuide(heroName)
            .map { guides -> guides.lastOrNull()?.toVOGuide() }
            .distinctUntilChanged()
            .flowOn(io)
            .onEach { guide -> _guide.value = if (guide == null) GuideState.Empty else GuideState.Data(guide, matchups.await()) }
            .catch { error -> _guide.value = GuideState.Error(error) }
            .launchIn(viewModelScope)

        val description = getDescription(heroName).map { it.toVOHeroInfo() }.flowOn(io)
        // the page does not wait for the patch, and without it nothing is broken
        val newest = changedIn.onStart { emit(null) }.catch { }
        combine(description, _guide, newest) { info, guide, patch ->
            // the patches the texts know are already in the list of the changes
            val newerPatch = patch?.takeIf { version -> info.description.changes.none { it.patch == version } }
            InfoState.Data(info, (guide as? GuideState.Data)?.guide, matchups.await(), newerPatch)
        }
            .onEach { _info.value = it }
            .catch { error -> _info.value = InfoState.Error(error) }
            .launchIn(viewModelScope)
    }
}
