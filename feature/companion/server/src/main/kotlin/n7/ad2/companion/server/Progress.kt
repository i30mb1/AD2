package n7.ad2.companion.server

import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val HELP_AFTER = 90.seconds

/** Dota sends a packet every 15 s even in its menu. */
private val SILENCE = 60.seconds

/** How far the player is, for the page on the computer. */
internal class Progress(private val timeSource: TimeSource) {

    private var isPageOpened = false
    private var fileTaken: TimeMark? = null
    private var lastPacket: TimeMark? = null
    private var lastOldFile: TimeMark? = null

    @Synchronized
    fun onPageOpened() {
        isPageOpened = true
    }

    /** The packets before it say nothing about the new file. */
    @Synchronized
    fun onFileTaken() {
        fileTaken = timeSource.markNow()
        lastPacket = null
        lastOldFile = null
    }

    @Synchronized
    fun onPacket() {
        lastPacket = timeSource.markNow()
        lastOldFile = null
    }

    @Synchronized
    fun onOldFile() {
        lastOldFile = timeSource.markNow()
    }

    @Synchronized
    fun json(): String {
        val packet = lastPacket
        val file = fileTaken
        val step = when {
            packet != null && packet.elapsedNow() < SILENCE -> "done"
            file != null -> "dota"
            isPageOpened -> "file"
            else -> "page"
        }
        val isHelpNeeded = packet == null && file != null && file.elapsedNow() >= HELP_AFTER
        val isFileOld = step != "done" && lastOldFile.let { it != null && it.elapsedNow() < SILENCE }
        return """{"step":"$step","isHelpNeeded":$isHelpNeeded,"isFileOld":$isFileOld}"""
    }
}
