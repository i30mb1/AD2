package n7.ad2.games.internal.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.data.ASSETS
import n7.ad2.games.internal.data.GameVO
import n7.ad2.games.internal.games.guess.GuessMark
import n7.ad2.games.internal.games.mid.CreepType
import n7.ad2.games.internal.games.mid.Side
import n7.ad2.games.internal.leaderboard.FriendsRecords
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.InkGood
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.paper.PaperCreep
import n7.ad2.games.internal.paper.PaperEdge
import n7.ad2.games.internal.paper.PaperLaneBackground
import n7.ad2.games.internal.progress.Progress
import n7.ad2.games.resources.*
import n7.ad2.games.room.MAX_PLAYERS
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val InkBody = Color(0xFF4A4038)
private val ChipPaper = Color(0xFFE2D5BC)
private val BarTrack = Color(0xFF45474D)

/** The edge of a card, it lies over the top of the picture */
private val CardFrame = 3.dp

/** The level of the player and how far the next one is */
@Composable
internal fun LevelChip(progress: Progress, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(AppTheme.color.surface).padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(ShowGold), contentAlignment = Alignment.Center) {
            RollingNumber(progress.level, format = Int::toString) { CircleLetter(it, Ink, 12.sp, circle = 28.dp, FontWeight.ExtraBold) }
        }
        Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(Res.string.games_level, progress.inLevel, progress.needed), color = AppTheme.color.textSecondaryColor, fontSize = 11.sp, style = Digits)
            // back from a game the bar fills up to the new points
            val filled by animateFloatAsState(progress.fraction, tween(700), label = "level")
            Box(Modifier.fillMaxWidth().widthIn(min = 86.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(BarTrack)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(filled).clip(RoundedCornerShape(2.dp)).background(ShowGold))
            }
        }
    }
}

/**
 * A game on a big paper card: the picture, the record and the place among the friends, what it is about and how to play it.
 * [today] - how a daily game went today, null - not played yet or not a daily one.
 */
@Composable
internal fun BigGameCard(game: GameVO, records: FriendsRecords?, tilt: Float, modifier: Modifier = Modifier, online: Boolean = true, today: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
            .rotate(tilt)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(PaperCard)
            .border(CardFrame, PaperEdge, shape),
    ) {
        GameBanner(game, Modifier.fillMaxWidth().height(116.dp))
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(game.title), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                records?.mine?.let { Text(stringResource(Res.string.games_record_badge, it.score), color = InkDim, fontSize = 12.sp) }
            }
            Text(stringResource(game.rules()), color = InkBody, fontSize = 13.sp, lineHeight = 18.sp)
            if (today != null) Text(today, color = InkGood, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                game.chips(online).forEach { chip ->
                    Text(chip, color = InkBody, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ChipPaper).padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            if (records != null && records.others.isNotEmpty()) FriendsStrip(records, compact = false)
        }
    }
}

/** A game on a small paper card: its sign, the name, a line, the record and the place among the friends */
@Composable
internal fun SmallGameCard(game: GameVO, records: FriendsRecords?, tilt: Float, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .pressClickable(onClick = onClick)
            .rotate(tilt)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(PaperCard)
            .border(CardFrame, PaperEdge, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // the signs are of different heights, the names under them stand on one line
        Box(Modifier.height(SignHeight), contentAlignment = Alignment.CenterStart) { GameSign(game) }
        Text(stringResource(game.title), color = Ink, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(game.rules()), color = InkBody, fontSize = 12.sp, lineHeight = 16.sp, minLines = 2)
        records?.mine?.let { Text(stringResource(Res.string.games_record_badge, it.score), color = InkDim, fontSize = 11.sp) }
        if (records != null && records.others.isNotEmpty()) FriendsStrip(records, compact = true)
    }
}

/**
 * Under a card: the friends met over the network who played the game and my place among them.
 * A small card [compact] puts the place over the line and leaves out the score.
 */
