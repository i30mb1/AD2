package n7.ad2.hero.page.api

import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import n7.ad2.core.ui.SoundPlayer
import okio.IOException
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/** One for the app. @param window the screen of the app, the sheets of the system are shown over it */
fun responsesPhone(window: () -> UIViewController?): ResponsesPhone = Iphone(window)

private class Iphone(private val window: () -> UIViewController?) : ResponsesPhone {

    private val scope = MainScope()
    private val sound = SoundPlayer()
    private var playing: Job? = null

    override fun play(address: String, onEnd: (error: Throwable?) -> Unit) {
        playing?.cancel()
        playing = scope.launch {
            // a saved line is a path
            val url = if (address.startsWith("/")) NSURL.fileURLWithPath(address).absoluteString.orEmpty() else address
            if (sound.prepare(url)) sound.play { onEnd(sound.problem?.let(::IOException)) } else onEnd(IOException(sound.problem ?: url))
        }
    }

    override fun stop() {
        playing?.cancel()
        sound.release()
    }

    override fun progress(): Float = sound.progress()

    override fun showError(error: Throwable) {
        val alert = UIAlertController.alertControllerWithTitle(title = null, message = error.message ?: error.toString(), preferredStyle = UIAlertControllerStyleAlert)
        alert.addAction(UIAlertAction.actionWithTitle("OK", style = UIAlertActionStyleDefault, handler = null))
        window()?.presentViewController(alert, animated = true, completion = null)
    }

    override val share: (path: String) -> Unit = { path ->
        window()?.let { window ->
            val sheet = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(path)), applicationActivities = null)
            // on a wide screen it is a bubble and must know where it comes from
            sheet.popoverPresentationController?.sourceView = window.view
            window.presentViewController(sheet, animated = true, completion = null)
        }
    }
}
