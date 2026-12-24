package n7.ad2.games.internal.leaderboard

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import n7.ad2.games.internal.data.Settings
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.leaderboard.isBetterThan
import n7.ad2.games.room.GameMode

/** The records of the iPhone in one text: there are few of them. Android keeps them in a database. */
internal class SettingsRecords(private val settings: Settings) : LeaderboardRepository {

    private val lock = Mutex()
    private val records = MutableStateFlow(read())

    override fun observe(gameId: String, mode: GameMode): Flow<List<Record>> = records.map { all ->
        all.filter { it.gameId == gameId && it.mode == mode }.sortedWith(compareByDescending<Record> { it.score }.thenBy { it.achievedAt })
    }

    override suspend fun all(): List<Record> = records.value

    override suspend fun submit(record: Record): Boolean = merge(listOf(record)).isNotEmpty()

    override suspend fun merge(records: List<Record>): List<Record> = lock.withLock {
        val better = records.filter(::keepIfBetter)
        if (better.isNotEmpty()) settings.put(KEY_RECORDS to json.encodeToString(this.records.value))
        better
    }

    private fun keepIfBetter(record: Record): Boolean {
        val all = records.value
        val stored = all.firstOrNull { it.playerId == record.playerId && it.gameId == record.gameId && it.mode == record.mode }
        if (stored != null && !record.isBetterThan(stored)) return false
        records.value = all.filter { it !== stored } + record
        return true
    }

    /** A text that can not be read is as no records */
    private fun read(): List<Record> = try {
        settings.string(KEY_RECORDS)?.let { json.decodeFromString<List<Record>>(it) }.orEmpty()
    } catch (e: IllegalArgumentException) {
        emptyList()
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        const val KEY_RECORDS = "records"
    }
}
