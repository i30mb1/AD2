package n7.ad2.games.api

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import n7.ad2.games.internal.data.BundleAssets
import n7.ad2.games.internal.data.DefaultsSettings
import n7.ad2.games.internal.games.show.AvVoicePlayer
import n7.ad2.games.internal.leaderboard.PhonePlayer
import n7.ad2.games.internal.leaderboard.SettingsRecords
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import platform.Foundation.NSUserDefaults

/**
 * One for the whole app: it holds the records.
 *
 * @param language of the texts, "ru" or "en"
 */
fun gamesFactory(getHeroes: GetHeroesUseCase, getHeroByName: GetHeroByNameUseCase, getHeroDescription: GetHeroDescriptionUseCase, language: () -> String): GamesFactory {
    val records = SettingsRecords(settings("games_leaderboard"))
    return GamesFactory(
        assets = BundleAssets,
        settings = ::settings,
        createVoice = ::AvVoicePlayer,
        language = language,
        io = Dispatchers.IO,
        getHeroes = getHeroes,
        getHeroByName = getHeroByName,
        getHeroDescription = getHeroDescription,
        leaderboardRepository = records,
        leaderboardSync = LeaderboardSync(records, CoroutineScope(SupervisorJob() + Dispatchers.IO)),
        localPlayerProvider = PhonePlayer(settings("games_player")),
    )
}

private fun settings(file: String) = DefaultsSettings(NSUserDefaults(suiteName = file))
