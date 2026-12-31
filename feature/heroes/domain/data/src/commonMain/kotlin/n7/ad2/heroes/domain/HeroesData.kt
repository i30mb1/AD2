package n7.ad2.heroes.domain

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import n7.ad2.heroes.domain.internal.data.heroArtUrl
import n7.ad2.heroes.domain.internal.data.heroNamesByKey
import n7.ad2.heroes.domain.internal.data.parseHeroList
import n7.ad2.heroes.domain.internal.usecase.GetCounterpicksUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetGuideForHeroUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroByNameUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroDescriptionUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetMatchupsUseCaseImpl
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.usecase.GetCounterpicksUseCase
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase

/**
 * @param readAsset the text of a file that comes with the app, by its path in the assets
 * @param language of the texts, "ru" or "en"
 */
class HeroesData(
    private val readAsset: (path: String) -> String,
    httpGet: suspend (url: String) -> String,
    language: () -> String,
    private val io: CoroutineDispatcher,
    log: (text: String) -> Unit,
) {
    val getHeroByName: GetHeroByNameUseCase = GetHeroByNameUseCaseImpl()
    val getDescription: GetHeroDescriptionUseCase = GetHeroDescriptionUseCaseImpl(readAsset, language, io)
    val getMatchups: GetMatchupsUseCase = GetMatchupsUseCaseImpl(readAsset, io)
    val getCounterpicks: GetCounterpicksUseCase = GetCounterpicksUseCaseImpl(readAsset, io)
    val getGuide: GetGuideForHeroUseCase = GetGuideForHeroUseCaseImpl(httpGet, io, log) { heroNamesByKey(parseHeroList(readHeroList())) }

    /** The heroes right from the list of the app. Android keeps them in a database that remembers the opened ones. */
    val getListedHeroes: GetHeroesUseCase = object : GetHeroesUseCase {
        override fun invoke(): Flow<List<Hero>> = flow {
            emit(parseHeroList(readHeroList()).map { Hero(it.name, heroArtUrl(it.name), viewedByUser = false, mainAttr = it.attribute) })
        }.flowOn(io)
    }

    fun readHeroList(): String = readAsset("heroes/list.json")
}
