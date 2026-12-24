package n7.ad2.companion.internal.data

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.internal.PlayedMatch
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM

/** The played matches, newest first, in one small file on this phone. */
internal class MatchStore(private val file: Path) {

    private val files = FileSystem.SYSTEM
    private val lock = SynchronizedObject()
    private val json = Json { ignoreUnknownKeys = true }

    fun read(): List<PlayedMatch> = synchronized(lock) {
        try {
            if (files.exists(file)) json.decodeFromString(files.read(file) { readUtf8() }) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    /** Adds the match or replaces what was known about it. The story stays only when the match was over already: otherwise it has gone on. */
    fun save(match: PlayedMatch): List<PlayedMatch> = synchronized(lock) {
        val (same, others) = read().partition { it.summary.matchId == match.summary.matchId }
        val story = match.story ?: same.firstOrNull { it.summary.isFinished }?.story
        write((others + match.copy(story = story)).sortedByDescending { it.playedAt })
    }

    /** The match may have gone on while its recording was read: only the story is new. */
    fun addStory(matchId: String, story: MatchStory): List<PlayedMatch> = synchronized(lock) {
        write(read().map { if (it.summary.matchId == matchId) it.copy(story = story) else it })
    }

    /** Writes next to the file first, so a killed process leaves the old list. */
    private fun write(matches: List<PlayedMatch>): List<PlayedMatch> {
        val folder = checkNotNull(file.parent)
        val draft = folder / "${file.name}.new"
        try {
            files.createDirectories(folder)
            files.write(draft) { writeUtf8(json.encodeToString(matches)) }
            files.atomicMove(draft, file)
        } catch (_: IOException) {
            // no space left: the list is right until the app is closed
        }
        return matches
    }
}
