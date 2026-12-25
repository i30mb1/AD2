package n7.ad2.hero.page.internal.responses

import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import n7.ad2.feature.hero.page.ui.R
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.ktx.lazyUnsafe

/** Makes a line the sound of the phone, on the way there the player may have to visit the system settings. */
internal class ResponseRingtone(private val fragment: Fragment) {

    private val setter by lazyUnsafe { ResponseRingtoneSetter(fragment.requireContext().applicationContext) }

    /** What is being set right now. */
    var target by mutableStateOf<ResponseRingtoneSetter.Target?>(null)
        private set

    // waits while the user is on the "modify system settings" screen
    private var pending: Pair<HeroResponse, ResponseRingtoneSetter.Target>? = null

    /** Call it when the player is back in the app. */
    fun onResume() {
        val (response, target) = pending ?: return
        pending = null
        if (setter.canWriteSettings()) set(response, target)
    }

    fun set(response: HeroResponse, target: ResponseRingtoneSetter.Target) {
        if (this.target != null) return
        val context = fragment.requireContext()
        if (!setter.canWriteSettings()) {
            pending = response to target
            Toast.makeText(context, R.string.response_write_settings_request, Toast.LENGTH_LONG).show()
            fragment.startActivity(setter.writeSettingsIntent())
            return
        }
        this.target = target
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching { setter.set(response, target) }
            this@ResponseRingtone.target = null
            // the page is closed, there is nobody to tell
            ensureActive()
            val message = when {
                result.isFailure -> R.string.response_set_failed
                target == ResponseRingtoneSetter.Target.CALL -> R.string.response_set_call_done
                target == ResponseRingtoneSetter.Target.NOTIFICATION -> R.string.response_set_notification_done
                else -> R.string.response_set_alarm_done
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
