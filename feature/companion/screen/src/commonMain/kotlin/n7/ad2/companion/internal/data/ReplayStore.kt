package n7.ad2.companion.internal.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import n7.ad2.companion.engine.MatchReplay
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.buffer
import okio.gzip
import okio.use

/** Who was where in the played matches, a small file for each. They stay when the big recordings are gone. */
internal class ReplayStore(private val directory: Path) {

    private val files = FileSystem.SYSTEM
    private val json = Json { ignoreUnknownKeys = true }

    fun has(matchId: String): Boolean = files.exists(file(matchId))

    fun read(matchId: String): MatchReplay? = try {
        if (has(matchId)) files.source(file(matchId)).gzip().buffer().use { json.decodeFromString<MatchReplay>(it.readUtf8()) } else null
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    /** Writes next to the file first, so a killed process leaves no half of a file. */
    fun save(matchId: String, replay: MatchReplay) {
        val draft = directory / "$matchId.new"
        try {
            files.createDirectories(directory)
            files.sink(draft).gzip().buffer().use { it.writeUtf8(json.encodeToString(replay)) }
            files.atomicMove(draft, file(matchId))
        } catch (_: IOException) {
            // no space left: the match is without its map
        }
    }

    private fun file(matchId: String) = directory / "$matchId.gz"
}
