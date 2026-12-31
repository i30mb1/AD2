package n7.ad2.companion.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.MatchTracker
import n7.ad2.companion.engine.ResourceCatalog
import n7.ad2.companion.engine.dotaMap
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.companion.internal.MyProfile
import n7.ad2.companion.internal.Reminders
import n7.ad2.companion.internal.ServerLink
import n7.ad2.companion.internal.compose.CompanionScreen
import n7.ad2.companion.internal.data.CompanionStore
import n7.ad2.companion.internal.data.MatchRecorder
import n7.ad2.companion.internal.data.MatchStore
import n7.ad2.companion.internal.data.OpenDota
import n7.ad2.companion.internal.data.ProfileStore
import n7.ad2.companion.internal.data.ReplayStore
import n7.ad2.companion.internal.data.Settings
import n7.ad2.core.ui.BackHandler
import okio.Path

/** What "My match" can not do itself, the app around it does. */
interface MyMatchHost {
    /** False when the system does not let an app open its page of Wi-Fi: there is no button for it. */
    val hasNetworkSettings: Boolean

    /** @param isBlocked the system does not ask about the local network any more, only its settings help */
    fun onAllow(isBlocked: Boolean)
    fun onOpenNetworkSettings()

    /** Opens the page that helps to pick a hero, the match goes on under it. */
    fun onDraft()
}

/** The whole section: it listens while it is on the screen. */
@Composable
fun MyMatch(viewModel: CompanionViewModel, host: MyMatchHost, onBack: () -> Unit) {
    ListenToMatch(viewModel)
    MyMatchScreen(viewModel, host, onBack)
}

/** The phone hears Dota while this is on the screen, whatever else is there: a match goes on when the player looks at a hero. */
@Composable
fun ListenToMatch(viewModel: CompanionViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() } }
    LifecycleStartEffect(viewModel) { onStopOrDispose { viewModel.onHidden() } }
}

/** Only what is seen, [ListenToMatch] is somewhere around it. */
@Composable
fun MyMatchScreen(viewModel: CompanionViewModel, host: MyMatchHost, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // back leads out of connecting first, then out of the section: that is the business of the one who has opened it
    val isSettingUp by viewModel.isSettingUp.collectAsStateWithLifecycle(false)
    BackHandler(enabled = isSettingUp) { viewModel.leaveSetup() }
    val currentOnBack by rememberUpdatedState(onBack)
    CompanionScreen(state, remember(viewModel, host) { Actions(viewModel, host, onLeave = { currentOnBack() }) }, viewModel.catalog)
}

private class Actions(private val viewModel: CompanionViewModel, private val host: MyMatchHost, private val onLeave: () -> Unit) : CompanionActions {
    override val hasNetworkSettings get() = host.hasNetworkSettings

    // the arrow on the screen does the same as the back of the phone
    override fun onBack() {
        if (!viewModel.leaveSetup()) onLeave()
    }

    override fun onConnect() = viewModel.connect()
    override fun onAllow() = host.onAllow(isBlocked = (viewModel.state.value as? CompanionState.Allow)?.isBlocked == true)
    override fun onOpenNetworkSettings() = host.onOpenNetworkSettings()
    override fun onDraft() = host.onDraft()
    override fun onReadySeen() {
        viewModel.leaveSetup()
    }

    override fun onGoalPicked(valve: String) = viewModel.onGoalPicked(valve)
    override fun onUltimateSeen(valve: String) = viewModel.onUltimateSeen(valve)
    override fun onJustPlayedShown() = viewModel.onJustPlayedShown()
    override fun onMatchOpened(matchId: String) = viewModel.onMatchOpened(matchId)
    override fun onRemindersChanged(reminders: Reminders) = viewModel.onRemindersChanged(reminders)
    override fun onProfileAgreed(number: String) = viewModel.onProfileAgreed(number)
    override fun onProfileForgotten() = viewModel.onProfileForgotten()
    override fun onProfileShown() = viewModel.onProfileShown()
}

/** One for the whole app: it is read from a file once. */
private val catalog: Catalog = ResourceCatalog()

/**
 * @param folder where the played matches are
 * @param load the text behind an address of the internet, it fails with [BadAnswer] when the server refuses
 */
internal fun companionViewModel(handle: SavedStateHandle, settings: Settings, folder: Path, load: suspend (url: String) -> String, listensUnseen: Boolean): CompanionViewModel {
    val store = CompanionStore(settings)
    val now = { Clock.System.now().toEpochMilliseconds() }
    return CompanionViewModel(
        handle = handle,
        store = store,
        link = ServerLink(Dispatchers.IO, store.token),
        tracker = MatchTracker(catalog, dotaMap, store.owner, store.picked, lastSignalId = (now() / 1000).toInt()),
        matchStore = MatchStore(folder / "matches.json"),
        replayStore = ReplayStore(folder / "replays"),
        recorder = MatchRecorder(folder / "records"),
        profile = MyProfile(store, ProfileStore(folder / "profile.json"), OpenDota(load), now, Dispatchers.IO),
        now = now,
        io = Dispatchers.IO,
        default = Dispatchers.Default,
        catalog = catalog,
        listensUnseen = listensUnseen,
    )
}
