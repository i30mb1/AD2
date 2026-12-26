package n7.ad2.games.internal.compose

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.dayTitle
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.InkGood
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.paper.PaperEdge
import n7.ad2.games.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The challenge of the day above the games: play it, or today's result once it is played */
@Composable
internal fun DailyCard(daily: GamesViewModel.DailyCard, online: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
            .shadow(4.dp, shape)
            .clip(shape)
            .animateContentSize()
            .background(PaperCard)
            .border(3.dp, PaperEdge, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.daily), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(dayTitle(daily.date), color = InkDim, fontSize = 13.sp)
            }
            if (daily.streak > 0) {
                Text(
                    pluralStringResource(Res.plurals.daily_streak_chip, daily.streak, daily.streak),
                    color = Ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(ShowGold).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Text(stringResource(if (online) Res.string.daily_rules else Res.string.daily_rules_alone), color = InkDim, fontSize = 13.sp, lineHeight = 18.sp)
        val result = daily.result
        if (result == null) {
            Text(
                text = stringResource(Res.string.daily_play),
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ShowGold).padding(12.dp),
            )
        } else {
            Text(
                text = stringResource(Res.string.daily_done, result.correct, result.answers.size, points(result.points)),
                color = InkGood,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}
