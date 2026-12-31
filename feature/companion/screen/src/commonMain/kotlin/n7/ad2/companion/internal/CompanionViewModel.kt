package n7.ad2.companion.internal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.GsiParser
import n7.ad2.companion.engine.Link
import n7.ad2.companion.engine.MatchSummary
import n7.ad2.companion.engine.MatchTracker
import n7.ad2.companion.engine.PacketTrimmer
import n7.ad2.companion.engine.ReplayTeller
import n7.ad2.companion.engine.StoryTeller
import n7.ad2.companion.internal.CompanionState.Setup.Step
import n7.ad2.companion.internal.data.CompanionStore
import n7.ad2.companion.internal.data.MatchRecorder
import n7.ad2.companion.internal.data.MatchStore
import n7.ad2.companion.internal.data.ReplayStore
import n7.ad2.companion.server.GsiServer

/** Listens to Dota while "My match" is open and turns what it says into the screen. */
class CompanionViewModel internal constructor(
    private val handle: SavedStateHandle,
    private val store: CompanionStore,
    private val link: DotaLink,
    private val tracker: MatchTracker,
    private val matchStore: MatchStore,
    private val replayStore: ReplayStore,
    private val recorder: MatchRecorder,
    private val profile: MyProfile,
    private val now: () -> Long,
    private val io: CoroutineDispatcher,
    private val default: CoroutineDispatcher,
    internal val catalog: Catalog,
    /** False where the system may close the port of an app that is not on the screen without a word. */
    private val listensUnseen: Boolean,
) : ViewModel() {

    private companion object {
        const val KEY_STEP = "step"

        /** Matches with bots have no number. */
        const val NO_ID = "0"
        const val READY_STAYS = 8_000L
        const val SAVE_EVERY = 60_000L

        /** Seconds. A match left in the first minutes is not worth a line in the list. */
        const val WORTH_KEEPING = 300
        val TICK = 250.milliseconds
        val ADDRESS_EVERY = 3_000.milliseconds
    }

    private val connection = MutableStateFlow(
        Connection(
            sentAddress = store.sentAddress,
            isConnectedBefore = store.isConnectedBefore,
            setupStep = handle.get<String>(KEY_STEP)?.let(Step::valueOf),
        ),
    )
    private val live = MutableStateFlow(tracker.state)
    private val matches = MutableStateFlow(matchStore.read())
    private val reminders = MutableStateFlow(store.reminders)

    internal val state: StateFlow<CompanionState> = combine(connection, live, matches, reminders, profile.state, ::companionState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, companionState(connection.value, live.value, matches.value, reminders.value, profile.state.value))

    private var lastPacketAt: Long? = null
    private var readyAt = 0L
    private var saved: MatchSummary? = null
    private var savedAt = 0L

    init {
        applyReminders(store.reminders)
        link.isFileGiven = connection.value.setupStep != null
        // read beforehand: the first packet and the first picture do not wait for the file then
        viewModelScope.launch(io) { catalog.goals }
        viewModelScope.launch { link.events.collect(::onEvent) }
        // the app was closed before the end of a match, or the match is older than the stories and the replays
        tellStories(matches.value.filter { it.story == null || !replayStore.has(it.summary.matchId) }.map { it.summary.matchId })
    }

    /** What goes on by itself while the screen is visible: the timers between packets and the address of the phone. */
    suspend fun keepFresh(): Unit = coroutineScope {
        launch {
            while (true) {
                listen()
                findAddress()
                delay(ADDRESS_EVERY)
            }
        }
        while (true) {
            if (tracker.state.match != null) live.value = tracker.onTick(now())
            connection.update { it.copy(silence = lastPacketAt?.let { at -> now() - at }) }
            delay(TICK)
        }
    }

    /** @param isBlocked null - nobody asked the system now, what was known stays */
    fun onPermission(isGranted: Boolean, isBlocked: Boolean? = null) {
        connection.update { it.copy(hasPermission = isGranted, isPermissionBlocked = !isGranted && (isBlocked ?: it.isPermissionBlocked)) }
        listen()
    }

    fun connect() {
        setOwner(null)
        tracker.forgetOwner()
        onJustPlayedShown()
        setStep(Step.PAGE)
        listen()
    }

    internal val isSettingUp: Flow<Boolean> = connection.map { it.setupStep != null }.distinctUntilChanged()

    /** @return false when there is nothing to leave but the whole section */
    fun leaveSetup(): Boolean {
        if (connection.value.setupStep == null) return false
        setStep(null)
        return true
    }

    fun onJustPlayedShown() {
        connection.update { it.copy(justPlayed = null) }
    }

    /** The page comes back after a rotation: what it has stays the same, so the map stays where it was. */
    fun onMatchOpened(matchId: String) {
        if (connection.value.replay?.run { this.matchId == matchId && replay != null } != true) readReplay(matchId)
    }

    private fun readReplay(matchId: String) {
        viewModelScope.launch {
            val replay = withContext(io) { replayStore.read(matchId) }
            connection.update { it.copy(replay = OpenReplay(matchId, replay)) }
        }
    }

    fun onUltimateSeen(valve: String) {
        live.value = tracker.markUltimate(valve, now())
    }

    fun onGoalPicked(valve: String) {
        live.value = tracker.pickGoal(valve, now())
        store.picked = tracker.lastPick
    }

    internal fun onRemindersChanged(reminders: Reminders) {
        store.reminders = reminders
        this.reminders.value = reminders
        applyReminders(reminders)
    }

    internal fun onProfileAgreed(number: String) {
        profile.agree(number)
        onProfileShown()
    }

    /** The statistics are on the screen: it is time to ask for newer ones, if they are old. */
    internal fun onProfileShown() {
        viewModelScope.launch { profile.refresh() }
    }

    internal fun onProfileForgotten() = profile.forget()

    /** The app may not come back after it is left. If it does, [keepFresh] listens again. */
    fun onHidden() {
        saveMatch()
        if (!listensUnseen) link.stop()
    }

    private fun saveMatch() {
        save(live.value.summary ?: return, lastPacketAt ?: return)
    }

    override fun onCleared() {
        link.stop()
        saveMatch()
        recorder.finish()
    }

    /** Newcomers only look around: the phone does not listen before they ask for it. */
    private fun listen() {
        val connection = connection.value
        if (connection.hasPermission && (connection.isConnectedBefore || connection.setupStep != null)) link.start(preferredPort)
    }

    /** The port Dota knows. */
    private val preferredPort get() = connection.value.sentAddress?.substringAfterLast(':')?.toIntOrNull() ?: GsiServer.DEFAULT_PORT

    private suspend fun findAddress() {
        val host = withContext(io) { link.findHost() }
        connection.update { it.copy(address = host?.let { host -> "$host:${link.port.value ?: preferredPort}" }, isAddressKnown = true) }
    }

    private suspend fun onEvent(event: GsiServer.Event) {
        when (event) {
            GsiServer.Event.PageOpened -> if (connection.value.setupStep == Step.PAGE) setStep(Step.FILE)
            is GsiServer.Event.FileTaken -> {
                store.sentAddress = event.address
                connection.update { it.copy(sentAddress = event.address, isFileOld = false) }
                if (connection.value.setupStep != null) setStep(Step.DOTA)
            }
            is GsiServer.Event.Packet -> onPacket(event.json)
            GsiServer.Event.OldFile -> connection.update { it.copy(isFileOld = it.setupStep == Step.DOTA) }
        }
    }

    private suspend fun onPacket(json: String) {
        val packet = withContext(default) { GsiParser.parse(json) } ?: return
        val now = this.now()
        val state = tracker.onPacket(packet, now)
        lastPacketAt = now
        if (state.match != null) onJustPlayedShown()
        live.value = state
        onHeard(now)
        val matchId = packet.map?.matchId
        withContext(io) {
            if (state.match != null && matchId != null && matchId != NO_ID) {
                PacketTrimmer.trim(json)?.let { recorder.write(matchId, now, it) }
            } else if (state.link == Link.IDLE) {
                recorder.close()
            }
        }
        val summary = state.summary ?: return
        val isNews = summary.isFinished && !isEndSaved(summary.matchId)
        if (isNews || now - savedAt >= SAVE_EVERY) save(summary, now)
        if (isNews) connection.update { it.copy(justPlayed = summary.matchId) }
    }

    private fun onHeard(now: Long) {
        if (!store.isConnectedBefore) store.isConnectedBefore = true
        if (store.owner != tracker.owner) setOwner(tracker.owner)
        if (store.picked != tracker.lastPick) store.picked = tracker.lastPick
        val known = connection.value
        if (known.setupStep != null && !known.isReadyShown) {
            readyAt = now
            connection.update { it.copy(isReadyShown = true) }
        } else if (known.isReadyShown && live.value.match != null && now - readyAt >= READY_STAYS) {
            // the phone lies on the table and nobody will press the button
            setStep(null)
        }
        connection.update { it.copy(isConnectedBefore = true, silence = 0, isFileOld = false) }
    }

    private fun setOwner(owner: String?) {
        store.owner = owner
        profile.onOwnerChanged()
    }

    private fun setStep(step: Step?) {
        handle[KEY_STEP] = step?.name
        link.isFileGiven = step != null
        connection.update { it.copy(setupStep = step, isReadyShown = false, isFileOld = false) }
    }

    private fun save(summary: MatchSummary, at: Long) {
        if (summary == saved || !summary.isFinished && summary.durationSeconds < WORTH_KEEPING) return
        // while the result is on the screen of Dota the summary still changes, the recording does not
        val isOver = summary.isFinished && !isEndSaved(summary.matchId)
        saved = summary
        savedAt = at
        matches.value = matchStore.save(PlayedMatch(summary, at))
        if (isOver) tellStories(listOf(summary.matchId))
    }

    private fun isEndSaved(matchId: String) = saved?.matchId == matchId && saved?.isFinished == true

    private fun tellStories(matchIds: List<String>) {
        // a story that is known stays: the first files of its recording may be deleted already, only the map is made
        val told = matches.value.filter { it.story != null }.map { it.summary.matchId }
        connection.update { it.copy(untold = it.untold + matchIds - told) }
        viewModelScope.launch {
            matchIds.forEach { matchId ->
                tellStory(matchId, isTold = matchId in told)
                connection.update { it.copy(untold = it.untold - matchId) }
            }
        }
    }

    /** Goes through the recording of the match, it takes a few seconds. */
    private suspend fun tellStory(matchId: String, isTold: Boolean) {
        withContext(io) {
            val storyTeller = StoryTeller(catalog)
            val replayTeller = ReplayTeller(catalog)
            recorder.read(matchId) { at, packet ->
                ensureActive()
                GsiParser.parse(packet)?.let {
                    storyTeller.add(it, at)
                    replayTeller.add(it)
                }
            }
            val isWin = matches.value.firstOrNull { it.summary.matchId == matchId }?.summary?.isWin
            replayTeller.tell(isWin)?.let { replayStore.save(matchId, it) }
            if (!isTold) storyTeller.tell()?.let { matches.value = matchStore.addStory(matchId, it) }
        }
        // its page may be open already
        if (connection.value.replay?.matchId == matchId) readReplay(matchId)
    }

    private fun applyReminders(reminders: Reminders) = tracker.setSignals(isRuneOn = reminders.isRuneOn, isTeleportOn = reminders.isTeleportOn)
}
