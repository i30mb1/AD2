package n7.ad2.games.internal.di

import android.app.Application
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.api.gamesFactory
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase

@dagger.Module
internal object GamesScreenModule {

    @dagger.Provides
    fun provideGamesFactory(
        application: Application,
        dispatchers: DispatchersProvider,
        getHeroes: GetHeroesUseCase,
        getHeroByName: GetHeroByNameUseCase,
        getHeroDescription: GetHeroDescriptionUseCase,
        leaderboardRepository: LeaderboardRepository,
        leaderboardSync: LeaderboardSync,
        localPlayerProvider: LocalPlayerProvider,
    ): GamesFactory = gamesFactory(
        context = application,
        io = dispatchers.IO,
        getHeroes = getHeroes,
        getHeroByName = getHeroByName,
        getHeroDescription = getHeroDescription,
        leaderboardRepository = leaderboardRepository,
        leaderboardSync = leaderboardSync,
        localPlayerProvider = localPlayerProvider,
    )
}