@Composable
private fun FriendsStrip(records: FriendsRecords, compact: Boolean) {
    val place = records.place
    val title: String
    val detail: String
    when (place) {
        null -> {
            val leader = records.others.first()
            title = stringResource(Res.string.records_leader, leader.playerName)
            detail = points(leader.score)
        }
        1 -> {
            val below = records.below
            title = stringResource(Res.string.records_first)
            detail = stringResource(Res.string.records_of, records.records.size) +
                if (compact || below == null) "" else " · " + stringResource(Res.string.records_next, below.playerName) + ", " + points(below.score)
        }
        else -> {
            val above = requireNotNull(records.above)
            title = stringResource(Res.string.records_place, place, records.records.size)
            detail = stringResource(Res.string.records_ahead, above.playerName) + if (compact) "" else ", " + points(above.score)
        }
    }
    Row(
        Modifier.fillMaxWidth().foldOnTop().padding(top = if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        FriendFaces(records, if (compact) 22.dp else 24.dp)
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PlaceTitle(title, first = place == 1)
                Text(detail, color = InkDim, fontSize = 11.sp)
            }
        } else {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PlaceTitle(title, first = place == 1)
                Text(
                    text = if (place == 1) detail else "· $detail",
                    color = InkBody,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** My place: the first one on gold */
@Composable
private fun PlaceTitle(text: String, first: Boolean) {
    if (first) {
        Text(text, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ShowGold).padding(horizontal = 8.dp, vertical = 3.dp))
    } else {
        Text(text, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Up to three friends one over another: a letter of the name in the color of their place in the table */
@Composable
private fun FriendFaces(records: FriendsRecords, size: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(-size / 3.5f)) {
        records.records.withIndex().filter { it.value.playerId != records.meId }.take(3).forEach { (index, friend) ->
            Box(
                Modifier.size(size).clip(CircleShape).background(PaperCard).padding(2.dp).clip(CircleShape).background(PlayerColors[index % PlayerColors.size]),
                contentAlignment = Alignment.Center,
            ) {
                CircleLetter(avatarLetter(friend.playerName), Color.White, if (size < 24.dp) 9.sp else 10.sp, circle = size - 4.dp)
            }
        }
    }
}

/** A dashed fold along the top of the paper */
private fun Modifier.foldOnTop() = drawBehind {
    val y = 1.dp.toPx()
    drawLine(Blank, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
}

/** A wide picture of a big card: the lane with creeps for the mid, hero cards on the table for the show */
@Composable
private fun GameBanner(game: GameVO, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))) {
        when (game) {
            is GameVO.Mid -> {
                PaperLaneBackground(Modifier.fillMaxSize())
                val creep = 40.dp
                listOf(0.24f to Side.RADIANT, 0.33f to Side.RADIANT, 0.58f to Side.DIRE, 0.67f to Side.DIRE).forEachIndexed { index, (x, side) ->
                    PaperCreep(
                        if (index % 2 == 0) CreepType.MELEE else CreepType.RANGED,
                        side,
                        killable = index == 2,
                        modifier = Modifier
                            .offset(x = maxWidth * x - creep / 2, y = if (side == Side.RADIANT) 50.dp else 26.dp)
                            .size(creep)
                            .graphicsLayer { if (side == Side.DIRE) scaleX = -1f },
                    )
                }
                // a part of the drawing: it does not grow with the text of the phone over the creep beside it
                val unit = with(LocalDensity.current) { 1.dp.toSp() }
                Text("+41", color = Color(0xFFF3C969), fontSize = unit * 16, lineHeight = unit * 24, letterSpacing = unit * 0.5f, fontWeight = FontWeight.ExtraBold, modifier = Modifier.offset(x = maxWidth * 0.44f, y = 6.dp))
            }
            is GameVO.Show -> {
                Box(Modifier.fillMaxSize().background(Color(0xFF3E6E9C)))
                val cards = listOf(Triple("heroes/pudge/full.webp", 0.21f, -9f), Triple("heroes/lion/full.webp", 0.51f, 4f), Triple("heroes/axe/full.webp", 0.79f, 8f))
                // the portraits are 16:9: a wide card spreads them apart instead of cutting them to strips
                val height = 62.dp
                val width = minOf(maxWidth * 0.26f, height * 16 / 9)
                cards.forEach { (path, center, angle) ->
                    val cardShape = RoundedCornerShape(8.dp)
                    GamePicture(
                        source = ASSETS + path,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .offset(x = maxWidth * center - width / 2, y = (maxHeight + CardFrame - height) / 2)
                            .rotate(angle)
                            .size(width, height)
                            .shadow(4.dp, cardShape)
                            .clip(cardShape)
                            .background(PaperCard)
                            .border(3.dp, PaperEdge, cardShape),
                    )
                }
            }
            is GameVO.Guess -> Row(
                Modifier.fillMaxSize().background(Color(0xFF2F5A55)).padding(top = CardFrame),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HiddenHero(124.dp, Modifier.rotate(-4f))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(GuessCoverRow, GuessCoverRow.map { GuessMark.RIGHT }).forEach { GuessCells(it, 20.dp) }
                }
            }
            else -> GameCover(game, maxHeight, Modifier.align(Alignment.Center))
        }
    }
}

/** The highest of the signs, the board of nine */
private val SignHeight = 42.dp

/** The sign of a small card: the three orbs of Invoker, a board of nine for tic-tac-toe */
@Composable
private fun GameSign(game: GameVO) {
    when (game) {
        is GameVO.Invoker -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("quas", "wex", "exort").forEach { orb ->
                GamePicture(
                    source = "${ASSETS}images/abilities/invoker_$orb.webp",
                    contentDescription = null,
                    modifier = Modifier.size(34.dp).clip(CircleShape).border(2.dp, PaperEdge, CircleShape),
                )
            }
        }
        is GameVO.XO -> {
            val cells = listOf(XGreen, Blank, ORed, ORed, XGreen, Blank, Blank, ORed, XGreen)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                cells.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        row.forEach { color -> Box(Modifier.size(width = 12.dp, height = 12.dp).clip(RoundedCornerShape(3.dp)).background(color)) }
                    }
                }
            }
        }
        else -> GameCover(game, 34.dp)
    }
}

private val XGreen = Color(0xFF3F7D45)
private val ORed = Color(0xFFA33F36)
private val Blank = Color(0xFFD8CDB8)

private fun GameVO.rules(): StringResource = when (this) {
    is GameVO.Show -> Res.string.games_rules_show
    is GameVO.Mid -> Res.string.games_rules_mid
    is GameVO.Invoker -> Res.string.games_rules_invoker
    is GameVO.XO -> Res.string.games_rules_xo
    is GameVO.Guess -> Res.string.games_rules_guess
}

/** How a game is played: alone or against the bot, and [online] with how many */
@Composable
private fun GameVO.chips(online: Boolean): List<String> = when (this) {
    is GameVO.Guess -> listOf(stringResource(Res.string.games_chip_solo), stringResource(Res.string.guess_chip_day))
    is GameVO.Mid, is GameVO.XO -> listOfNotNull(Res.string.games_chip_bot, Res.string.games_chip_duel.takeIf { online }).map { stringResource(it) }
    else -> listOfNotNull(stringResource(Res.string.games_chip_solo), if (online) stringResource(Res.string.games_chip_room, MAX_PLAYERS) else null)
}
