package n7.ad2.games.api

import kotlinx.coroutines.CoroutineDispatcher
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.data.Assets
import n7.ad2.games.internal.data.Settings
import n7.ad2.games.internal.games.guess.GetGuessHeroUseCase
import n7.ad2.games.internal.games.guess.GuessStore
import n7.ad2.games.internal.games.guess.GuessViewModel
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
import n7.ad2.games.internal.party.HiddenPlayer
import n7.ad2.games.internal.party.Party
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.room.GameMode
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase

/**
 * Makes the view model of every screen of the games. What it is made from is different on Android and the iPhone.
 *
 * @param network the play over the network, asked for only by the list of the games; null - only solo
 */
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
    private val network: (() -> PartyNetwork)?,
) {

    /** The games are played over the network too: for [Show] */
    val isOnline: Boolean get() = network != null

    fun games() = GamesViewModel(
        leaderboardRepository,
        localPlayerProvider,
        dailyStore(),
        guessStore(),
        progressStore(),
        createParty = network?.let { createNetwork ->
            { me, scope ->
                val network = createNetwork()
                Party(me, scope, io, network, leaderboardSync).also { party -> network.background?.let { HiddenPlayer(party, it, scope) } }
            }
        },
    )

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

    fun guess() = GuessViewModel(
        getHeroes = getHeroes,
        getGuessHero = GetGuessHeroUseCase(getHeroDescription),
        store = guessStore(),
        leaderboardSync = leaderboardSync,
        leaderboardRepository = leaderboardRepository,
        progressStore = progressStore(),
        localPlayerProvider = localPlayerProvider,
    )

    private fun dailyStore() = DailyStore(settings(DailyStore.FILE))

    private fun guessStore() = GuessStore(settings(GuessStore.FILE))

    private fun progressStore() = ProgressStore(settings(ProgressStore.FILE))
}
