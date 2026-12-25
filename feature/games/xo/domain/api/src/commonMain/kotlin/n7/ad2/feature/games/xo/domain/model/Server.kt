package n7.ad2.feature.games.xo.domain.model

interface Server {
    val name: String
    val ip: String
    val port: Int
}

open class SimpleServer(override val name: String, override val ip: String, override val port: Int) : Server

/** Комната, найденная через Wi-Fi Direct: ip хоста станет известен только после входа в его группу; [id] - id игрока */
data class WifiDirectRoom(val name: String, val deviceAddress: String, val port: Int, val id: String)
