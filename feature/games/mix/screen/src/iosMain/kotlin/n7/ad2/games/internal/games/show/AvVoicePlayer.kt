package n7.ad2.games.internal.games.show

import n7.ad2.core.ui.SoundPlayer

internal class AvVoicePlayer : VoicePlayer {

    private val player = SoundPlayer()

    override suspend fun prepare(url: String): Boolean = player.prepare(url)
    override fun play(onDone: () -> Unit) = player.play(onDone)
    override fun stop() = player.stop()
    override fun release() = player.release()
}
