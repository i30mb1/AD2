package n7.ad2.companion.internal.data

import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream

/**
 * Keeps the packets of the last matches on this phone for the breakdown after the game: a line per packet,
 * "milliseconds TAB json". A match of an hour takes a few megabytes. Every start of the app makes a new file "match-start.gz":
 * a killed process leaves its file without an end, and nothing can be added after that.
 */
internal class MatchRecorder(private val directory: File) : Closeable {

    companion object {
        const val KEEP = 10
        const val FLUSH_EVERY = 25
        private const val BUFFER = 8192
        private val matchNumber = Regex("[0-9a-z]+")
    }

    private var matchId: String? = null
    private var output: GZIPOutputStream? = null
    private var linesToFlush = 0
    private var isFinished = false

    @Synchronized
    fun write(matchId: String, at: Long, packet: String) {
        if (isFinished || !matchNumber.matches(matchId)) return
        try {
            if (this.matchId != matchId) open(matchId, at)
            val output = output ?: return
            output.write("$at\t$packet\n".toByteArray())
            if (++linesToFlush >= FLUSH_EVERY) {
                output.flush()
                linesToFlush = 0
            }
        } catch (_: IOException) {
            // no space left: the hints matter more than the recording
            output = null
        }
    }

    @Synchronized
    override fun close() {
        try {
            output?.close()
        } catch (_: IOException) {
            // nothing to do about it
        }
        output = null
        matchId = null
    }

    /** The screen is gone: a packet that is still on its way must not open a new file. */
    @Synchronized
    fun finish() {
        isFinished = true
        close()
    }

    private fun open(matchId: String, at: Long) {
        close()
        this.matchId = matchId
        directory.mkdirs()
        directory.listFiles().orEmpty()
            .sortedByDescending { it.lastModified() }
            .drop(KEEP - 1)
            .forEach { it.delete() }
        output = GZIPOutputStream(FileOutputStream(File(directory, "$matchId-$at.gz")), BUFFER, true)
        linesToFlush = 0
    }
}
