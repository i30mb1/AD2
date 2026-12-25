package n7.ad2.games.internal.party

import n7.ad2.feature.games.xo.domain.model.WifiDirectRoom
import n7.ad2.games.api.Lobby
import n7.ad2.games.api.NearbyPlayer
import n7.ad2.games.api.Via
import n7.ad2.games.room.GameMode

/** Сервис, найденный в Wi-Fi сети (NSD), как есть */
internal data class LanPresence(val serviceName: String, val ip: String, val port: Int)

/** Лобби от хоста всем: "l;gameId;MODE;id,id"; готовность гостя хосту: "r;1" или "r;0" */
internal object LobbyCodec {

    sealed interface Message {
        data class State(val lobby: Lobby) : Message
        data class Ready(val ready: Boolean) : Message
    }

    fun encode(lobby: Lobby): String = listOf(STATE, lobby.gameId.orEmpty(), lobby.mode.name, lobby.ready.sorted().joinToString(",")).joinToString(";")

    fun encodeReady(ready: Boolean): String = "$READY;${if (ready) 1 else 0}"

    fun decode(payload: String): Message? {
        val parts = payload.split(";")
        return when {
            parts.size == 4 && parts[0] == STATE -> {
                val mode = GameMode.entries.firstOrNull { it.name == parts[2] } ?: return null
                Message.State(Lobby(parts[1].ifEmpty { null }, mode, parts[3].split(",").filter { it.isNotEmpty() }.toSet()))
            }
            parts.size == 2 && parts[0] == READY -> Message.Ready(parts[1] == "1")
            else -> null
        }
    }

    private const val STATE = "l"
    private const val READY = "r"
}

internal object PartyCodec {

    // id в конце имени сервиса: имя игрока может содержать что угодно, id - нет
    private const val ID_SEPARATOR = "#"

    // длиннее имя сервиса не бывает (RFC-6763#section-4.1.1): лишнее срежут с конца вместе с id
    private const val SERVICE_NAME_BYTES = 63

    /** Имя NSD-сервиса: по нему отличаем игроков от чужих сервисов того же типа (XO) */
    fun presenceName(name: String, id: String): String {
        val end = "$ID_SEPARATOR$id"
        var shown = name
        while (shown.isNotEmpty() && (shown + end).encodeToByteArray().size > SERVICE_NAME_BYTES) {
            shown = shown.dropLast(if (shown.last().isLowSurrogate()) 2 else 1)
        }
        return shown + end
    }

    // NSD при конфликте имен дописывает " (2)": например, своя прошлая регистрация еще не снята
    private val CONFLICT_SUFFIX = Regex(""" \(\d+\)$""")

    /** @return имя и id игрока или null, если сервис не наш */
    fun parsePresence(rawServiceName: String): Pair<String, String>? {
        val serviceName = rawServiceName.replace(CONFLICT_SUFFIX, "")
        val separator = serviceName.lastIndexOf(ID_SEPARATOR)
        if (separator <= 0 || separator == serviceName.lastIndex) return null
        return serviceName.substring(0, separator) to serviceName.substring(separator + 1)
    }
}

/** Игроки рядом без себя; один игрок по Wi-Fi и Wi-Fi Direct - одна строка, Wi-Fi надежнее */
internal fun mergeNearby(lan: List<LanPresence>, direct: List<WifiDirectRoom>, myId: String): List<NearbyPlayer> {
    val inWifi = lan.mapNotNull { service ->
        val (name, id) = PartyCodec.parsePresence(service.serviceName) ?: return@mapNotNull null
        NearbyPlayer(id, name, Via.WIFI, service.ip, service.port, deviceAddress = null)
    }
    val nearby = direct.map { room -> NearbyPlayer(room.id, room.name, Via.DIRECT, ip = null, room.port, room.deviceAddress) }
    return (inWifi + nearby).filter { it.id != myId }.distinctBy { it.id }
}
