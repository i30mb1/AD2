package n7.ad2.tournaments.internal.match

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.LoadingScreen
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.tournaments.domain.model.DetailsTeam
import n7.ad2.tournaments.domain.model.DraftHero
import n7.ad2.tournaments.domain.model.Forecast
import n7.ad2.tournaments.domain.model.GameMap
import n7.ad2.tournaments.domain.model.MapPlayer
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.internal.LiveBadge
import n7.ad2.tournaments.internal.TeamLogo
import n7.ad2.tournaments.resources.*
import org.jetbrains.compose.resources.stringResource

private val liveGlow = Color(0xFF5A1A14)
private val liveDark = Color(0xFF2B1614)
private val calmGlow = Color(0xFF2F3136)
private const val BAN_ALPHA = 0.4f

/** Index of the game to show first: the one being played, of a finished match the last one. */
internal fun openGame(maps: List<GameMap>): Int = maps.indexOfFirst { !it.isFinished }.takeIf { it >= 0 } ?: (maps.size - 1).coerceAtLeast(0)

@Composable
internal fun MatchScreen(state: MatchViewModel.State, onBackClicked: () -> Unit, onRetryClicked: () -> Unit, onWatchClicked: (MatchDetails) -> Unit) {
    when (state) {
        is MatchViewModel.State.Loading -> WithBack(onBackClicked) { LoadingScreen() }
        is MatchViewModel.State.Error -> WithBack(onBackClicked) { ErrorScreen(state.error, onRetryClicked) }
        is MatchViewModel.State.Content -> MatchContent(state.details, onBackClicked, onWatchClicked)
    }
}

/** The button is where the header of the match has it. */
@Composable
private fun WithBack(onBackClicked: () -> Unit, content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) {
    content()
    BackButton(onBackClicked, Modifier.statusBarsPadding().padding(start = 10.dp, top = 4.dp))
}

@Composable
private fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) = TileButton(
    icon = Icons.AutoMirrored.Filled.ArrowBack,
    contentDescription = stringResource(Res.string.desc_back),
    onClick = onClick,
    modifier = modifier,
    background = Color.Black.copy(alpha = 0.35f),
)

@Composable
private fun MatchContent(details: MatchDetails, onBackClicked: () -> Unit, onWatchClicked: (MatchDetails) -> Unit) {
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // the game number, not the index: a game added while the match goes on does not move the pick
    var pickedGame by rememberSaveable(details.url) { mutableStateOf<Int?>(null) }
    val game = details.maps.firstOrNull { it.number == pickedGame } ?: details.maps.getOrNull(openGame(details.maps))
    val listState = rememberLazyListState()
    // once the header is scrolled away the rows would run under the clock, a scrim keeps the status bar readable
    val isHeaderScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    Box(Modifier.fillMaxSize()) {
        MatchList(details, game, listState, insetsBottom, onBackClicked, onWatchClicked, onGamePicked = { pickedGame = it })
        AnimatedVisibility(visible = isHeaderScrolledAway, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(AppTheme.color.background.copy(alpha = 0.92f)),
            )
        }
    }
}

@Composable
private fun MatchList(
    details: MatchDetails,
    game: GameMap?,
    listState: LazyListState,
    insetsBottom: Dp,
    onBackClicked: () -> Unit,
    onWatchClicked: (MatchDetails) -> Unit,
    onGamePicked: (number: Int) -> Unit,
) {
    LazyColumn(state = listState, contentPadding = PaddingValues(bottom = insetsBottom + 16.dp)) {
        item(key = "header") { Header(details, onBackClicked, onWatchClicked) }
        details.forecast?.let { forecast ->
            item(key = "forecast") {
                Section(stringResource(Res.string.tournaments_forecast), isFirst = true) { ForecastBar(details, forecast) }
            }
        }
        if (game != null) {
            item(key = "games") {
                Section(stringResource(Res.string.tournaments_games)) {
                    // one game needs no choice
                    if (details.maps.size > 1) GameTabs(details, selected = game.number, onSelect = onGamePicked)
                    GameCard(game, details, Modifier.padding(top = if (details.maps.size > 1) 10.dp else 0.dp))
                }
            }
        }
        item(key = "lineups") {
            Section(stringResource(Res.string.tournaments_lineups)) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Lineup(details.left, Modifier.weight(1f))
                    Lineup(details.right, Modifier.weight(1f))
                }
            }
        }
        if (details.headToHead.isNotEmpty()) {
            item(key = "past") {
                Section(stringResource(Res.string.tournaments_head_to_head)) { PastMatches(details) }
            }
        }
    }
}

