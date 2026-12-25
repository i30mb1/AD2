package n7.ad2.streams.internal

import android.content.Context
import androidx.core.content.edit
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.streams.api.StreamsRequest
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

private const val PREFERENCES = "streams"
private const val KEY_CHAT_MODE = "chat_mode"

/** Older versions kept a density of the flying chat, the common code knows what became of it. */
private const val KEY_CHAT_DENSITY = "chat_density"
private const val NORMAL_CLOSURE = 1000

/** @param getClient it must not be called on the main thread */
internal class OkHttpStreams(context: Context, getClient: () -> OkHttpClient) : StreamsPhone {

    private val client by lazy(getClient)
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override var chatMode: String?
        get() = preferences.getString(KEY_CHAT_MODE, null) ?: preferences.getString(KEY_CHAT_DENSITY, null)
        set(value) = preferences.edit {
            putString(KEY_CHAT_MODE, value)
            remove(KEY_CHAT_DENSITY)
        }

    override suspend fun load(request: StreamsRequest): String {
        val call = client.newCall(
            Request.Builder()
                .url(request.url)
                .headers(request.headers.toHeaders())
                .apply { request.body?.let { post(it.toByteArray().toRequestBody("application/json".toMediaType())) } }
                .build(),
        )
        return suspendCancellableCoroutine { answer ->
            answer.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = answer.resumeWithException(e)

                override fun onResponse(call: Call, response: Response) {
                    val text = runCatching {
                        response.use {
                            if (!it.isSuccessful) throw IOException("HTTP ${it.code} ${it.message}")
                            it.body.string()
                        }
                    }
                    text.fold({ answer.resume(it) }, { answer.resumeWithException(it) })
                }
            })
        }
    }

    override fun talk(url: String, hello: List<String>, answer: (text: String) -> List<String>): Flow<String> = callbackFlow {
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) = hello.forEach { webSocket.send(it) }

            override fun onMessage(webSocket: WebSocket, text: String) {
                answer(text).forEach { webSocket.send(it) }
                trySend(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                close(t)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                close(IllegalStateException("chat closed: $code $reason"))
            }
        }
        val socket = client.newWebSocket(Request.Builder().url(url).build(), listener)
        awaitClose { socket.close(NORMAL_CLOSURE, null) }
    }
}
