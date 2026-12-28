package n7.ad2.tournaments.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.LocalTextStyle
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.ErrorScreen
import n7.ad2.core.ui.compose.view.FilterChip
import n7.ad2.core.ui.compose.view.FittingLetters
import n7.ad2.core.ui.compose.view.LoadingScreen
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.ScreenTitle
import n7.ad2.core.ui.compose.view.ScrollToTopFab
import n7.ad2.core.ui.compose.view.StatusBarScrim
import n7.ad2.core.ui.compose.view.rememberMenuPadding
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.MatchTeam
import n7.ad2.tournaments.domain.model.TournamentMatch
import n7.ad2.tournaments.resources.*
import org.jetbrains.compose.resources.stringResource

private const val JUMP_INDEX = 20

/** In a wider row the two teams do not read as a pair. */
internal val WIDEST_LIST = 840.dp

/** Letters that do not fit get smaller down to this. With the largest text of Android they are still as large as the usual ones. */
private val SMALLEST_TEXT = 8.sp

/** The same for the short words that say what is what, they are always whole. */
internal val SMALLEST_LABEL = 6.sp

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
    onMatchClicked: (TournamentMatch) -> Unit,
    onRetryClicked: () -> Unit,
    openPart: () -> Float,
) {
    when (state) {
        is TournamentsViewModel.State.Loading -> LoadingScreen()
        is TournamentsViewModel.State.Error -> ErrorScreen(state.error, onRetryClicked)
        is TournamentsViewModel.State.Content -> MatchesList(state.matches, state.today, onMatchClicked, openPart)
    }
}

/**
 * What is played right now is the big thing on top, the schedule under it is a timeline by day, and the results
 * close the list: the three statuses look different because people come for different things in each.
 */