@Composable
private fun Section(title: String, isFirst: Boolean = false, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = if (isFirst) 8.dp else 22.dp)) {
        SectionTitle(title, Modifier.padding(start = 4.dp, bottom = 10.dp))
        content()
    }
}

/** A live match glows red like the live card of the schedule, the others stay calm. */
@Composable
private fun Header(details: MatchDetails, onBackClicked: () -> Unit, onWatchClicked: (MatchDetails) -> Unit) {
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isLive = details.status == MatchStatus.LIVE
    val glow = if (isLive) listOf(liveGlow, liveDark, AppTheme.color.background) else listOf(calmGlow, AppTheme.color.background)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(glow))
            .padding(top = insetsTop + 4.dp, bottom = 12.dp),
    ) {
        Row(modifier = Modifier.padding(start = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBackClicked)
            Picture(
                modifier = Modifier
                    .padding(start = 10.dp)
                    .size(20.dp)
                    .clip(AppTheme.shape.small),
                source = details.tournamentLogoUrl,
                contentDescription = null,
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.color.textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    text = details.tournament,
                )
                val sub = listOfNotNull(details.stage, details.prize?.let { stringResource(Res.string.tournaments_prize, it) }).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(fontSize = 12.sp, color = AppTheme.color.textColor.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis, text = sub)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            TeamColumn(details.left, Modifier.weight(1f))
            ScoreColumn(details, Modifier.width(124.dp))
            TeamColumn(details.right, Modifier.weight(1f))
        }
        if (details.twitchChannel != null || details.streamUrl != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 16.dp)
                    .height(48.dp)
                    .clip(StyleKit.tileShape)
                    .background(AppTheme.color.primary)
                    .clickable(role = Role.Button) { onWatchClicked(details) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(
                    modifier = Modifier.padding(start = 6.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    text = stringResource(Res.string.tournaments_watch),
                )
            }
        }
    }
}

@Composable
private fun TeamColumn(team: DetailsTeam, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamLogo(team.logoUrl, tile = 76, contentDescription = team.name)
        Text(
            modifier = Modifier.padding(top = 6.dp),
            fontSize = 16.sp,
            color = AppTheme.color.textColor,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            text = team.name,
        )
        val position = team.position
        val rating = team.rating
        if (position != null && rating != null) {
            Text(
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 11.sp,
                color = AppTheme.color.textSecondaryColor,
                text = stringResource(Res.string.tournaments_team_rating, position, rating),
            )
        }
    }
}

@Composable
private fun ScoreColumn(details: MatchDetails, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val technicalScore = details.technicalScore
        if (technicalScore != null) {
            NumberText(technicalScore, fontSize = 36.sp)
        } else {
            NumberText(
                text = if (details.status == MatchStatus.UPCOMING) stringResource(Res.string.tournaments_versus) else "${details.scoreLeft}:${details.scoreRight}",
                fontSize = 52.sp,
            )
        }
        val bestOf = stringResource(Res.string.tournaments_bo, details.bestOf)
        when (details.status) {
            MatchStatus.LIVE -> LiveBadge("${stringResource(Res.string.tournaments_live_badge)} · $bestOf")
            MatchStatus.FINISHED -> StatusText("${stringResource(Res.string.tournaments_status_finished)} · $bestOf")
            MatchStatus.UPCOMING -> StatusText(bestOf)
        }
        // a mark per game of the series, the played ones lit
        if (details.bestOf > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(details.bestOf) { index ->
                    Box(
                        Modifier
                            .size(width = 22.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (index < details.maps.size) AppTheme.color.primary else Color.White.copy(alpha = 0.18f)),
                    )
                }
            }
        }
        Text(fontSize = 11.sp, color = AppTheme.color.textSecondaryColor, textAlign = TextAlign.Center, text = dateText(details.startSeconds))
    }
}

@Composable
private fun StatusText(text: String) {
    Text(text = text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, color = AppTheme.color.textSecondaryColor)
}

