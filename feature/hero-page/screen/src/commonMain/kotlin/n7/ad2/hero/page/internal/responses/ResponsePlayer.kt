package n7.ad2.hero.page.internal.responses

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.api.ResponsesPhone

/** Knows which line is heard, a second tap on it stops it. */
@Stable
internal class ResponsePlayer(private val phone: ResponsesPhone) {

    /** [key] of the line. */
    var playing by mutableStateOf<String?>(null)
        private set

    fun toggle(response: HeroResponse) {
        if (playing == response.key) return stop()
        playing = response.key
        phone.play(response.address) { error ->
            if (playing == response.key) playing = null
            error?.let(phone::showError)
        }
    }

    fun stop() {
        if (playing == null) return
        playing = null
        phone.stop()
    }
}
