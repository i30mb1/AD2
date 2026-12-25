package n7.ad2.streams.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineDispatcher
import n7.ad2.streams.internal.StreamsScreen
import n7.ad2.streams.internal.StreamsViewModel
import n7.ad2.streams.internal.data.TwitchApi
import n7.ad2.streams.internal.stream.StreamViewModel
import n7.ad2.streams.internal.stream.compose.StreamScreen

/** The streams of Dota 2 on Twitch. */
class Streams(private val phone: StreamsPhone, private val io: CoroutineDispatcher) {

    private val api = TwitchApi(phone, io)

    fun listViewModel() = StreamsViewModel(loadPage = api::streams)

    fun pageViewModel() = StreamViewModel(phone, api, io)

    /** Of the hundred most watched streams, for the menu. */
    suspend fun viewersCount(): Int = api.streams().list.sumOf { stream -> stream.viewerCount }
}

/**
 * @param onStream is given the login of the streamer
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun StreamsList(viewModel: StreamsViewModel, onStream: (login: String) -> Unit, openPart: () -> Float = { 1f }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { }
    }
    StreamsScreen(state, language, viewModel::setLanguage, onStream, viewModel::loadMore, viewModel::retry, openPart)
}

/** Picture in picture of the phone that has it. [isOn] - only the video is left on the screen. */
class StreamPip(val isOn: Boolean, val onClick: () -> Unit)

/**
 * The video with the chat.
 *
 * @param newPlayer the page releases it by itself
 * @param pip null - the phone has none
 * @param hasUprightLook the page may be higher than it is wide; Android opens the video only on its side
 */
@Composable
fun StreamPage(login: String, viewModel: StreamViewModel, newPlayer: () -> StreamPlayer, onBack: () -> Unit, pip: StreamPip? = null, hasUprightLook: Boolean = true) {
    // the address does not live long: a page that is shown again needs a new one
    LaunchedEffect(login) { viewModel.load(login) }
    val url by viewModel.url.collectAsStateWithLifecycle()
    val info by viewModel.info.collectAsStateWithLifecycle()
    val chatMode by viewModel.chatMode.collectAsStateWithLifecycle()
    StreamScreen(login, url, info, viewModel.chat, viewModel.chatLog, chatMode, newPlayer, pip, hasUprightLook, viewModel::setChatMode, onBack)
}
