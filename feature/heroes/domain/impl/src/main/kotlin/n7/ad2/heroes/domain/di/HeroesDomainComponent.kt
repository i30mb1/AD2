package n7.ad2.heroes.domain.di

import n7.ad2.heroes.domain.HeroesData
import n7.ad2.heroes.domain.httpGet
import n7.ad2.heroes.domain.internal.data.HeroesRepositoryImpl
import n7.ad2.heroes.domain.internal.data.db.HeroesDatabase
import n7.ad2.heroes.domain.internal.usecase.GetHeroSpellInputStreamUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroesUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.UpdateStateViewedForHeroUseCaseImpl
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroSpellInputStreamUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import n7.ad2.heroes.domain.usecase.UpdateStateViewedForHeroUseCase

interface HeroesDomainComponent {

    val getHeroesUseCase: GetHeroesUseCase
    val getHeroByNameUseCase: GetHeroByNameUseCase
    val getHeroSpellInputStreamUseCase: GetHeroSpellInputStreamUseCase
    val updateStateViewedForHeroUseCase: UpdateStateViewedForHeroUseCase
    val getGuideForHeroUseCase: GetGuideForHeroUseCase
    val getHeroDescriptionUseCase: GetHeroDescriptionUseCase
    val getMatchupsUseCase: GetMatchupsUseCase
}

fun HeroesDomainComponent(dependencies: HeroesDomainDependencies): HeroesDomainComponent = object : HeroesDomainComponent {

    private val database = HeroesDatabase.getInstance(dependencies.application)
    private val data = HeroesData(
        readAsset = { path -> dependencies.application.assets.open(path).bufferedReader().use { it.readText() } },
        httpGet = ::httpGet,
        language = { dependencies.appInformation.appLocale.value },
        io = dependencies.dispatcher.IO,
        log = { text -> dependencies.logger.log(text) },
    )
    private val heroesRepository = HeroesRepositoryImpl(database, data::readHeroList)

    override val getHeroesUseCase = GetHeroesUseCaseImpl(heroesRepository)

    override val getHeroByNameUseCase = data.getHeroByName

    override val getHeroSpellInputStreamUseCase = GetHeroSpellInputStreamUseCaseImpl(dependencies.application)

    override val updateStateViewedForHeroUseCase = UpdateStateViewedForHeroUseCaseImpl(heroesRepository, dependencies.dispatcher)

    override val getGuideForHeroUseCase = data.getGuide

    override val getHeroDescriptionUseCase = data.getDescription

    override val getMatchupsUseCase = data.getMatchups
}
