package n7.ad2.streams.internal.stream

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.streams.internal.chat.ChatMessage
import n7.ad2.streams.internal.chat.TwitchChat
import n7.ad2.streams.internal.data.TwitchApi
import n7.ad2.streams.internal.model.ChatLine
import n7.ad2.streams.internal.model.ChatMode
import n7.ad2.streams.internal.model.VOStream
import n7.ad2.streams.internal.model.append
import n7.ad2.streams.internal.model.toVO

private const val INFO_REFRESH_MILLIS = 60_000L
private const val VIDEO_RETRY_MILLIS = 2_000L
private const val RETRY_MAX_MILLIS = 30_000L
private const val CHAT_SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

class StreamViewModel internal constructor(private val phone: StreamsPhone, private val api: TwitchApi, io: CoroutineDispatcher) : ViewModel() {

    private val twitchChat = TwitchChat(phone)
    private val channel = MutableStateFlow<String?>(null)
    private var loadJob: Job? = null

    private val _url = MutableStateFlow("")

    /** Empty until Twitch gives it. */
    internal val url: StateFlow<String> = _url.asStateFlow()

    /** Name, title and viewers of the stream, null until Twitch answers or when the channel is offline. */
    private val _info = MutableStateFlow<VOStream?>(null)
    internal val info: StateFlow<VOStream?> = _info.asStateFlow()

    private val _chatMode = MutableStateFlow(ChatMode.of(phone.chatMode))
    internal val chatMode: StateFlow<ChatMode> = _chatMode.asStateFlow()

    /** Messages of the channel's chat, the connection is restored with a growing pause when it drops. */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val chat: Flow<ChatMessage> = channel
        .filterNotNull()
        .flatMapLatest { name ->
            twitchChat.messages(name)
                .retryWhen { _, attempt ->
                    delay((1_000L shl attempt.coerceAtMost(5).toInt()).coerceAtMost(RETRY_MAX_MILLIS))
                    true
                }
        }
        .flowOn(io)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(CHAT_SUBSCRIPTION_TIMEOUT_MILLIS))

    /** The last messages for the chat panel. */
    internal val chatLog: StateFlow<List<ChatLine>> = chat
        .runningFold(emptyList<ChatLine>()) { lines, message -> lines.append(message) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(CHAT_SUBSCRIPTION_TIMEOUT_MILLIS), emptyList())

    fun load(login: String) {
        channel.value = login
        _info.value = null
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            launch { loadVideo(login) }
            // the viewers count changes all the time, Twitch updates it about once a minute
            while (true) {
                attempt { _info.value = api.stream(login)?.toVO() }
                delay(INFO_REFRESH_MILLIS)
            }
        }
    }

    /** The page is black without it, so it is asked for until it comes. */
    private suspend fun loadVideo(login: String) {
        var pause = VIDEO_RETRY_MILLIS
        while (!attempt { _url.value = api.videoUrl(login) }) {
            delay(pause)
            pause = (pause * 2).coerceAtMost(RETRY_MAX_MILLIS)
        }
    }

    /** Without an answer the page stays as it is. */
    private suspend fun attempt(action: suspend () -> Unit): Boolean = try {
        action()
        true
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        // there is nothing to show about it
        false
    }

    internal fun setChatMode(mode: ChatMode) {
        _chatMode.value = mode
        phone.chatMode = mode.name
    }
}