@Composable
private fun MatchesList(matches: List<TournamentMatch>, today: LocalDate, onMatchClicked: (TournamentMatch) -> Unit, openPart: () -> Float) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // null shows every status
    var filter by rememberSaveable { mutableStateOf<MatchStatus?>(null) }
    val isFiltersScrolledAway by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val live = remember(matches) { matches.filter { it.status == MatchStatus.LIVE } }
    val days = remember(matches, today) { groupByDay(matches.filter { it.status == MatchStatus.UPCOMING }, today, TimeZone.currentSystemDefault()) }
    val finished = remember(matches) { matches.filter { it.status == MatchStatus.FINISHED } }
    val colors = remember(matches) { tournamentColors(matches.map { it.tournament }, tournamentPalette.size) }
    fun colorOf(match: TournamentMatch): Color = tournamentPalette[colors[match.tournament] ?: 0]

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            contentPadding = rememberMenuPadding(openPart, side = maxOf(12.dp, (maxWidth - WIDEST_LIST) / 2)),
        ) {
            item(key = "filters") {
                Column {
                    ScreenTitle(stringResource(Res.string.tournaments_title), Modifier.padding(start = 2.dp, bottom = 10.dp))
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
                item(key = "finished") { SectionTitle(stringResource(Res.string.tournaments_finished), Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp)) }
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
        StatusBarScrim({ state.canScrollBackward }, openPart)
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
}

@Composable
private fun Filters(selected: MatchStatus?, liveCount: Int, onSelect: (MatchStatus?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(stringResource(Res.string.tournaments_filter_all), selected == null, onClick = { onSelect(null) })
        FilterChip(
            text = stringResource(Res.string.tournaments_live_badge),
            isSelected = selected == MatchStatus.LIVE,
            onClick = { onSelect(MatchStatus.LIVE) },
            hasDot = true,
            count = liveCount.takeIf { it > 0 },
        )
        FilterChip(stringResource(Res.string.tournaments_upcoming), selected == MatchStatus.UPCOMING, onClick = { onSelect(MatchStatus.UPCOMING) })
        FilterChip(stringResource(Res.string.tournaments_finished), selected == MatchStatus.FINISHED, onClick = { onSelect(MatchStatus.FINISHED) })
    }
}

@Composable
private fun DayTitle(day: MatchDay) {
    val title = when (day) {
        MatchDay.Today -> stringResource(Res.string.tournaments_today)
        MatchDay.Tomorrow -> stringResource(Res.string.tournaments_tomorrow)
        is MatchDay.Date -> day.date
        MatchDay.Unknown -> stringResource(Res.string.tournaments_upcoming)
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
            BigTeam(match.team1, Modifier.weight(1f).align(Alignment.Top))
            Column(modifier = Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                NumberText(stringResource(Res.string.tournaments_versus), fontSize = 30.sp)
                val time = match.time
                if (!time.isNullOrEmpty()) {
                    FittingText(
                        // "Игра 1/3 · +19:40": each part on its own line instead of a break in a random place
                        text = time.uppercase().split('·').joinToString("\n") { it.trim() },
                        fontSize = 11.sp,
                        style = TextStyle(color = StyleKit.bad, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, lineHeight = 1.4.em, textAlign = TextAlign.Center),
                        maxLines = 2,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
            BigTeam(match.team2, Modifier.weight(1f).align(Alignment.Top))
        }
    }
}

@Composable
internal fun LiveBadge(text: String = stringResource(Res.string.tournaments_live_badge)) {
    Row(
        modifier = Modifier
            .heightIn(min = 20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(AppTheme.color.primary)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
        StateText(text, color = Color.White, lineHeight = 1.2.em)
    }
}

/** What is going on with a match, always one line. */
@Composable
internal fun StateText(text: String, color: Color, lineHeight: TextUnit) {
    FittingText(text, fontSize = 11.sp, TextStyle(color = color, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, lineHeight = lineHeight), smallest = SMALLEST_LABEL)
}

/** Written smaller, not cut, when there is no room for it. */
@Composable
internal fun FittingText(text: String, fontSize: TextUnit, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 1, smallest: TextUnit = SMALLEST_TEXT) {
    BasicText(
        text = text,
        style = LocalTextStyle.current.merge(style),
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = FittingLetters(smallest, largest = fontSize),
        modifier = modifier,
    )
}

@Composable
private fun BigTeam(team: MatchTeam, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamLogo(team.logoUrl, tile = 66)
        TeamName(team.name, fontSize = 15.sp)
    }
}

/** A name of two words may take two lines, a single long word is never broken in the middle. */
internal fun linesOf(name: String): Int = if (' ' in name) 2 else 1

/** The name under a big logo. */
@Composable
internal fun TeamName(name: String, fontSize: TextUnit, modifier: Modifier = Modifier) {
    FittingText(
        text = name,
        fontSize = fontSize,
        style = TextStyle(color = AppTheme.color.textColor, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 1.5.em),
        maxLines = linesOf(name),
        modifier = modifier.padding(top = 6.dp),
    )
}

/** A time or a score in the font of the numbers. The site has words too, "П:ТЛ", which that font has no letters for. */
@Composable
internal fun ScoreText(text: String, numberSize: TextUnit, wordSize: TextUnit, modifier: Modifier = Modifier) {
    val isWord = text.any { it.isLetter() }
    val style = TextStyle(color = AppTheme.color.textColor)
    FittingText(
        text = text,
        fontSize = if (isWord) wordSize else numberSize,
        style = if (isWord) style.copy(fontWeight = FontWeight.Bold, lineHeight = 1.2.em) else style.copy(fontFamily = StyleKit.numberFont, lineHeight = 1.em),
        modifier = modifier,
    )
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
        Picture(source = url, contentDescription = contentDescription, contentScale = ContentScale.Fit, modifier = Modifier.size((tile * 0.78f).dp))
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
        Box(Modifier.width(LEAD_WIDTH), contentAlignment = Alignment.CenterStart) {
            ScoreText(lead, numberSize = 21.sp, wordSize = 14.sp, Modifier.padding(start = 2.dp, end = 4.dp))
        }
        Box(
            Modifier
                .width(RAIL_WIDTH)
                .fillMaxHeight()
                .drawBehind {
                    val x = size.width / 2
                    val middle = size.height / 2
                    drawLine(railColor, Offset(x, if (isFirst) middle else 0f), Offset(x, if (isLast) middle else size.height), 2.dp.toPx())
                    drawCircle(background, 5.dp.toPx(), Offset(x, middle))
                    drawCircle(color, 5.dp.toPx(), Offset(x, middle), style = Stroke(2.dp.toPx()))
                },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, top = 3.dp, bottom = 3.dp)
                .clip(StyleKit.tileShape)
                .background(AppTheme.color.surface)
                .clickable(role = Role.Button) { onMatchClicked(match) }
                .heightIn(min = 65.dp)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            // the words of the time stay on one line
            val time = match.time?.takeIf { match.status == MatchStatus.FINISHED }?.replace(' ', '\u00A0')
            Text(
                text = listOfNotNull(match.tournament, time).joinToString(" · "),
                fontSize = 10.sp,
                lineHeight = 1.3.em,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TwoSides {
                SmallTeam(match.team1, isLeft = true, isWinner = rightAlpha < 1f, modifier = Modifier.alpha(leftAlpha))
                SmallTeam(match.team2, isLeft = false, isWinner = leftAlpha < 1f, modifier = Modifier.alpha(rightAlpha))
            }
        }
    }
}

/** Two things at the edges of a row. One that needs less than a half leaves the rest to the other, only two long ones get a half each. */
@Composable
private fun TwoSides(content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth()) { (left, right), constraints ->
        val width = constraints.maxWidth
        val leftWidth = left.maxIntrinsicWidth(Constraints.Infinity)
        val rightWidth = right.maxIntrinsicWidth(Constraints.Infinity)
        val leftRoom = maxOf(width / 2, width - rightWidth)
        val rightRoom = maxOf(width / 2, width - leftWidth)
        val sides = listOf(left.measure(Constraints(maxWidth = leftRoom)), right.measure(Constraints(maxWidth = rightRoom)))
        val height = sides.maxOf { it.height }
        layout(width, height) {
            sides[0].place(0, (height - sides[0].height) / 2)
            sides[1].place(width - sides[1].width, (height - sides[1].height) / 2)
        }
    }
}

@Composable
private fun SmallTeam(team: MatchTeam, isLeft: Boolean, isWinner: Boolean, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (isLeft) TeamLogo(team.logoUrl, tile = 24)
        Text(
            text = team.name,
            fontSize = 13.sp,
            lineHeight = 1.2.em,
            fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium,
            color = AppTheme.color.textColor,
            textAlign = if (isLeft) TextAlign.Start else TextAlign.End,
            maxLines = linesOf(team.name),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = 6.dp),
        )
        if (!isLeft) TeamLogo(team.logoUrl, tile = 24)
    }
}
