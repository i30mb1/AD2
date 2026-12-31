package n7.ad2.games.internal.games.guess

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import n7.ad2.games.api.GameIds
import n7.ad2.games.internal.games.show.currentDay
import n7.ad2.games.internal.leaderboard.SavedRecord
import n7.ad2.games.internal.leaderboard.saveRecord
import n7.ad2.games.internal.progress.GameXp
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.internal.progress.XpGain
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase

/**
 * «Кто этот герой?»: one hidden hero a day, eight tries to name him by what the named ones have in common with him.
 * The day is played once and goes on from the same try when the game is opened again; the training after it counts for nothing.
 */
class GuessViewModel internal constructor(
    private val getHeroes: GetHeroesUseCase,
    private val getGuessHero: GetGuessHeroUseCase,
    private val store: GuessStore,
    private val leaderboardSync: LeaderboardSync,
    private val leaderboardRepository: LeaderboardRepository,
    private val progressStore: ProgressStore,
    localPlayerProvider: LocalPlayerProvider,
    private val today: LocalDate = currentDay(),
    private val random: Random = Random,
) : ViewModel() {

    private val me = localPlayerProvider.localPlayer()

    private val _state = MutableStateFlow(State(today))
    internal val state: StateFlow<State> = _state.asStateFlow()

    /** The data of a hero is read from a file: what is tapped meanwhile is not a try */
    private var reading: Job = viewModelScope.launch { openDay() }

    internal fun guess(name: String) {
        val state = _state.value
        val hidden = state.hidden ?: return
        val hero = state.heroes.firstOrNull { it.name == name } ?: return
        if (state.isOver || reading.isActive || state.tries.any { it.hero.name == name }) return
        reading = viewModelScope.launch {
            val named = getGuessHero(hero).comparedTo(hidden)
            _state.update { it.copy(tries = it.tries + named) }
            if (!state.isTraining) saveDay()
        }
    }

    /** One more hero, any but the one just named: the result of the day stays on the phone */
    internal fun train() {
        val state = _state.value
        val last = state.hidden ?: return
        if (!state.isOver || reading.isActive) return
        reading = viewModelScope.launch {
            val hidden = getGuessHero(state.heroes.filter { it.name != last.name }.random(random))
            _state.value = State(today, isTraining = true, heroes = state.heroes, hidden = hidden)
        }
    }

    /** The result of the day for a chat */
    internal fun shareText(title: String): String = _state.value.run { guessShareText(title, tries, isSolved) }

    private suspend fun openDay() {
        val name = GuessPlan.hero(today)
        // right after an update of the app its database may not have the newest heroes yet
        val heroes = getHeroes().first { all -> all.any { it.name == name } }.sortedBy { it.name }
        val byName = heroes.associateBy { it.name }
        val hidden = getGuessHero(byName.getValue(name))
        val tries = store.day(today).tries.mapNotNull(byName::get).map { getGuessHero(it).comparedTo(hidden) }
        _state.update { it.copy(heroes = heroes, hidden = hidden, tries = tries, streak = store.streak().current(today)) }
    }

    private fun saveDay() {
        val state = _state.value
        store.save(GuessDay(today, state.tries.map { it.hero.name }))
        if (!state.isOver) return
        _state.update { it.copy(streak = store.streak().current(today), xp = progressStore.add(GameXp.DAILY)) }
        viewModelScope.launch {
            val score = GuessPlan.points(state.tries.size, state.isSolved)
            val record = leaderboardRepository.saveRecord(leaderboardSync, Record(me.id, me.name, GameIds.GUESS, GameMode.SOLO, score, Clock.System.now().toEpochMilliseconds()))
            // the training may have started meanwhile
            _state.update { if (it.isTraining) it else it.copy(record = record) }
        }
    }

    @Immutable
    internal data class State(
        val date: LocalDate,
        val isTraining: Boolean = false,
        /** All the heroes to name, by the alphabet */
        val heroes: List<Hero> = emptyList(),
        /** null - not read yet */
        val hidden: GuessHero? = null,
        /** The latest one is the last */
        val tries: List<GuessTry> = emptyList(),
        /** Days in a row, with today once it is over */
        val streak: Int = 0,
        /** The experience the day gave, null - not over yet, or over before the game was opened */
        val xp: XpGain? = null,
        /** The day saved as a record, null - as [xp] */
        val record: SavedRecord? = null,
    ) {
        val isSolved: Boolean get() = hidden != null && tries.lastOrNull()?.hero == hidden
        val isOver: Boolean get() = isSolved || tries.size >= GuessPlan.TRIES
    }
}
