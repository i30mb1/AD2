package n7.ad2.games.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import n7.ad2.games.api.ActiveRoom
import n7.ad2.games.api.GamesParty
import n7.ad2.games.api.NearbyPlayer
import n7.ad2.games.api.PartyState
import n7.ad2.games.internal.data.GameVO
import n7.ad2.games.internal.games.guess.GuessDay
import n7.ad2.games.internal.games.guess.GuessStore
import n7.ad2.games.internal.games.show.DailyResult
import n7.ad2.games.internal.games.show.DailyStore
import n7.ad2.games.internal.games.show.currentDay
import n7.ad2.games.internal.leaderboard.FriendsRecords
import n7.ad2.games.internal.progress.Progress
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.leaderboard.LeaderboardRepository
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player

/**
 * Список игр и игра по сети: пока список на экране, телефон виден рядом и видит других ([GamesParty]).
 * Комната с другими игроками переживает игры: после игры все возвращаются сюда, хост выбирает следующую.
 *
 * @param createParty null - по сети не играют, только соло
 */
class GamesViewModel internal constructor(
    leaderboardRepository: LeaderboardRepository,
    localPlayerProvider: LocalPlayerProvider,
    private val dailyStore: DailyStore,
    private val guessStore: GuessStore,
    private val progressStore: ProgressStore,
    createParty: ((me: Player, scope: CoroutineScope) -> GamesParty)?,
) : ViewModel() {

    private val me = localPlayerProvider.localPlayer()

    private val party: GamesParty? = createParty?.invoke(me, viewModelScope)

    // Channel, а не SharedFlow: «Ещё раз» приходит в onStart, раньше чем фрагмент начнет собирать события
    private val _openGame = Channel<OpenGame>(Channel.BUFFERED)

    /** Открыть экран игры: по сети - когда комната перешла в Playing, соло - «Ещё раз» */
    internal val openGame: Flow<OpenGame> = _openGame.receiveAsFlow()

    // соло-рекорды каждой игры для ее карточки: мой и тех, с кем играли по сети
    private val records = combine(
        GameVO.all.map { game ->
            leaderboardRepository.observe(game.id, GameMode.SOLO)
                .catch { emit(emptyList()) }
                .map { records -> game.id to FriendsRecords(records, me.id) }
        },
    ) { records -> records.toMap() }

    // вызов дня: сыгран ли сегодня и серия; обновляется, когда список снова на экране
    private val daily = MutableStateFlow(dailyCard())

    // герой дня: угадан ли сегодня; обновляется вместе с вызовом дня
    private val guess = MutableStateFlow(guessStore.day(currentDay()))

    // уровень игрока растет после игр: обновляется, когда список снова на экране
    private val progress = MutableStateFlow(progressStore.progress())

    // список показываем, когда прочитаны рекорды: карточки не растут на глазах, игроки рядом подтянутся
    internal val state: StateFlow<State> = combine(records, party?.state ?: flowOf(null), daily, guess, progress) { records, party, daily, guess, progress -> State.Data(GameVO.all, records, party, daily, guess, progress) }
        .stateIn(viewModelScope, SharingStarted.Lazily, State.Loading)

    init {
        viewModelScope.launch {
            party?.openGame?.collect { playing -> _openGame.send(OpenGame(playing.gameId, playing.mode)) }
        }
    }

    /** Список на экране: объявляемся и ищем игроков; вернулись с «Ещё раз» - выбираем ту же игру */
    internal fun setVisible(visible: Boolean) {
        party?.setVisible(visible)
        if (!visible) return
        daily.value = dailyCard()
        guess.value = guessStore.day(currentDay())
        progress.value = progressStore.progress()
        val rematch = ActiveRoom.takeRematch() ?: return
        if (rematch.mode == GameMode.SOLO) _openGame.trySend(OpenGame(rematch.gameId, GameMode.SOLO)) else party?.rematch(rematch)
    }

    /** What the player let: to find the others without a common Wi-Fi and to speak to them in it */
    fun onPermissions(wifiDirect: Boolean, localNetwork: Boolean) {
        party?.onPermissions(wifiDirect, localNetwork)
    }

    internal fun play(player: NearbyPlayer) {
        party?.play(player)
    }

    /** @param address "ip:port" */
    internal fun joinManual(address: String) {
        party?.joinManual(address)
    }

    /** Хост выбирает игру комнаты */
    internal fun pick(gameId: String, mode: GameMode) {
        party?.pick(gameId, mode)
    }

    /** Гость готов или нет к выбранной игре */
    internal fun setReady(ready: Boolean) {
        party?.setReady(ready)
    }

    /** Хост запускает игру, когда готовы все */
    internal fun start() {
        party?.start()
    }

    internal fun leave() {
        party?.leave()
    }

    override fun onCleared() {
        party?.release()
    }

    private fun dailyCard(): DailyCard {
        val today = currentDay()
        return DailyCard(today, dailyStore.result(today), dailyStore.streak().current(today))
    }

    internal data class OpenGame(val gameId: String, val mode: GameMode)

    /** [result] null - today's challenge is not played yet */
    internal data class DailyCard(val date: LocalDate, val result: DailyResult?, val streak: Int)

    internal sealed class State {
        data object Loading : State()

        data class Data(val games: List<GameVO>, val records: Map<String, FriendsRecords>, val party: PartyState?, val daily: DailyCard, val guess: GuessDay, val progress: Progress) : State()
    }
}
