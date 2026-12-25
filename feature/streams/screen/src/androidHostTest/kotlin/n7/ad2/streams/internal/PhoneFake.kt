package n7.ad2.streams.internal

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.streams.api.StreamsRequest

internal class PhoneFake(var answer: suspend (StreamsRequest) -> String = { "{}" }) : StreamsPhone {

    val requests = mutableListOf<StreamsRequest>()
    val hellos = mutableListOf<List<String>>()
    var socket: () -> Flow<String> = { MutableSharedFlow() }

    override var chatMode: String? = null

    override suspend fun load(request: StreamsRequest): String {
        requests += request
        return answer(request)
    }

    override fun talk(url: String, hello: List<String>, answer: (text: String) -> List<String>): Flow<String> {
        hellos += hello
        return socket().also { reply = answer }
    }

    var reply: (String) -> List<String> = { emptyList() }
}
