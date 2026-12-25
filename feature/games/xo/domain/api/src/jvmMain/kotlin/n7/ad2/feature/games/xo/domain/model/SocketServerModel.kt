package n7.ad2.feature.games.xo.domain.model

import java.net.ServerSocket

data class SocketServerModel(val serverSocket: ServerSocket, override val name: String, override val ip: String, override val port: Int) : SimpleServer(name, ip, port)
