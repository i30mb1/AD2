package n7.ad2.sections.internal

import android.content.Context
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.api.gamesFactory
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.core.ui.performance.ResourceUsage
import n7.ad2.core.ui.performance.ResourceUsage.Status.GOOD
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.api.ResponseFiles
import n7.ad2.hero.page.api.ResponsesPhone
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.sections.api.DeviceUsage
import n7.ad2.sections.api.SectionsPhone
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.streams.api.StreamsRequest
import n7.ad2.streams.api.VideoSize

/** A phone with the real files of the app. */
internal class PhoneFake(override var section: String? = null, override val language: String = "en", private val answer: (url: String) -> String = { throw IOException("no internet") }) : SectionsPhone {

    override val io = Dispatchers.Unconfined
    override val version = "1.0"
    override var newsSeenAt: Long? = null
    override var isMatchOpened = false
    override val usage: Flow<DeviceUsage> = flowOf(DeviceUsage(ResourceUsage(cpu = ResourceUsage.Info(12, GOOD), ram = ResourceUsage.Info(240, GOOD), fps = ResourceUsage.Info(60, GOOD)), isJank = false))
    val played = mutableListOf<String>()

    /** The address and the name of the browser the page was asked for with. */
    val loaded = mutableListOf<Pair<String, String?>>()

    /** "open", "release" of the players of the streams. */
    val players = mutableListOf<String>()

    /** The same places iosApp/copy-files.sh takes them from. */
    private fun file(path: String): File {
        val folder = when (path) {
            "items/shop.json" -> "../items/domain/data/src/iosMain/resources"
            "matchups.json", "pairs.json" -> "../heroes/domain/impl/src/main/assets"
            else -> "../../core/database/src/main/assets"
        }
        return File(folder, path)
    }

    override fun read(path: String): String = file(path).readText()
    override fun has(path: String): Boolean = file(path).exists()
    override val cacheFolder: String = createTempDirectory().toString()
    override suspend fun load(url: String, userAgent: String?): String {
        loaded += url to userAgent
        return answer(url)
    }

    override fun play(url: String, onEnd: () -> Unit) {
        played += url
    }

    override fun stop() = Unit
    override fun share(text: String) = Unit
    override fun log(text: String) = println(text)

    override val responseFiles = object : ResponseFiles {
        override fun saved(heroName: String): List<String> = emptyList()
        override suspend fun save(response: HeroResponse): String? = null
    }

    override val responsesPhone = object : ResponsesPhone {
        override fun play(address: String, onEnd: (error: Throwable?) -> Unit) {
            played += address
        }

        override fun stop() = Unit
        override fun progress() = 0f
        override fun showError(error: Throwable) = throw error
    }

    override val streams = object : StreamsPhone {
        // the messages that fly over the video are never still
        override var chatMode: String? = "OFF"
        override suspend fun load(request: StreamsRequest): String = answer(request.url)
        override fun talk(url: String, hello: List<String>, answer: (text: String) -> List<String>): Flow<String> = emptyFlow()
    }

    override fun streamPlayer() = object : StreamPlayer {
        override val sizes = emptyList<VideoSize>()

        @Composable
        override fun Video(modifier: Modifier) = Text("the video", modifier)

        override fun open(url: String) {
            players += "open"
        }

        override fun pick(size: VideoSize?) = Unit
        override fun play() = Unit
        override fun pause() = Unit

        override fun release() {
            players += "release"
        }
    }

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
