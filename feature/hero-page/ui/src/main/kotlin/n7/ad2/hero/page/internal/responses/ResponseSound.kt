package n7.ad2.hero.page.internal.responses

import androidx.fragment.app.Fragment
import n7.ad2.core.ui.showDialogError
import n7.ad2.hero.page.api.ResponsesPhone
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.mediaplayer.AudioExoPlayer

/** The player appears with the first line that is played and is released when the app is hidden. */
internal class ResponseSound(private val fragment: Fragment) : ResponsesPhone {

    private val player by lazyUnsafe { AudioExoPlayer(fragment.requireActivity().application, fragment.lifecycle) }

    override fun play(address: String, onEnd: (error: Throwable?) -> Unit) {
        player.playerStateListener = { state -> onEnd((state as? AudioExoPlayer.PlayerState.Error)?.error) }
        player.play(address)
    }

    override fun stop() = player.stop()
    override fun progress(): Float = player.progress()
    override fun showError(error: Throwable) = fragment.showDialogError(error)
}
