package n7.ad2.games.internal.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.BackHandler
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.api.PartyState
import n7.ad2.games.api.Session
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.data.GameVO
import n7.ad2.games.internal.games.guess.GuessDay
import n7.ad2.games.internal.games.guess.GuessPlan
import n7.ad2.games.internal.leaderboard.FriendsRecords
import n7.ad2.games.internal.progress.Progress
import n7.ad2.games.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GamesScreen(viewModel: GamesViewModel, openPart: () -> Float, onGameClicked: (game: GameVO) -> Unit, onDailyClicked: () -> Unit) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val top = remember(statusBar, openPart) { TopPadding(statusBar, openPart) }
    val state = viewModel.state.collectAsState().value
    // помощь «никого не нашли» открывается поверх списка, назад - закрывает её
    var showHelp by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showHelp) { showHelp = false }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state,
            modifier = Modifier.padding(top),
            // the list comes in once the records are read: the cards do not grow under the finger
            transitionSpec = { stageChange() },
            contentKey = { it::class },
            label = "games",
        ) { targetState ->
            when (targetState) {
                GamesViewModel.State.Loading -> Unit
                is GamesViewModel.State.Data -> {
                    val data = state as? GamesViewModel.State.Data ?: targetState
                    // the list, the room and the help give way to each other by a fade
                    AnimatedContent(targetState = hubScreen(showHelp, data.party), contentKey = { it::class }, transitionSpec = { stageChange() }, label = "hub") { screen ->
                        when (screen) {
                            is HubScreen.Help -> PartyHelp(screen.party, onJoinManual = { address ->
                                showHelp = false
                                viewModel.joinManual(address)
                            })
                            // в комнате с другими игру выбирает хост, она откроется у всех сама
                            is HubScreen.Room -> PartyRoom(
                                session = screen.session,
                                games = data.games,
                                myAddress = data.party?.myAddress,
                                actions = RoomActions(onPick = viewModel::pick, onReady = viewModel::setReady, onStart = viewModel::start, onLeave = viewModel::leave),
                            )
                            HubScreen.Games -> GamesList(
                                games = data.games,
                                records = data.records,
                                progress = data.progress,
                                guess = data.guess,
                                online = data.party != null,
                                onGameClicked = onGameClicked,
                                header = {
                                    data.party?.let { party -> NearbyCard(party, onPlay = viewModel::play, onHelp = { showHelp = true }) }
                                    DailyCard(data.daily, online = data.party != null, onClick = onDailyClicked)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The room for the status bar grows while the screen comes from under the menu: [openPart] is read in the layout, nothing is built anew */
@Stable
private class TopPadding(private val statusBar: Dp, private val openPart: () -> Float) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 0.dp
    override fun calculateTopPadding() = statusBar * openPart()
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = 0.dp
    override fun calculateBottomPadding() = 0.dp
}

/** What the games tab shows: the games, the room with the players, or the help to find them */
private sealed interface HubScreen {
    data object Games : HubScreen
    data class Help(val party: PartyState) : HubScreen
    data class Room(val session: Session) : HubScreen
}

private fun hubScreen(help: Boolean, party: PartyState?): HubScreen {
    val session = party?.session
    return when {
        party == null -> HubScreen.Games
        help -> HubScreen.Help(party)
        session != null -> HubScreen.Room(session)
        else -> HubScreen.Games
    }
}

@Composable
internal fun GamesList(
    games: List<GameVO>,
    records: Map<String, FriendsRecords>,
    progress: Progress,
    guess: GuessDay,
    online: Boolean,
    onGameClicked: (game: GameVO) -> Unit,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    // not from the constraints: they change with every frame of the menu that moves the list, and it would be built anew
    val isWide = windowWidth >= TwoInRow
    Column(
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.games_title), color = AppTheme.color.textColor, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            LevelChip(progress)
        }
        header()
        // the hero of the day stands beside the challenge of the day
        val (daily, others) = games.partition { it is GameVO.Guess }
        daily.forEach { game -> BigGameCard(game, records[game.id], tilt = 0f, today = guess.outcome()) { onGameClicked(game) } }
        // the records live on the cards: mine and the place among the friends met over the network
        Text(stringResource(Res.string.games_title).uppercase(), color = AppTheme.color.textSecondaryColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
        // the games with a picture first, then two small cards in a row
        val (big, small) = others.partition { it is GameVO.Show || it is GameVO.Mid }
        CardRows(big, columns = if (isWide) 2 else 1) { index, game, cell -> BigGameCard(game, records[game.id], tilt = if (index % 2 == 0) 0f else -0.4f, cell, online) { onGameClicked(game) } }
        CardRows(small, columns = 2) { index, game, cell -> SmallGameCard(game, records[game.id], tilt = if (index % 2 == 0) 0f else 0.6f, cell) { onGameClicked(game) } }
    }
}

/** How the hero of today was named, null - not yet */
@Composable
private fun GuessDay.outcome(): String? = when {
    isSolved -> stringResource(Res.string.guess_card_solved, tries.size, GuessPlan.TRIES)
    isOver -> stringResource(Res.string.guess_card_missed)
    else -> null
}

/** From here on a large card has enough width in a half of the list */
private val TwoInRow = 632.dp

/** The cards in [columns], those beside each other are of one height */
@Composable
private fun CardRows(games: List<GameVO>, columns: Int, card: @Composable (index: Int, game: GameVO, modifier: Modifier) -> Unit) {
    games.chunked(columns).forEachIndexed { row, cells ->
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            cells.forEachIndexed { column, game -> card(row * columns + column, game, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - cells.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