/** Two numbers and the bar between them, no card: the bar is the whole message. */
@Composable
private fun ForecastBar(details: MatchDetails, forecast: Forecast) {
    Column(Modifier.padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            NumberText("${forecast.leftPercent}%", fontSize = 30.sp)
            Text(
                text = details.left.name,
                fontSize = 13.sp,
                color = AppTheme.color.textSecondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp, bottom = 3.dp),
            )
            if (forecast.drawPercent > 0) {
                Text(
                    text = "${stringResource(Res.string.tournaments_draw)} ${forecast.drawPercent}%",
                    fontSize = 12.sp,
                    color = StyleKit.faint,
                    modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 3.dp),
                )
            }
            Text(
                text = details.right.name,
                fontSize = 13.sp,
                color = AppTheme.color.textSecondaryColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp, bottom = 3.dp),
            )
            NumberText("${forecast.rightPercent}%", fontSize = 30.sp, color = AppTheme.color.textSecondaryColor)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (forecast.leftPercent > 0) ForecastPart(forecast.leftPercent, AppTheme.color.primary)
            if (forecast.drawPercent > 0) ForecastPart(forecast.drawPercent, StyleKit.faint)
            if (forecast.rightPercent > 0) ForecastPart(forecast.rightPercent, Color.White.copy(alpha = 0.2f))
        }
    }
}

@Composable
private fun RowScope.ForecastPart(percent: Int, color: Color) {
    Box(
        Modifier
            .weight(percent.toFloat())
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color),
    )
}

