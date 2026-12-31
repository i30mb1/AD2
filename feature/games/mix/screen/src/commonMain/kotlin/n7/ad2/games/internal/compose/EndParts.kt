package n7.ad2.games.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.leaderboard.SavedRecord
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.progress.XpGain
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.stringResource

/**
 * The record after a game, unfolding once it is saved: a solo game among friends shows their table,
 * otherwise a new record gets the gold plate. [record] null - not saved yet.
 */
@Composable
internal fun EndRecord(record: SavedRecord?, mode: GameMode, modifier: Modifier = Modifier) {
    val saved = rememberLast(record)
    val table = saved != null && mode == GameMode.SOLO && saved.friends.others.isNotEmpty()
    Appear(visible = record != null && (table || record.isNew), modifier = modifier, enter = Unfold, exit = Fold) {
        when {
            saved == null -> Unit
            table -> FriendsTable(saved, Modifier)
            else -> RecordPlate(saved.previousBest, now = saved.score)
        }
    }
}

/** The records of the friends met over the network: the first three and me, my new one marked, who it passed and how far the place above is */
@Composable
private fun FriendsTable(record: SavedRecord, modifier: Modifier) {
    val friends = record.friends
    Column(modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.records_friends), color = DimColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(stringResource(Res.string.games_chip_solo), color = DimColor, fontSize = 12.sp)
        }
        friends.table.forEach { (index, row) ->
            val isNew = record.isNew && row.playerId == friends.meId
            StandingRow(
                place = index + 1,
                name = row.playerName,
                score = row.score,
                isMe = row.playerId == friends.meId,
                color = PlayerColors[index % PlayerColors.size],
                tag = if (isNew) stringResource(Res.string.records_new) else null,
                note = record.previousBest?.takeIf { isNew }?.let { stringResource(Res.string.records_was, points(it)) },
            )
        }
        FriendsLine(record)
    }
}

/** «Обогнали Pixel 8. До 1-го места не хватает 210.»: who the record passed and the place above, or the first place */
@Composable
private fun FriendsLine(record: SavedRecord) {
    val friends = record.friends
    val place = friends.place
    val behind = friends.behind
    val passed = record.passed.takeIf { it.isNotEmpty() }?.let { players -> stringResource(Res.string.records_passed, players.joinToString { it.playerName }) }
    val above = when {
        place == 1 -> stringResource(Res.string.records_first_among)
        place != null && behind != null -> stringResource(Res.string.records_to_place, place - 1, points(behind))
        else -> null
    }
    val line = listOfNotNull(passed, above).joinToString(" ")
    if (line.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (passed != null) Text("↑", color = ShowGold, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Text(line, color = AppTheme.color.textSecondaryColor, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** Gold plate for a new record, with the previous best when there was one. */
@Composable
internal fun RecordPlate(previousBest: Int?, now: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(GoldColor.copy(alpha = 0.1f))
            .border(1.dp, GoldColor.copy(alpha = 0.35f), shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("🏆", fontSize = 18.sp)
        Column {
            Text(stringResource(Res.string.end_new_record), color = GoldColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (previousBest != null) Text(stringResource(Res.string.end_record_was, previousBest, now), color = AppTheme.color.textSecondaryColor, fontSize = 12.sp)
        }
    }
}

/** Что дала игра: «+50 опыта», а с новым уровнем - и его, золотом */
@Composable
internal fun XpLine(xp: XpGain?, modifier: Modifier = Modifier) {
    // the points come a moment after the end: the line unfolds instead of pushing the rest at once
    val gain = rememberLast(xp)
    Appear(visible = xp != null, modifier = modifier, enter = Unfold, exit = Fold) {
        if (gain == null) return@Appear
        val level = gain.newLevel
        Text(
            text = if (level != null) stringResource(Res.string.end_xp_level, gain.points, level) else stringResource(Res.string.end_xp, gain.points),
            color = if (level != null) GoldColor else AppTheme.color.textSecondaryColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** A place in a table: mine is a paper card with a gold edge; [tag] - a gold mark by the name, [note] - a line under it */
@Composable
internal fun StandingRow(place: Int, name: String, score: Int, isMe: Boolean, color: Color, tag: String? = null, note: String? = null) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isMe) PaperCard else AppTheme.color.surface)
            .then(if (isMe) Modifier.border(3.dp, ShowGold, shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val textColor = if (isMe) Ink else AppTheme.color.textColor
        Text("$place", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        Box(Modifier.size(28.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            CircleLetter(avatarLetter(name), Color.White, 13.sp, circle = 28.dp)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isMe) stringResource(Res.string.show_you) else name,
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tag != null) {
                    Text(tag, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ShowGold).padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            if (note != null) Text(note, color = if (isMe) InkDim else DimColor, fontSize = 11.sp)
        }
        Text(points(score), color = textColor, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/**
 * «Ещё раз» и «Другая игра» внизу итога; по сети кнопка называет соперника, а если их несколько - зовет всех [others].
 * Beside each other where there is a place: one under another they cover the score of a phone that lies.
 */
@Composable
internal fun EndActions(others: List<String>, onAgain: () -> Unit, onOtherGame: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    if (maxWidth >= TwoButtons) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AgainButton(others, onAgain, Modifier.weight(1f).fillMaxHeight())
            OtherGameButton(onOtherGame, Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AgainButton(others, onAgain, Modifier.fillMaxWidth())
            OtherGameButton(onOtherGame, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AgainButton(others: List<String>, onClick: () -> Unit, modifier: Modifier) = Text(
    text = when (others.size) {
        0 -> stringResource(Res.string.end_again)
        1 -> stringResource(Res.string.end_again_with, others.single())
        else -> stringResource(Res.string.end_again_all)
    },
    color = Color.White,
    fontSize = 15.sp,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center,
    modifier = modifier.pressClickable(onClick = onClick).clip(RoundedCornerShape(12.dp)).background(MeColor).wrapContentHeight().padding(15.dp),
)

@Composable
private fun OtherGameButton(onClick: () -> Unit, modifier: Modifier) = Text(
    text = stringResource(Res.string.end_other_game),
    color = AppTheme.color.textColor,
    fontSize = 14.sp,
    textAlign = TextAlign.Center,
    modifier = modifier.pressClickable(onClick = onClick).clip(RoundedCornerShape(12.dp)).border(1.dp, LineColor, RoundedCornerShape(12.dp)).wrapContentHeight().padding(13.dp),
)

private val TwoButtons = 480.dp

/** A number of the result of a day on paper */
@Composable
internal fun BigNumber(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Ink, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = InkDim, fontSize = 13.sp)
    }
}

/** What the end of a daily game asks for first: to share it */
@Composable
internal fun GoldButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Text(
    text = text,
    color = Ink,
    fontSize = 15.sp,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center,
    modifier = modifier.pressClickable(onClick = onClick).clip(RoundedCornerShape(12.dp)).background(ShowGold).padding(15.dp),
)

@Composable
internal fun LineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Text(
    text = text,
    color = AppTheme.color.textColor,
    fontSize = 15.sp,
    textAlign = TextAlign.Center,
    modifier = modifier.pressClickable(onClick = onClick).clip(RoundedCornerShape(12.dp)).border(1.dp, LineColor, RoundedCornerShape(12.dp)).padding(15.dp),
)
