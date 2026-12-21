package n7.ad2.companion.internal.data

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import java.security.SecureRandom
import javax.inject.Inject
import n7.ad2.companion.engine.PickedGoal
import n7.ad2.companion.internal.Reminders

/** What the phone remembers about the link with Dota. */
internal class CompanionStore @Inject constructor(application: Application) {

    private companion object {
        const val TOKEN_BYTES = 16
        const val KEY_TOKEN = "token"
        const val KEY_SENT_ADDRESS = "sent_address"
        const val KEY_IS_CONNECTED_BEFORE = "is_connected_before"
        const val KEY_OWNER = "owner"
        const val KEY_PICKED_MATCH = "picked_match"
        const val KEY_PICKED_ITEM = "picked_item"
        const val KEY_PICKED_HAD = "picked_had"
        const val KEY_IS_RUNE_ON = "is_rune_on"
        const val KEY_IS_TELEPORT_ON = "is_teleport_on"
        const val KEY_ARE_KEYS_ON = "are_keys_on"
    }

    private val preferences = application.getSharedPreferences("companion", Context.MODE_PRIVATE)

    /** Goes into the file for Dota and comes back in every packet: packets of anybody else are dropped. */
    val token: String
        get() = preferences.getString(KEY_TOKEN, null) ?: newToken().also { token -> preferences.edit { putString(KEY_TOKEN, token) } }

    var sentAddress: String?
        get() = preferences.getString(KEY_SENT_ADDRESS, null)
        set(value) = preferences.edit { putString(KEY_SENT_ADDRESS, value) }

    var isConnectedBefore: Boolean
        get() = preferences.getBoolean(KEY_IS_CONNECTED_BEFORE, false)
        set(value) = preferences.edit { putBoolean(KEY_IS_CONNECTED_BEFORE, value) }

    /** The Dota account of the first match: a match played by somebody else on this computer does not go to the list. */
    var owner: String?
        get() = preferences.getString(KEY_OWNER, null)
        set(value) = preferences.edit { putString(KEY_OWNER, value) }

    /** What the player builds by hand in the match that is on. */
    var picked: PickedGoal?
        get() {
            val matchId = preferences.getString(KEY_PICKED_MATCH, null) ?: return null
            val valve = preferences.getString(KEY_PICKED_ITEM, null) ?: return null
            return PickedGoal(matchId, valve, preferences.getInt(KEY_PICKED_HAD, 0))
        }
        set(value) = preferences.edit {
            putString(KEY_PICKED_MATCH, value?.matchId)
            putString(KEY_PICKED_ITEM, value?.valve)
            putInt(KEY_PICKED_HAD, value?.had ?: 0)
        }

    var reminders: Reminders
        get() = Reminders(
            isRuneOn = preferences.getBoolean(KEY_IS_RUNE_ON, true),
            isTeleportOn = preferences.getBoolean(KEY_IS_TELEPORT_ON, true),
            areKeysOn = preferences.getBoolean(KEY_ARE_KEYS_ON, true),
        )
        set(value) = preferences.edit {
            putBoolean(KEY_IS_RUNE_ON, value.isRuneOn)
            putBoolean(KEY_IS_TELEPORT_ON, value.isTeleportOn)
            putBoolean(KEY_ARE_KEYS_ON, value.areKeysOn)
        }

    private fun newToken(): String = ByteArray(TOKEN_BYTES).also(SecureRandom()::nextBytes).joinToString("") { byte -> "%02x".format(byte) }
}
