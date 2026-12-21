package n7.ad2.companion.internal.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.internal.PlayedMatch

/** The played matches, newest first, in one small file on this phone. */
internal class MatchStore(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun read(): List<PlayedMatch> = try {
        if (file.exists()) json.decodeFromString<List<PlayedMatch>>(file.readText()) else emptyList()
    } catch (_: IOException) {
        emptyList()
    } catch (_: SerializationException) {
        emptyList()
    }

    /** Adds the match or replaces what was known about it. The story stays only when the match was over already: otherwise it has gone on. */
    @Synchronized
    fun save(match: PlayedMatch): List<PlayedMatch> {
        val (same, others) = read().partition { it.summary.matchId == match.summary.matchId }
        val story = match.story ?: same.firstOrNull { it.summary.isFinished }?.story
        return write((others + match.copy(story = story)).sortedByDescending { it.playedAt })
    }

    /** The match may have gone on while its recording was read: only the story is new. */
    @Synchronized
    fun addStory(matchId: String, story: MatchStory): List<PlayedMatch> = write(read().map { if (it.summary.matchId == matchId) it.copy(story = story) else it })

    /** Writes next to the file first, so a killed process leaves the old list. */
    private fun write(matches: List<PlayedMatch>): List<PlayedMatch> {
        val draft = File(file.parentFile, "${file.name}.new")
        try {
            file.parentFile?.mkdirs()
            draft.writeText(json.encodeToString(matches))
            Files.move(draft.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            // no space left: the list is right until the app is closed
        }
        return matches
    }
}
