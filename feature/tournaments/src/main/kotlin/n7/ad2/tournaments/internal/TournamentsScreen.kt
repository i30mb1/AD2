package n7.ad2.tournaments.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.time.LocalDate
import kotlinx.coroutines.launch
import n7.ad2.android.DrawerPercentListener
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.LoadingScreen
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.feature.tournaments.R
import n7.ad2.tournaments.internal.data.MatchStatus
import n7.ad2.tournaments.internal.data.MatchTeam
import n7.ad2.tournaments.internal.data.TournamentMatch

private const val JUMP_INDEX = 20
private const val LOSER_ALPHA = 0.55f
private val LEAD_WIDTH = 54.dp
private val RAIL_WIDTH = 14.dp
private val railColor = Color(0xFF3A3D43)
private val liveGlow = Color(0xFF5A1A14)
private val liveDark = Color(0xFF2B1614)

/** A tournament keeps one of these through the whole list, so its matches are found at a glance. */
private val tournamentPalette = listOf(Color(0xFF5B8DEF), StyleKit.gold, Color(0xFF4CC38A), Color(0xFFB388FF), Color(0xFFFF9D5C))

@Composable
internal fun TournamentsScreen(
    state: TournamentsViewModel.State,
    drawerPercentListener: DrawerPercentListener,
    onMatchClicked: (TournamentMatch) -> Unit,
    onRetryClicked: () -> Unit,
) {
    when (state) {
        is TournamentsViewModel.State.Loading -> LoadingScreen()
        is TournamentsViewModel.State.Error -> ErrorScreen(state.error, onRetryClicked)
        is TournamentsViewModel.State.Content -> MatchesList(state.matches, drawerPercentListener, onMatchClicked)
    }
}

/**
 * What is played right now is the big thing on top, the schedule under it is a timeline by day, and the results
 * close the list: the three statuses look different because people come for different things in each.
 */
@Composable
private fun MatchesList(matches: List<TournamentMatch>, drawerPercentListener: DrawerPercentListener, onMatchClicked: (TournamentMatch) -> Unit) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var drawerPercent by remember { mutableFloatStateOf(0f) }
    // null shows every status
    var filter by rememberSaveable { mutableStateOf<MatchStatus?>(null) }
    val isFiltersScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val insetsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val insetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val live = remember(matches) { matches.filter { it.status == MatchStatus.LIVE } }
    val days = remember(matches) { groupByDay(matches.filter { it.status == MatchStatus.UPCOMING }, LocalDate.now()) }
    val finished = remember(matches) { matches.filter { it.status == MatchStatus.FINISHED } }
    val colors = remember(matches) { tournamentColors(matches.map { it.tournament }, tournamentPalette.size) }
    fun colorOf(match: TournamentMatch): Color = tournamentPalette[colors[match.tournament] ?: 0]

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 6.dp + insetsTop * drawerPercent,
                bottom = 16.dp + insetsBottom * drawerPercent,
            ),
        ) {
            item(key = "filters") {
                Column {
                    Text(
                        text = stringResource(R.string.tournaments_title),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.3).sp,
                        color = AppTheme.color.textColor,
                        modifier = Modifier
                            .padding(start = 2.dp, bottom = 10.dp)
                            .semantics { heading() },
                    )
                    Filters(selected = filter, liveCount = live.size, onSelect = { selected ->
                        filter = selected
                        scope.launch { state.scrollToItem(0) }
                    })
                }
            }
            if (filter == null || filter == MatchStatus.LIVE) {
                itemsIndexed(live, key = { _, match -> match.url }) { _, match -> LiveCard(match, onMatchClicked, Modifier.padding(top = 10.dp)) }
            }
            if (filter == null || filter == MatchStatus.UPCOMING) {
                days.forEach { day ->
                    item(key = "day_${day.day}") { DayTitle(day.day) }
                    itemsIndexed(day.matches, key = { _, timed -> timed.match.url }) { index, timed ->
                        TimelineRow(
                            match = timed.match,
                            lead = timed.hours,
                            color = colorOf(timed.match),
                            isFirst = index == 0,
                            isLast = index == day.matches.lastIndex,
                            onMatchClicked = onMatchClicked,
                        )
                    }
                }
            }
            if (finished.isNotEmpty() && (filter == null || filter == MatchStatus.FINISHED)) {
                item(key = "finished") { SectionTitle(stringResource(R.string.tournaments_finished), Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp)) }
                itemsIndexed(finished, key = { _, match -> match.url }) { index, match ->
                    TimelineRow(
                        match = match,
                        lead = match.score.orEmpty(),
                        color = colorOf(match),
                        isFirst = index == 0,
                        isLast = index == finished.lastIndex,
                        onMatchClicked = onMatchClicked,
                    )
                }
            }
        }
        ScrollToTopFab(
            isVisible = isFiltersScrolledAway,
            onClick = {
                scope.launch {
                    if (state.firstVisibleItemIndex > JUMP_INDEX) state.scrollToItem(JUMP_INDEX)
                    state.animateScrollToItem(0)
                }
            },
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
    DisposableEffect(drawerPercentListener) {
        val listener: (Float) -> Unit = { percent -> drawerPercent = percent }
        drawerPercentListener.setDrawerPercentListener(listener)
        onDispose { drawerPercentListener.removeDrawerPercentListener(listener) }
    }
}

