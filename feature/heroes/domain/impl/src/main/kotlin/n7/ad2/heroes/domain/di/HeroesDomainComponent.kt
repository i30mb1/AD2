package n7.ad2.heroes.domain.di

import n7.ad2.heroes.domain.internal.data.HeroesRepositoryImpl
import n7.ad2.heroes.domain.internal.data.heroNamesByKey
import n7.ad2.heroes.domain.internal.data.parseHeroList
import n7.ad2.heroes.domain.internal.data.db.HeroesDatabase
import n7.ad2.heroes.domain.internal.usecase.GetGuideForHeroUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroByNameUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroDescriptionUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroSpellInputStreamUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetHeroesUseCaseImpl
import n7.ad2.heroes.domain.internal.usecase.GetMatchupsUseCaseImpl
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
    private val readHeroList = { dependencies.application.assets.open("heroes/list.json").bufferedReader().use { it.readText() } }
    private val heroesRepository = HeroesRepositoryImpl(database, readHeroList)

    override val getHeroesUseCase = GetHeroesUseCaseImpl(heroesRepository)

    override val getHeroByNameUseCase = GetHeroByNameUseCaseImpl()

    override val getHeroSpellInputStreamUseCase = GetHeroSpellInputStreamUseCaseImpl(dependencies.application)

    override val updateStateViewedForHeroUseCase = UpdateStateViewedForHeroUseCaseImpl(heroesRepository, dependencies.dispatcher)

    override val getGuideForHeroUseCase = GetGuideForHeroUseCaseImpl(dependencies.dispatcher, dependencies.logger) { heroNamesByKey(parseHeroList(readHeroList())) }

    override val getHeroDescriptionUseCase = GetHeroDescriptionUseCaseImpl(dependencies.application, dependencies.appInformation, dependencies.dispatcher)

    override val getMatchupsUseCase = GetMatchupsUseCaseImpl(dependencies.application, dependencies.dispatcher)
}
