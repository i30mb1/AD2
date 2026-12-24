package n7.ad2.games.api

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.data.Assets
import n7.ad2.games.internal.data.Settings
import n7.ad2.games.internal.games.invoker.InvokerViewModel
import n7.ad2.games.internal.games.mid.GetMidHeroesUseCase
import n7.ad2.games.internal.games.mid.MidViewModel
import n7.ad2.games.internal.games.show.DailyStore
import n7.ad2.games.internal.games.show.ItemRecipes
import n7.ad2.games.internal.games.show.ShowQuestions
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.games.show.VoicePlayer
import n7.ad2.games.internal.games.xo.XoStore
import n7.ad2.games.internal.games.xo.XoViewModel
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase

/** Makes the view model of every screen of the games. What it is made from is different on Android and the iPhone. */
class GamesFactory internal constructor(
    private val assets: Assets,
    private val settings: (file: String) -> Settings,
    private val createVoice: () -> VoicePlayer,
    private val language: () -> String,
    private val io: CoroutineDispatcher,
    private val getHeroes: GetHeroesUseCase,
    private val getHeroByName: GetHeroByNameUseCase,
    private val getHeroDescription: GetHeroDescriptionUseCase,
    private val leaderboardRepository: LeaderboardRepository,
    private val leaderboardSync: LeaderboardSync,
    private val localPlayerProvider: LocalPlayerProvider,
) {

    /** @param createParty the play over the network, null - only solo */
    fun games(createParty: ((me: Player, scope: CoroutineScope) -> GamesParty)? = null) =
        GamesViewModel(leaderboardRepository, localPlayerProvider, dailyStore(), progressStore(), createParty)

    fun xo(mode: GameMode) = XoViewModel(mode, leaderboardSync, leaderboardRepository, XoStore(settings(XoStore.FILE)), progressStore(), localPlayerProvider)

    fun invoker(mode: GameMode) = InvokerViewModel(mode, leaderboardSync, leaderboardRepository, progressStore(), localPlayerProvider)

    fun mid(mode: GameMode) =
        MidViewModel(mode, GetMidHeroesUseCase(getHeroByName, getHeroDescription, io), leaderboardSync, leaderboardRepository, progressStore(), localPlayerProvider)

    /** @param daily the challenge of the day */
    fun show(mode: GameMode, daily: Boolean) = ShowViewModel(
        mode = mode,
        daily = daily,
        questions = ShowQuestions(assets, getHeroes, getHeroDescription, ItemRecipes(assets, language), io),
        dailyStore = dailyStore(),
        leaderboardSync = leaderboardSync,
        leaderboardRepository = leaderboardRepository,
        progressStore = progressStore(),
        voice = createVoice(),
        localPlayerProvider = localPlayerProvider,
    )

    private fun dailyStore() = DailyStore(settings(DailyStore.FILE))

    private fun progressStore() = ProgressStore(settings(ProgressStore.FILE))
}
