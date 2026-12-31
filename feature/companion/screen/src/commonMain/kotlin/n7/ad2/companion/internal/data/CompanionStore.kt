package n7.ad2.companion.internal.data

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import n7.ad2.companion.engine.PickedGoal
import n7.ad2.companion.internal.Reminders

/** What the phone remembers about the link with Dota. */
internal class CompanionStore(private val settings: Settings) {

    private companion object {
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
        const val KEY_IS_VOICE_ON = "is_voice_on"
        const val KEY_PROFILE_NUMBER = "profile_number"
        const val KEY_PROFILE_ASKED_AT = "profile_asked_at"
    }

    /** Goes into the file for Dota and comes back in every packet: packets of anybody else are dropped. */
    val token: String
        get() = settings.string(KEY_TOKEN) ?: newToken().also { settings.put(KEY_TOKEN to it) }

    var sentAddress: String?
        get() = settings.string(KEY_SENT_ADDRESS)
        set(value) = settings.put(KEY_SENT_ADDRESS to value)

    var isConnectedBefore: Boolean
        get() = settings.boolean(KEY_IS_CONNECTED_BEFORE, false)
        set(value) = settings.put(KEY_IS_CONNECTED_BEFORE to value)

    /** The Dota account of the first match: a match played by somebody else on this computer does not go to the list. */
    var owner: String?
        get() = settings.string(KEY_OWNER)
        set(value) = settings.put(KEY_OWNER to value)

    var picked: PickedGoal?
        get() {
            val matchId = settings.string(KEY_PICKED_MATCH) ?: return null
            val valve = settings.string(KEY_PICKED_ITEM) ?: return null
            return PickedGoal(matchId, valve, settings.int(KEY_PICKED_HAD))
        }
        set(value) = settings.put(KEY_PICKED_MATCH to value?.matchId, KEY_PICKED_ITEM to value?.valve, KEY_PICKED_HAD to (value?.had ?: 0))

    var reminders: Reminders
        get() = Reminders(
            isRuneOn = settings.boolean(KEY_IS_RUNE_ON, true),
            isTeleportOn = settings.boolean(KEY_IS_TELEPORT_ON, true),
            areKeysOn = settings.boolean(KEY_ARE_KEYS_ON, true),
            isVoiceOn = settings.boolean(KEY_IS_VOICE_ON, false),
        )
        set(value) = settings.put(
            KEY_IS_RUNE_ON to value.isRuneOn,
            KEY_IS_TELEPORT_ON to value.isTeleportOn,
            KEY_ARE_KEYS_ON to value.areKeysOn,
            KEY_IS_VOICE_ON to value.isVoiceOn,
        )

    /** The Dota account the player has agreed to ask OpenDota about, null - nothing may be asked. */
    var profileNumber: String?
        get() = settings.string(KEY_PROFILE_NUMBER)
        set(value) = settings.put(KEY_PROFILE_NUMBER to value)

    /** When OpenDota has answered the last time, milliseconds. */
    var profileAskedAt: Long?
        get() = settings.string(KEY_PROFILE_ASKED_AT)?.toLongOrNull()
        set(value) = settings.put(KEY_PROFILE_ASKED_AT to value?.toString())

    /** Random enough for a password; Dota needs only letters and digits. */
    @OptIn(ExperimentalUuidApi::class)
    private fun newToken(): String = Uuid.random().toHexString()
}