/** A tile per game of the series, the open one filled: one game on the screen at a time instead of a stack of folded cards. */
@Composable
private fun GameTabs(details: MatchDetails, selected: Int, onSelect: (number: Int) -> Unit) {
    Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        details.maps.forEach { map ->
            val isSelected = map.number == selected
            val sub = when (map.winnerIsLeft) {
                true -> details.left.name
                false -> details.right.name
                null -> if (map.isFinished) "" else stringResource(Res.string.tournaments_game_in_progress)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(StyleKit.chipShape)
                    .background(if (isSelected) AppTheme.color.primary else StyleKit.tile)
                    .selectable(selected = isSelected, role = Role.Tab) { onSelect(map.number) }
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(Res.string.tournaments_game_number, map.number),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color.White else AppTheme.color.textSecondaryColor,
                    maxLines = 1,
                )
                if (sub.isNotEmpty()) {
                    Text(
                        text = sub,
                        fontSize = 11.sp,
                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else StyleKit.faint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun GameCard(map: GameMap, details: MatchDetails, modifier: Modifier = Modifier) {
    val isInProgress = !map.isFinished
    val shape = StyleKit.cardShape
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(StyleKit.tile)
            .then(if (isInProgress) Modifier.border(1.5.dp, AppTheme.color.primary.copy(alpha = 0.55f), shape) else Modifier)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val status = when (map.winnerIsLeft) {
                true -> stringResource(Res.string.tournaments_game_winner, details.left.name)
                false -> stringResource(Res.string.tournaments_game_winner, details.right.name)
                null -> if (map.isFinished) "" else stringResource(Res.string.tournaments_game_in_progress)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = status.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    color = if (isInProgress) StyleKit.bad else AppTheme.color.textSecondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (map.durationSeconds > 0) NumberText(durationText(map.durationSeconds), fontSize = 16.sp, color = StyleKit.faint)
            }
            NumberText("${map.killsLeft} : ${map.killsRight}", fontSize = 30.sp)
        }
        if (map.draft.isNotEmpty()) {
            DraftRow(details.left.name, map.draft.filter { it.isLeft })
            DraftRow(details.right.name, map.draft.filter { !it.isLeft })
        }
        TeamPlayers(details.left.name, map.players.filter { it.isLeft })
        TeamPlayers(details.right.name, map.players.filter { !it.isLeft })
    }
}

/** Picks large, bans small and dimmed after them. */
@Composable
private fun DraftRow(teamName: String, heroes: List<DraftHero>) {
    if (heroes.isEmpty()) return
    Row(modifier = Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = teamName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(text = stringResource(Res.string.tournaments_draft), fontSize = 11.sp, color = StyleKit.faint)
    }
    Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        heroes.filter { it.isPick }.forEach { hero -> DraftIcon(hero, width = 42) }
        if (heroes.any { !it.isPick }) Spacer(Modifier.width(4.dp))
        heroes.filter { !it.isPick }.forEach { hero -> DraftIcon(hero, width = 26) }
    }
}

@Composable
private fun DraftIcon(hero: DraftHero, width: Int) {
    Picture(
        modifier = Modifier
            .size(width = width.dp, height = (width * 0.58f).dp)
            .clip(RoundedCornerShape(4.dp))
            .alpha(if (hero.isPick) 1f else BAN_ALPHA),
        source = hero.iconUrl,
        contentDescription = hero.name,
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun TeamPlayers(teamName: String, players: List<MapPlayer>) {
    if (players.isEmpty()) return
    Text(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp), fontSize = 13.sp, color = AppTheme.color.textColor, fontWeight = FontWeight.Bold, text = teamName)
    players.forEach { player ->
        Box(Modifier.fillMaxWidth().height(1.dp).background(StyleKit.hairline))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Picture(
                modifier = Modifier
                    .size(width = 44.dp, height = 25.dp)
                    .clip(RoundedCornerShape(4.dp)),
                source = player.heroIconUrl,
                contentDescription = player.heroName,
                contentScale = ContentScale.Crop,
            )
            Column(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .weight(1f),
            ) {
                Text(fontSize = 14.sp, color = AppTheme.color.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, text = player.nick)
                Text(fontSize = 11.sp, color = StyleKit.faint, maxLines = 1, text = stringResource(Res.string.tournaments_gpm_xpm, player.gpm, player.xpm))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(horizontal = 8.dp)) {
                player.itemIconUrls.take(6).forEach { item ->
                    Picture(
                        modifier = Modifier
                            .size(width = 20.dp, height = 15.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        source = item,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            NumberText("${player.kills}/${player.deaths}/${player.assists}", fontSize = 18.sp)
        }
    }
}

@Composable
private fun Lineup(team: DetailsTeam, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = AppTheme.color.textColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                text = team.name,
            )
            if (team.players.any { it.kda != null }) Text(text = "KDA", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = StyleKit.faint)
        }
        team.players.forEach { player ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(StyleKit.hairline))
            Row(modifier = Modifier.height(34.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 16.dp, height = 11.dp)) {
                    player.flagUrl?.let { Picture(source = it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
                }
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .weight(1f, fill = false),
                        fontSize = 14.sp,
                        color = AppTheme.color.textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        text = player.nick,
                    )
                    if (player.isCaptain) {
                        Text(
                            text = "C",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = StyleKit.gold,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(StyleKit.gold.copy(alpha = 0.18f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                player.kda?.let { kda ->
                    val text = kdaText(kda)
                    val label = stringResource(Res.string.tournaments_kda, text)
                    NumberText(text, fontSize = 16.sp, color = AppTheme.color.textSecondaryColor, modifier = Modifier.padding(start = 6.dp).semantics { contentDescription = label })
                }
            }
        }
    }
}

@Composable
private fun PastMatches(details: MatchDetails) {
    Column {
        details.headToHead.forEachIndexed { index, past ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(StyleKit.hairline))
            // the score is turned to this match: its left team first, the winner of that meeting bright
            val isSameOrder = past.leftName == details.left.name
            val leftScore = if (isSameOrder) past.scoreLeft else past.scoreRight
            val rightScore = if (isSameOrder) past.scoreRight else past.scoreLeft
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(fontSize = 14.sp, color = AppTheme.color.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, text = past.tournament.ifEmpty { "${past.leftName} — ${past.rightName}" })
                    Text(fontSize = 12.sp, color = StyleKit.faint, maxLines = 1, text = dateText(past.startSeconds))
                }
                TeamLogo(details.left.logoUrl, tile = 24)
                NumberText(leftScore.toString(), fontSize = 24.sp, color = if (leftScore >= rightScore) AppTheme.color.textColor else StyleKit.faint, modifier = Modifier.padding(start = 8.dp))
                NumberText(" : ", fontSize = 24.sp, color = StyleKit.faint)
                NumberText(rightScore.toString(), fontSize = 24.sp, color = if (rightScore >= leftScore) AppTheme.color.textColor else StyleKit.faint, modifier = Modifier.padding(end = 8.dp))
                TeamLogo(details.right.logoUrl, tile = 24)
            }
        }
    }
}
