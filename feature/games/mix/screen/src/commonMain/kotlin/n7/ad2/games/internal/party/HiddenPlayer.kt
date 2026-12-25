package n7.ad2.games.internal.party

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import n7.ad2.games.api.Background
import n7.ad2.games.api.GamesParty

// the iPhone lets a hidden app work for about 30 seconds
private val PATIENCE = 20.seconds

// for the last words to go out
private val FAREWELL = 1.seconds

/**
 * The others would wait for a phone whose app is stopped. So a hidden app stays in the room for a glance at a message
 * and then leaves it by itself while it still can say so. The screen stays lit in the room. All on the main thread.
 */
internal class HiddenPlayer(private val party: GamesParty, private val background: Background, private val scope: CoroutineScope) {

    private var leaving: Job? = null

    init {
        scope.launch {
            try {
                party.state.map { it.session != null }.distinctUntilChanged().collect(background::keepScreenOn)
            } finally {
                background.keepScreenOn(false)
            }
        }
        scope.launch { background.isHidden.collect { isHidden -> if (isHidden) onHidden() else leaving?.cancel() } }
    }

    private fun onHidden() {
        if (leaving?.isActive == true || party.state.value.session == null) return
        val stop = background.stay(onTimeUp = party::leave) ?: return party.leave()
        leaving = scope.launch {
            delay(PATIENCE)
            party.leave()
            delay(FAREWELL)
        }.also { it.invokeOnCompletion { stop() } }
    }
}
