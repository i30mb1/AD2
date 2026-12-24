package n7.ad2.games.internal.leaderboard

import n7.ad2.games.internal.data.Settings
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.room.Player
import platform.Foundation.NSUUID
import platform.UIKit.UIDevice

/** The player of this iPhone: the random id is made once and stays here, the name is the one of the phone */
internal class PhonePlayer(private val settings: Settings) : LocalPlayerProvider {

    override fun localPlayer(): Player {
        val id = settings.string(KEY_ID) ?: NSUUID().UUIDString.also { settings.put(KEY_ID to it) }
        return Player(id, UIDevice.currentDevice.name)
    }

    private companion object {
        const val KEY_ID = "id"
    }
}