@Composable
private fun Filters(selected: MatchStatus?, liveCount: Int, onSelect: (MatchStatus?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(stringResource(R.string.tournaments_filter_all), selected == null, onClick = { onSelect(null) })
        FilterChip(
            text = stringResource(R.string.tournaments_live_badge),
            isSelected = selected == MatchStatus.LIVE,
            onClick = { onSelect(MatchStatus.LIVE) },
            hasDot = true,
            count = liveCount.takeIf { it > 0 },
        )
        FilterChip(stringResource(R.string.tournaments_upcoming), selected == MatchStatus.UPCOMING, onClick = { onSelect(MatchStatus.UPCOMING) })
        FilterChip(stringResource(R.string.tournaments_finished), selected == MatchStatus.FINISHED, onClick = { onSelect(MatchStatus.FINISHED) })
    }
}

@Composable
private fun DayTitle(day: MatchDay) {
    val title = when (day) {
        MatchDay.Today -> stringResource(R.string.tournaments_today)
        MatchDay.Tomorrow -> stringResource(R.string.tournaments_tomorrow)
        is MatchDay.Date -> day.date
        MatchDay.Unknown -> stringResource(R.string.tournaments_upcoming)
    }
    SectionTitle(title, Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp))
}

/** The match that is on right now: lit red like the open entry of the main menu, the two teams large. */
@Composable
private fun LiveCard(match: TournamentMatch, onMatchClicked: (TournamentMatch) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(liveGlow, liveDark, StyleKit.tile)))
            .border(1.dp, AppTheme.color.primary.copy(alpha = 0.55f), shape)
            .clickable(role = Role.Button) { onMatchClicked(match) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveBadge()
            Text(
                text = match.tournament,
                fontSize = 12.sp,
                color = AppTheme.color.textColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BigTeam(match.team1, Modifier.weight(1f))
            Column(modifier = Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                NumberText(stringResource(R.string.tournaments_versus), fontSize = 30.sp)
                if (!match.time.isNullOrEmpty()) {
                    Text(
                        text = match.time.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = StyleKit.bad,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            BigTeam(match.team2, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun LiveBadge(text: String = stringResource(R.string.tournaments_live_badge)) {
    Row(
        modifier = Modifier
            .height(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(AppTheme.color.primary)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
        Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun BigTeam(team: MatchTeam, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamLogo(team.logoUrl, tile = 66)
        Text(
            text = team.name,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = AppTheme.color.textColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** A logo on a dark tile: logos are drawn for a dark page and many are dark themselves, the tile keeps them visible on red. */
@Composable
internal fun TeamLogo(url: String, tile: Int, contentDescription: String? = null) {
    Box(
        modifier = Modifier
            .size(tile.dp)
            .clip(RoundedCornerShape((tile / 4).dp))
            .background(Color.Black.copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(model = url, contentDescription = contentDescription, contentScale = ContentScale.Fit, modifier = Modifier.size((tile * 0.78f).dp))
    }
}

/**
 * A match on the rail: [lead] is what the row is read by (the start time, or the score of a finished match), the dot
 * and the tournament name are in the tournament's [color].
 */
@Composable
private fun TimelineRow(
    match: TournamentMatch,
    lead: String,
    color: Color,
    isFirst: Boolean,
    isLast: Boolean,
    onMatchClicked: (TournamentMatch) -> Unit,
) {
    // "2:0" -> the left team won, the loser is dimmed
    val scores = match.score?.split(':')?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size == 2 }
    val leftAlpha = if (scores != null && scores[0] < scores[1]) LOSER_ALPHA else 1f
    val rightAlpha = if (scores != null && scores[1] < scores[0]) LOSER_ALPHA else 1f
    val background = AppTheme.color.background
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(LEAD_WIDTH), contentAlignment = Alignment.CenterStart) { NumberText(lead, fontSize = 21.sp, modifier = Modifier.padding(start = 2.dp)) }
        Box(
            Modifier
                .width(RAIL_WIDTH)
                .fillMaxHeight()
                .drawBehind {
                    val x = size.width / 2
                    val middle = size.height / 2
                    drawLine(railColor, Offset(x, if (isFirst) middle else 0f), Offset(x, if (isLast) middle else size.height), 2.dp.toPx())
                    drawCircle(background, 5.dp.toPx(), Offset(x, middle))
                    drawCircle(color, 5.dp.toPx(), Offset(x, middle), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, top = 3.dp, bottom = 3.dp)
                .clip(StyleKit.tileShape)
                .background(AppTheme.color.surface)
                .clickable(role = Role.Button) { onMatchClicked(match) }
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = listOfNotNull(match.tournament, match.time.takeIf { match.status == MatchStatus.FINISHED }).joinToString(" · "),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SmallTeam(match.team1, isLeft = true, isWinner = rightAlpha < 1f, modifier = Modifier.weight(1f, fill = false).alpha(leftAlpha))
                SmallTeam(match.team2, isLeft = false, isWinner = leftAlpha < 1f, modifier = Modifier.weight(1f, fill = false).alpha(rightAlpha))
            }
        }
    }
}

/** Both names get the room they need and are cut only when the two do not fit together. */
@Composable
private fun SmallTeam(team: MatchTeam, isLeft: Boolean, isWinner: Boolean, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (isLeft) TeamLogo(team.logoUrl, tile = 24)
        Text(
            text = team.name,
            fontSize = 13.sp,
            fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium,
            color = AppTheme.color.textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = 6.dp),
        )
        if (!isLeft) TeamLogo(team.logoUrl, tile = 24)
    }
}

@Preview
@Composable
private fun MatchesListPreview() {
    val matches = listOf(
        TournamentMatch("1", "BetBoom Dacha Dubai 2026", "", MatchTeam("Team Spirit", ""), MatchTeam("Tundra", ""), MatchStatus.LIVE, null, "Игра 2 · 34:12"),
        TournamentMatch("3", "FISSURE Universe S7", "", MatchTeam("Xtreme Gaming", ""), MatchTeam("Gaimin Gladiators", ""), MatchStatus.UPCOMING, null, "13:00 31.10"),
        TournamentMatch("4", "BetBoom Dacha Dubai 2026", "", MatchTeam("Team Spirit Academy", ""), MatchTeam("Natus Vincere Junior", ""), MatchStatus.UPCOMING, null, "16:00 31.10"),
        TournamentMatch("2", "PGL Wallachia S6", "", MatchTeam("Aurora", ""), MatchTeam("Team Liquid", ""), MatchStatus.FINISHED, "1:2", "5 час. назад"),
    )
    AppTheme(isDarkTheme = true) {
        Box(Modifier.background(AppTheme.color.background)) {
            MatchesList(matches, object : DrawerPercentListener {
                override fun setDrawerPercentListener(listener: ((percent: Float) -> Unit)?) = Unit
                override fun removeDrawerPercentListener(listener: (percent: Float) -> Unit) = Unit
            }, {})
        }
    }
}
