package n7.ad2.games.api

import android.content.Context
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import n7.ad2.games.internal.data.ContextAssets
import n7.ad2.games.internal.data.PreferencesSettings
import n7.ad2.games.internal.games.show.MediaVoicePlayer
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase

/** @param network the play over the network, null - only solo */
fun gamesFactory(
    context: Context,
    io: CoroutineDispatcher,
    getHeroes: GetHeroesUseCase,
    getHeroByName: GetHeroByNameUseCase,
    getHeroDescription: GetHeroDescriptionUseCase,
    leaderboardRepository: LeaderboardRepository,
    leaderboardSync: LeaderboardSync,
    localPlayerProvider: LocalPlayerProvider,
    network: (() -> PartyNetwork)? = null,
): GamesFactory {
    val app = context.applicationContext
    return GamesFactory(
        assets = ContextAssets(app),
        settings = { file -> PreferencesSettings(app.getSharedPreferences(file, Context.MODE_PRIVATE)) },
        createVoice = ::MediaVoicePlayer,
        language = { if (Locale.getDefault().language == "ru") "ru" else "en" },
        io = io,
        getHeroes = getHeroes,
        getHeroByName = getHeroByName,
        getHeroDescription = getHeroDescription,
        leaderboardRepository = leaderboardRepository,
        leaderboardSync = leaderboardSync,
        localPlayerProvider = localPlayerProvider,
        network = network,
    )
}
