package n7.ad2.sections.internal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.api.gamesFactory
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.sections.api.SectionsPhone

/** A phone with the real files of the app. */
internal class PhoneFake(override var section: String? = null, override val language: String = "en", private val answer: (url: String) -> String = { throw IOException("no internet") }) : SectionsPhone {

    override val io = Dispatchers.Unconfined
    val played = mutableListOf<String>()

    /** The same places iosApp/copy-files.sh takes them from. */
    private fun file(path: String): File {
        val folder = when (path) {
            "items/shop.json" -> "../items/domain/data/src/iosMain/resources"
            "matchups.json" -> "../heroes/domain/impl/src/main/assets"
            else -> "../../core/database/src/main/assets"
        }
        return File(folder, path)
    }

    override fun read(path: String): String = file(path).readText()
    override fun has(path: String): Boolean = file(path).exists()
    override suspend fun load(url: String): String = answer(url)

    override fun play(url: String, onEnd: () -> Unit) {
        played += url
    }

    override fun stop() = Unit
    override fun share(text: String) = Unit
    override fun log(text: String) = println(text)

    override fun games(getHeroes: GetHeroesUseCase, getHeroByName: GetHeroByNameUseCase, getHeroDescription: GetHeroDescriptionUseCase): GamesFactory = gamesFactory(
        context = ApplicationProvider.getApplicationContext<Context>(),
        io = io,
        getHeroes = getHeroes,
        getHeroByName = getHeroByName,
        getHeroDescription = getHeroDescription,
        leaderboardRepository = NoRecords,
        leaderboardSync = LeaderboardSync(NoRecords, CoroutineScope(io)),
        localPlayerProvider = object : LocalPlayerProvider {
            override fun localPlayer() = Player("1", "iPhone")
        },
    )
}

private object NoRecords : LeaderboardRepository {
    override fun observe(gameId: String, mode: GameMode): Flow<List<Record>> = flowOf(emptyList())
    override suspend fun all(): List<Record> = emptyList()
    override suspend fun submit(record: Record): Boolean = false
    override suspend fun merge(records: List<Record>): List<Record> = emptyList()
}
