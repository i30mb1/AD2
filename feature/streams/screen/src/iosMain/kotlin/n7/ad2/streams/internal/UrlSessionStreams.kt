package n7.ad2.streams.internal

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.cinterop.BetaInteropApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.streams.api.StreamsRequest
import n7.ad2.streams.internal.model.ChatMode
import okio.ByteString.Companion.toByteString
import okio.IOException
import platform.Foundation.*

private const val TIMEOUT_SECONDS = 20.0
private const val KEY_CHAT_MODE = "chat_mode"

internal class UrlSessionStreams : StreamsPhone {

    private val settings = NSUserDefaults(suiteName = "streams")

    /** An iPhone is held upright, there is room for the chat under the video. */
    override var chatMode: String?
        get() = settings.stringForKey(KEY_CHAT_MODE) ?: ChatMode.PANEL.name
        set(value) = settings.setObject(value, KEY_CHAT_MODE)

    override suspend fun load(request: StreamsRequest): String = loadText(request)

    override fun talk(url: String, hello: List<String>, answer: (text: String) -> List<String>): Flow<String> = callbackFlow {
        val address = NSURL.URLWithString(url) ?: throw IOException("a broken address")
        val task = NSURLSession.sharedSession.webSocketTaskWithURL(address)

        fun fail(error: NSError) {
            close(IOException(error.localizedDescription))
        }

        fun send(text: String) = task.sendMessage(NSURLSessionWebSocketMessage(text)) { error -> error?.let(::fail) }

        // every call brings one message, the last one brings the error
        fun receive() {
            task.receiveMessageWithCompletionHandler { message, error ->
                if (error != null) return@receiveMessageWithCompletionHandler fail(error)
                message?.string?.let { text ->
                    answer(text).forEach(::send)
                    trySend(text)
                }
                receive()
            }
        }

        task.resume()
        // they wait until it is open
        hello.forEach(::send)
        receive()
        awaitClose { task.cancelWithCloseCode(NSURLSessionWebSocketCloseCodeNormalClosure, null) }
    }
}

@OptIn(BetaInteropApi::class)
internal suspend fun loadText(request: StreamsRequest): String = suspendCancellableCoroutine { answer ->
    val address = NSURL.URLWithString(request.url) ?: throw IOException("a broken address")
    val question = NSMutableURLRequest(address, NSURLRequestUseProtocolCachePolicy, TIMEOUT_SECONDS)
    request.headers.forEach { (name, value) -> question.setValue(value, forHTTPHeaderField = name) }
    request.body?.let { body ->
        question.setHTTPMethod("POST")
        question.setValue("application/json", forHTTPHeaderField = "Content-Type")
        question.setHTTPBody(NSString.create(string = body).dataUsingEncoding(NSUTF8StringEncoding))
    }
    val task = NSURLSession.sharedSession.dataTaskWithRequest(question) { data, response, error ->
        val code = (response as? NSHTTPURLResponse)?.statusCode
        when {
            error != null -> answer.resumeWithException(IOException(error.localizedDescription))
            data == null || code !in 200L..299L -> answer.resumeWithException(IOException("HTTP $code"))
            else -> answer.resume(data.toByteString().utf8())
        }
    }
    answer.invokeOnCancellation { task.cancel() }
    task.resume()
}
