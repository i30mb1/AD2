package n7.ad2.games.internal.games.show

/**
 * A voice line from the wiki: loaded while the round is introduced, played when the question opens.
 * Call from the main thread: the listeners come back on it.
 */
internal interface VoicePlayer {

    /** @return false - no sound (no internet, a broken link) */
    suspend fun prepare(url: String): Boolean

    /** From the start; [onDone] when the line is over */
    fun play(onDone: () -> Unit)
    fun stop()
    fun release()
}
