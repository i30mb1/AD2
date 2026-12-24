package n7.ad2.companion.internal.data

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import okio.BufferedSink
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.buffer
import okio.gzip
import okio.use

/**
 * Keeps the packets of the last matches on this phone for the breakdown after the game: a line per packet,
 * "milliseconds TAB json". A match of an hour takes a few megabytes. Every start of the app makes a new file "match-start.gz":
 * a killed process leaves its file without an end, and nothing can be added after that.
 */
internal class MatchRecorder(private val directory: Path) {

    companion object {
        const val KEEP = 10
        const val FLUSH_EVERY = 25
        private val matchNumber = Regex("[0-9a-z]+")
    }

    private val files = FileSystem.SYSTEM
    private val lock = SynchronizedObject()
    private var matchId: String? = null
    private var output: BufferedSink? = null
    private var linesToFlush = 0
    private var isFinished = false

    fun write(matchId: String, at: Long, packet: String): Unit = synchronized(lock) {
        if (isFinished || !matchNumber.matches(matchId)) return
        try {
            if (this.matchId != matchId) open(matchId, at)
            val output = output ?: return
            output.writeUtf8("$at\t$packet\n")
            if (++linesToFlush >= FLUSH_EVERY) {
                output.flush()
                linesToFlush = 0
            }
        } catch (_: IOException) {
            // no space left: the hints matter more than the recording
            output = null
        }
    }

    /** Gives every packet of the match to [onPacket], all its recordings one after another. The one that is being written is read as far as it is on the disk. */
    fun read(matchId: String, onPacket: (at: Long, packet: String) -> Unit) {
        files.listOrNull(directory).orEmpty().filter { it.name.startsWith("$matchId-") }.sortedBy { it.name }.forEach { file ->
            try {
                files.source(file).gzip().buffer().use { input ->
                    while (true) {
                        val line = input.readUtf8Line() ?: break
                        line.substringBefore('\t').toLongOrNull()?.let { at -> onPacket(at, line.substringAfter('\t')) }
                    }
                }
            } catch (_: IOException) {
                // the app was killed: the file has no end, what was there is read already
            }
        }
    }

    fun close() = synchronized(lock) {
        try {
            output?.close()
        } catch (_: IOException) {
            // nothing to do about it
        }
        output = null
        matchId = null
    }

    /** The screen is gone: a packet that is still on its way must not open a new file. */
    fun finish() = synchronized(lock) {
        isFinished = true
        close()
    }

    private fun open(matchId: String, at: Long) {
        close()
        this.matchId = matchId
        files.createDirectories(directory)
        files.list(directory)
            .sortedByDescending { files.metadataOrNull(it)?.lastModifiedAtMillis }
            .drop(KEEP - 1)
            .forEach(::delete)
        output = files.sink(directory / "$matchId-$at.gz").gzip().buffer()
        linesToFlush = 0
    }

    private fun delete(file: Path) {
        try {
            files.delete(file)
        } catch (_: IOException) {
            // it goes away with the next match
        }
    }
}
