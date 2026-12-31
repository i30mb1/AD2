package n7.ad2.games.internal.games.guess

import com.google.common.truth.Truth.assertThat
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import n7.ad2.games.api.GameIds
import n7.ad2.games.internal.data.MapSettings
import n7.ad2.games.internal.leaderboard.SettingsRecords
import n7.ad2.games.internal.progress.GameXp
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
internal class GuessViewModelTest {

    private val day = LocalDate(2026, 12, 31)
    private val hidden = GuessPlan.hero(day)
    private val others = GuessPlan.heroes.filter { it != hidden }

    // the phone: it outlives the screen
    private val settings = MapSettings()
    private val progress = ProgressStore(MapSettings())
    private val records = SettingsRecords(MapSettings())
    private var lists = listOf(GuessPlan.heroes)
    private var reading = CompletableDeferred(Unit)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the tries of today are there when the game is opened again`() {
        open().run { others.take(3).forEach(::guess) }

        val again = open().state.value

        assertThat(again.tries.map { it.hero.name }).isEqualTo(others.take(3))
        assertThat(again.isOver).isFalse()
        assertThat(open(day.plus(1, DateTimeUnit.DAY)).state.value.tries).isEmpty()
    }

    @Test
    fun `the hero named ends the day with the record, the streak and the points of a daily game`() {
        val game = open()
        game.guess(others.first())
        game.guess(hidden)

        val end = game.state.value
        assertThat(end.isSolved).isTrue()
        assertThat(end.streak).isEqualTo(1)
        assertThat(end.xp?.points).isEqualTo(GameXp.DAILY)
        assertThat(end.record?.isNew).isTrue()
        assertThat(records().single().score).isEqualTo(700)
        assertThat(progress.progress().xp).isEqualTo(GameXp.DAILY)
    }

    @Test
    fun `the day is played once`() {
        open().guess(hidden)

        val again = open()
        again.guess(others.first())

        assertThat(again.state.value.isSolved).isTrue()
        assertThat(again.state.value.tries).hasSize(1)
        assertThat(again.state.value.streak).isEqualTo(1)
        assertThat(progress.progress().xp).isEqualTo(GameXp.DAILY)
    }

    @Test
    fun `eight tries without the hero end the day too, without a record`() {
        val game = open()
        others.take(9).forEach(game::guess)

        val end = game.state.value
        assertThat(end.tries).hasSize(8)
        assertThat(end.isOver).isTrue()
        assertThat(end.isSolved).isFalse()
        assertThat(end.hidden?.name).isEqualTo(hidden)
        assertThat(end.streak).isEqualTo(1)
        assertThat(records()).isEmpty()
    }

    @Test
    fun `the streak grows on the next day`() {
        open().guess(hidden)
        val tomorrow = day.plus(1, DateTimeUnit.DAY)

        val next = open(tomorrow).also { it.guess(GuessPlan.hero(tomorrow)) }

        assertThat(next.state.value.streak).isEqualTo(2)
    }

    @Test
    fun `a hero is named once and only one at a time`() {
        val game = open()
        game.guess(others[0])
        game.guess(others[0])
        game.guess("Nobody")
        assertThat(game.state.value.tries).hasSize(1)

        reading = CompletableDeferred()
        game.guess(others[1])
        game.guess(others[2])
        reading.complete(Unit)
        assertThat(game.state.value.tries.map { it.hero.name }).isEqualTo(others.take(2))
    }

    @Test
    fun `the training starts after the day, has other heroes and counts for nothing`() {
        val game = open()
        game.train()
        assertThat(game.state.value.isTraining).isFalse()
        game.guess(hidden)

        val seen = List(40) {
            game.train()
            val round = game.state.value
            assertThat(round.isTraining).isTrue()
            assertThat(round.tries).isEmpty()
            val name = checkNotNull(round.hidden).name
            game.guess(name)
            assertThat(game.state.value.isSolved).isTrue()
            assertThat(game.state.value.xp).isNull()
            assertThat(game.state.value.record).isNull()
            name
        }

        assertThat(seen.first()).isNotEqualTo(hidden)
        assertThat(seen.zipWithNext().none { (one, next) -> one == next }).isTrue()
        assertThat(progress.progress().xp).isEqualTo(GameXp.DAILY)
        assertThat(records().single().score).isEqualTo(800)
        // the result of the day is still there
        assertThat(open().state.value.tries.map { it.hero.name }).containsExactly(hidden)
    }

    @Test
    fun `a hero that has another name after an update does not break the day`() {
        open().guess(others[0])
        lists = listOf(GuessPlan.heroes - others[0])

        assertThat(open().run { guess(others[1]); state.value.tries.map { it.hero.name } }).containsExactly(others[1])
    }

    @Test
    fun `the hidden hero is waited for while the database fills after an update`() {
        lists = listOf(emptyList(), others, GuessPlan.heroes)

        assertThat(open().state.value.hidden?.name).isEqualTo(hidden)
    }

    @Test
    fun `a broken text in the phone is a day not played yet`() {
        listOf("", "garbage", "2026-13-01;Axe", "2026-12-31").forEach { text ->
            assertThat(GuessStore(MapSettings("day" to text)).day(day)).isEqualTo(GuessDay(day))
        }
    }

    private fun records(): List<Record> = runBlocking { records.observe(GameIds.GUESS, GameMode.SOLO).first() }

    private fun open(date: LocalDate = day) = GuessViewModel(
        getHeroes = object : GetHeroesUseCase {
            override fun invoke(): Flow<List<Hero>> = flowOf(*lists.map { names -> names.map { Hero(it, avatarUrl = "", viewedByUser = false, mainAttr = "") } }.toTypedArray())
        },
        getGuessHero = GetGuessHeroUseCase(
            object : GetHeroDescriptionUseCase {
                override fun invoke(name: String): Flow<HeroDescription> = flow {
                    reading.await()
                    emit(HeroDescription(name = name))
                }
            },
        ),
        store = GuessStore(settings),
        leaderboardSync = LeaderboardSync(records, GlobalScope),
        leaderboardRepository = records,
        progressStore = progress,
        localPlayerProvider = object : LocalPlayerProvider {
            override fun localPlayer() = Player("me", "Me")
        },
        today = date,
        random = Random(7),
    )
}
