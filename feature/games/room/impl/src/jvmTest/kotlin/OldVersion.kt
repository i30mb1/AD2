/** What the version 1.0.25 of Google Play said over the network: recorded from its own code, a host and a guest that played with each other */
internal object OldVersion {

    enum class Side { HOST, GUEST }

    /** [HELLO] - the host answers with the roster, [START] - only the host, [LEAVE] - only the guest */
    enum class Step { HANDSHAKE, HELLO, SYNC, START, EVENT, LEAVE }

    private val session: Map<Pair<Step, Side>, ByteArray> = lines("old-session.txt").associate { (step, side, bytes) ->
        (Step.valueOf(step.uppercase()) to Side.valueOf(side.uppercase())) to bytes.hexToByteArray()
    }

    fun said(step: Step, side: Side): ByteArray = session.getValue(step to side)

    /** Of the letter a so many times: the bytes before the text and SHA-1 of all of them */
    class OldFrame(val length: Int, val isMasked: Boolean, val header: ByteArray, val sha1: String)

    val frames: List<OldFrame> = lines("old-frames.txt").map { (length, isMasked, header, sha1) -> OldFrame(length.toInt(), isMasked.toBoolean(), header.hexToByteArray(), sha1) }

    /** To the key of the example in RFC 6455 */
    const val ACCEPT = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=\r\n\r\n"

    private fun lines(name: String) = checkNotNull(javaClass.getResource("/$name")).readText().lines().filter { it.isNotBlank() }.map { it.trim().split(' ') }
}
