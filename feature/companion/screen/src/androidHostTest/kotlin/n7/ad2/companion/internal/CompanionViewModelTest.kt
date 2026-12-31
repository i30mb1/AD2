package n7.ad2.companion.internal

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.MatchTracker
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.engine.ResourceCatalog
import n7.ad2.companion.engine.dotaMap
import n7.ad2.companion.internal.CompanionState.Setup.Step
import n7.ad2.companion.internal.data.CompanionStore
import n7.ad2.companion.internal.data.MatchRecorder
import n7.ad2.companion.internal.data.MatchStore
import n7.ad2.companion.internal.data.OpenDota
import n7.ad2.companion.internal.data.PreferencesSettings
import n7.ad2.companion.internal.data.ProfileStore
import n7.ad2.companion.internal.data.ReplayStore
import n7.ad2.companion.server.GsiServer.Event
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
internal class CompanionViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule val folder = TemporaryFolder()

    private val preferences = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("companion", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = CompanionStore(PreferencesSettings(preferences))
    private val link = FakeLink()
    private val handle = SavedStateHandle()
    private val matchStore get() = MatchStore(folder.root.toOkioPath() / "matches.json")
    private val jobs = mutableListOf<Job>()
    private val asked = mutableListOf<String>()

    private fun askOpenDota(url: String): String {
        asked += url
        return if (url.endsWith("/wl")) """{"win":3,"lose":1}""" else if (url.contains("/matches") || url.endsWith("/heroes")) "[]" else "{}"
    }

    private fun TestScope.viewModel(hasPermission: Boolean = true, listensUnseen: Boolean = true): CompanionViewModel {
        val viewModel = CompanionViewModel(
            handle = handle,
            store = store,
            link = link,
            tracker = MatchTracker(CATALOG, dotaMap, store.owner, store.picked),
            matchStore = matchStore,
            replayStore = ReplayStore(folder.root.toOkioPath() / "replays"),
            recorder = MatchRecorder(folder.root.toOkioPath() / "records"),
            profile = MyProfile(store, ProfileStore(folder.root.toOkioPath() / "profile.json"), OpenDota(::askOpenDota), now = { START + currentTime }, dispatcher),
            now = { START + currentTime },
            io = dispatcher,
            default = dispatcher,
            catalog = CATALOG,
            listensUnseen = listensUnseen,
        )
        viewModel.onPermission(hasPermission)
        jobs += launch { viewModel.keepFresh() }
        runCurrent()
        return viewModel
    }

    private suspend fun TestScope.send(event: Event) {
        link.events.emit(event)
        runCurrent()
    }

    private suspend fun TestScope.packet(clock: Int, state: String = "GAME_IN_PROGRESS", id: String = "77", winner: String = "none", account: String = "me") {
        val map = """{"name":"start","matchid":"$id","game_time":${clock + 100},"clock_time":$clock,"game_state":"DOTA_GAMERULES_STATE_$state","win_team":"$winner"}"""
        val player = """{"accountid":"$account","name":"Secret","activity":"playing","team_name":"radiant","gold":700,"kills":3}"""
        val hero = """{"name":"npc_dota_hero_axe","xpos":-7000,"ypos":-6500,"alive":true,"health_percent":100}"""
        send(Event.Packet("""{"map":$map,"player":$player,"hero":$hero}"""))
    }

    /** The endless work of the screen is stopped at the end, the test would wait for it. */
    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        Dispatchers.setMain(dispatcher)
        try {
            body()
        } finally {
            jobs.forEach(Job::cancel)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a newcomer looks around and the phone does not listen`() = test {
        assertThat(viewModel().state.value).isEqualTo(CompanionState.Intro)
        assertThat(link.startedWith).isNull()
    }

    @Test
    fun `connecting goes by itself from the page to the first packet`() = test {
        val viewModel = viewModel()
        viewModel.connect()
        runCurrent()
        assertThat(link.startedWith).isEqualTo(3000)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.PAGE, "192.168.1.15:3000"))
        send(Event.PageOpened)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.FILE, "192.168.1.15:3000"))
        send(Event.FileTaken("192.168.1.15:3000"))
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.DOTA, "192.168.1.15:3000"))
        send(MENU)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Ready(isDotaAround = true))
        viewModel.leaveSetup()
        runCurrent()
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Home(emptyList(), isAddressOld = false, isDotaAround = true, Reminders()))
        assertThat(store.isConnectedBefore).isTrue()
    }

    @Test
    fun `Dota with an old file is told about until a new file is taken`() = test {
        val viewModel = viewModel()
        viewModel.connect()
        send(Event.OldFile)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.PAGE, "192.168.1.15:3000"))
        send(Event.FileTaken("192.168.1.15:3000"))
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.DOTA, "192.168.1.15:3000"))
        send(Event.OldFile)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.DOTA, "192.168.1.15:3000", isFileOld = true))
        send(Event.FileTaken("192.168.1.15:3000"))
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Setup(Step.DOTA, "192.168.1.15:3000"))
    }

    @Test
    fun `nobody has to press the button when the match is already on`() = test {
        val viewModel = viewModel()
        viewModel.connect()
        packet(clock = 10)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Ready(isDotaAround = true))
        advanceTimeBy(8_000)
        packet(clock = 18)
        assertThat(viewModel.state.value).isInstanceOf(CompanionState.Live::class.java)
    }

    @Test
    fun `the step survives the death of the app and back leaves connecting`() = test {
        viewModel().connect()
        send(Event.PageOpened)
        val restored = viewModel()
        assertThat(restored.state.value).isEqualTo(CompanionState.Setup(Step.FILE, "192.168.1.15:3000"))
        assertThat(restored.leaveSetup()).isTrue()
        runCurrent()
        assertThat(restored.state.value).isEqualTo(CompanionState.Intro)
        assertThat(restored.leaveSetup()).isFalse()
    }

    @Test
    fun `without the permission it is asked for and the phone does not listen`() = test {
        val viewModel = viewModel(hasPermission = false)
        viewModel.connect()
        runCurrent()
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Allow(isBlocked = false))
        assertThat(link.startedWith).isNull()
        viewModel.onPermission(isGranted = false, isBlocked = true)
        viewModel.onPermission(isGranted = false)
        runCurrent()
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Allow(isBlocked = true))
        viewModel.onPermission(isGranted = true)
        runCurrent()
        assertThat(link.startedWith).isEqualTo(3000)
    }

    @Test
    fun `where the system closes the port of a hidden app it is closed before that and opened again on return`() = test {
        store.isConnectedBefore = true
        store.sentAddress = "192.168.1.15:3002"
        val viewModel = viewModel(listensUnseen = false)
        assertThat(link.port.value).isEqualTo(3002)

        jobs.forEach(Job::cancel)
        viewModel.onHidden()
        runCurrent()
        assertThat(link.port.value).isNull()

        jobs += launch { viewModel.keepFresh() }
        runCurrent()
        assertThat(link.port.value).isEqualTo(3002)
    }

    @Test
    fun `where the port stays a hidden app goes on listening`() = test {
        store.isConnectedBefore = true
        viewModel().onHidden()
        runCurrent()
        assertThat(link.port.value).isEqualTo(3000)
    }

    @Test
    fun `listens on the port Dota knows and notices a new address`() = test {
        store.isConnectedBefore = true
        store.sentAddress = "192.168.1.15:3002"
        val viewModel = viewModel()
        assertThat(link.startedWith).isEqualTo(3002)
        assertThat((viewModel.state.value as CompanionState.Home).isAddressOld).isFalse()
        link.host = "192.168.1.20"
        advanceTimeBy(3_001)
        assertThat((viewModel.state.value as CompanionState.Home).isAddressOld).isTrue()
        link.host = null
        advanceTimeBy(3_001)
        assertThat((viewModel.state.value as CompanionState.Home).isOffline).isTrue()
    }

    @Test
    fun `a match opens by itself, goes silent and ends in the list`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        packet(clock = 10)
        assertThat(viewModel.state.value).isInstanceOf(CompanionState.Live::class.java)
        advanceTimeBy(20_500)
        assertThat(viewModel.state.value).isEqualTo(CompanionState.Lost)
        packet(clock = 31)
        assertThat(viewModel.state.value).isInstanceOf(CompanionState.Live::class.java)
        packet(clock = 32, state = "POST_GAME", winner = "radiant")
        val home = viewModel.state.value as CompanionState.Home
        assertThat(home.matches.single().summary.isWin).isTrue()
        assertThat(matchStore.read()).isEqualTo(home.matches)
        // the same result comes again and again while the player looks at it
        advanceTimeBy(70_000)
        packet(clock = 32, state = "POST_GAME", winner = "radiant")
        assertThat((viewModel.state.value as CompanionState.Home).matches).isEqualTo(home.matches)
    }

    @Test
    fun `after the end its page opens and the story of the match is read from the recording`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        packet(clock = 10)
        packet(clock = 11, state = "POST_GAME", winner = "dire")
        runCurrent()
        val home = viewModel.state.value as CompanionState.Home
        assertThat(home.justPlayed).isEqualTo("77")
        assertThat(home.matches.single().story).isEqualTo(MatchStory(emptyList(), emptyList(), isRadiant = true, isTurbo = false, isWhole = true, until = 10))
        assertThat(home.untold).isEmpty()
        assertThat(matchStore.read()).isEqualTo(home.matches)
        viewModel.onJustPlayedShown()
        runCurrent()
        assertThat((viewModel.state.value as CompanionState.Home).justPlayed).isNull()
    }

    @Test
    fun `nobody has seen the page and the next game has begun - it does not open any more`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        packet(clock = 10)
        packet(clock = 11, state = "POST_GAME", winner = "dire")
        packet(clock = 10, id = "0")
        packet(clock = 11, id = "0", state = "POST_GAME", winner = "dire")
        assertThat((viewModel.state.value as CompanionState.Home).justPlayed).isNull()
    }

    @Test
    fun `a match that was played before the stories gets its own`() = test {
        store.isConnectedBefore = true
        val first = viewModel()
        repeat(MatchRecorder.FLUSH_EVERY) { packet(clock = 400 + it) }
        first.onHidden()
        jobs.forEach(Job::cancel)
        first.viewModelScope.cancel()
        assertThat(matchStore.read().single().story).isNull()

        val home = viewModel().state.value as CompanionState.Home
        assertThat(home.matches.single().story).isNotNull()
        assertThat(home.justPlayed).isNull()
    }

    @Test
    fun `the map of a match comes to its page, when the recording is read a little later as well`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        repeat(MatchRecorder.FLUSH_EVERY) { packet(clock = 400 + it) }
        send(MENU)
        viewModel.onHidden()
        viewModel.onMatchOpened("77")
        runCurrent()
        assertThat((viewModel.state.value as CompanionState.Home).replay).isEqualTo(OpenReplay("77", null))
        packet(clock = 500, state = "POST_GAME", winner = "dire")
        val replay = (viewModel.state.value as CompanionState.Home).replay!!.replay!!
        assertThat(replay.from to replay.until).isEqualTo(400 to 424)

        // the phone is turned and the page asks again
        viewModel.onMatchOpened("77")
        runCurrent()
        assertThat((viewModel.state.value as CompanionState.Home).replay!!.replay).isSameInstanceAs(replay)
    }

    @Test
    fun `the screen with the result does not begin the map of the match anew`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        repeat(MatchRecorder.FLUSH_EVERY) { packet(clock = 400 + it) }
        packet(clock = 500, state = "POST_GAME", winner = "dire")
        viewModel.onMatchOpened("77")
        runCurrent()
        val replay = (viewModel.state.value as CompanionState.Home).replay!!.replay!!
        packet(clock = 510, state = "POST_GAME", winner = "dire")
        viewModel.onHidden()
        runCurrent()
        assertThat(matchStore.read().single().summary.durationSeconds).isEqualTo(510)
        assertThat((viewModel.state.value as CompanionState.Home).replay!!.replay).isSameInstanceAs(replay)
    }

    @Test
    fun `a story that is known is not told again from what is left of the recording`() = test {
        store.isConnectedBefore = true
        val first = viewModel()
        repeat(MatchRecorder.FLUSH_EVERY) { packet(clock = 400 + it) }
        first.onHidden()
        jobs.forEach(Job::cancel)
        first.viewModelScope.cancel()
        val story = MatchStory(emptyList(), emptyList(), isRadiant = true, isTurbo = false, isWhole = true, until = 424)
        matchStore.addStory("77", story)

        val viewModel = viewModel()
        assertThat((viewModel.state.value as CompanionState.Home).matches.single().story).isEqualTo(story)
        viewModel.onMatchOpened("77")
        runCurrent()
        assertThat((viewModel.state.value as CompanionState.Home).replay!!.replay).isNotNull()
    }

    @Test
    fun `two results in a row are both kept`() = test {
        store.isConnectedBefore = true
        viewModel()
        packet(clock = 900, id = "1", state = "POST_GAME", winner = "radiant")
        packet(clock = 900, id = "2", state = "POST_GAME", winner = "dire")
        assertThat(matchStore.read().map { it.summary.matchId }).containsExactly("1", "2")
    }

    @Test
    fun `a match that was left is kept from the fifth minute on`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        packet(clock = 299)
        viewModel.onHidden()
        assertThat(matchStore.read()).isEmpty()
        packet(clock = 300)
        viewModel.onHidden()
        assertThat(matchStore.read().single().summary.isWin).isNull()
    }

    @Test
    fun `the packets are kept without the name of the player`() = test {
        store.isConnectedBefore = true
        viewModel()
        packet(clock = 10)
        packet(clock = 11, state = "POST_GAME", winner = "dire")
        val record = folder.root.resolve("records").listFiles()!!.single()
        val text = GZIPInputStream(record.inputStream()).bufferedReader().readText()
        assertThat(text).contains("npc_dota_hero_axe")
        assertThat(text).doesNotContain("Secret")
        assertThat(text).doesNotContain("accountid")
    }

    @Test
    fun `a match of somebody else on this computer is not in the list until the phone is connected again`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        packet(clock = 10, id = "1")
        assertThat(store.owner).isEqualTo("me")
        packet(clock = 900, id = "2", state = "POST_GAME", winner = "dire", account = "brother")
        assertThat(matchStore.read()).isEmpty()
        viewModel.connect()
        packet(clock = 900, id = "3", state = "POST_GAME", winner = "dire", account = "brother")
        assertThat(matchStore.read().map { it.summary.matchId }).containsExactly("3")
    }

    @Test
    fun `the picked item is not lost when the section is left for a moment`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        packet(clock = 10)
        viewModel.onGoalPicked("butterfly")
        jobs.forEach(Job::cancel)
        viewModel.viewModelScope.cancel()

        val next = viewModel()
        send(MENU)
        packet(clock = 60)
        val plate = (next.state.value as CompanionState.Live).live.match?.plate as Plate.Goal
        assertThat(plate.item.valve).isEqualTo("butterfly")
    }

    @Test
    fun `the file is given only while the phone is being connected`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        assertThat(link.isFileGiven).isFalse()
        viewModel.connect()
        assertThat(link.isFileGiven).isTrue()
        assertThat(viewModel().state.value).isInstanceOf(CompanionState.Setup::class.java)
        assertThat(link.isFileGiven).isTrue()
        viewModel.leaveSetup()
        assertThat(link.isFileGiven).isFalse()
    }

    @Test
    fun `switches are remembered`() = test {
        assertThat(CompanionStore(PreferencesSettings(preferences)).reminders).isEqualTo(Reminders())
        viewModel().onRemindersChanged(Reminders(isRuneOn = false, areKeysOn = false, isVoiceOn = true))
        assertThat(CompanionStore(PreferencesSettings(preferences)).reminders).isEqualTo(Reminders(isRuneOn = false, isTeleportOn = true, areKeysOn = false, isVoiceOn = true))
    }

    private val CompanionViewModel.profile get() = (state.value as CompanionState.Home).profile

    @Test
    fun `nothing goes to OpenDota until the player agrees`() = test {
        store.isConnectedBefore = true
        val viewModel = viewModel()
        assertThat(viewModel.profile).isEqualTo(ProfileState.Asked(null))
        packet(clock = 900, id = "3", state = "POST_GAME", winner = "dire", account = "302214028")
        send(MENU)
        viewModel.onProfileShown()
        runCurrent()
        assertThat(viewModel.profile).isEqualTo(ProfileState.Asked("302214028"))
        assertThat(asked).isEmpty()

        viewModel.onProfileAgreed("302214028")
        runCurrent()
        assertThat(asked).hasSize(4)
        assertThat((viewModel.profile as ProfileState.Agreed).profile?.games).isEqualTo(4)
        viewModel.onProfileShown()
        runCurrent()
        assertThat(asked).hasSize(4)

        viewModel.onProfileForgotten()
        runCurrent()
        assertThat(viewModel.profile).isEqualTo(ProfileState.Asked("302214028"))
        assertThat(folder.root.resolve("profile.json").exists()).isFalse()
    }

    @Test
    fun `another account plays after a new connection - its number is not sent without a word`() = test {
        store.isConnectedBefore = true
        store.owner = "302214028"
        val viewModel = viewModel()
        viewModel.onProfileAgreed("302214028")
        runCurrent()
        viewModel.connect()
        packet(clock = 900, id = "3", state = "POST_GAME", winner = "dire", account = "77")
        viewModel.leaveSetup()
        send(MENU)
        asked.clear()
        advanceTimeBy(20 * 60_000)
        viewModel.onProfileShown()
        runCurrent()
        assertThat(viewModel.profile).isEqualTo(ProfileState.Asked("77"))
        assertThat(asked).isEmpty()
    }

    @Test
    fun `the key is made once`() {
        assertThat(store.token).matches("[0-9a-f]{32}")
        assertThat(CompanionStore(PreferencesSettings(preferences)).token).isEqualTo(store.token)
    }

    private companion object {
        const val START = 1_000_000L
        val MENU = Event.Packet("""{"provider":{},"player":{}}""")
        val CATALOG = ResourceCatalog()
    }
}

private class FakeLink : DotaLink {
    var host: String? = "192.168.1.15"
    var startedWith: Int? = null
    override var isFileGiven = false
    override val events = MutableSharedFlow<Event>()
    override val port = MutableStateFlow<Int?>(null)
    override fun start(preferredPort: Int) {
        startedWith = preferredPort
        port.value = preferredPort
    }

    override fun stop() {
        port.value = null
    }

    override fun findHost(): String? = host
}
