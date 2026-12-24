package n7.ad2.hero.page.internal.matchups

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.feature.hero.page.ui.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val CARD_HEROES = 5
private val numberSize = 16.sp

/** The place a letter of "+8%" takes, in its font sizes. */
private const val LETTER_WIDTH = 0.62f

/** Two lists stand side by side when the names have at least this much, a large font needs more. */
private val twoLists = 300.dp
private val strongColor = Color(0xFF8FD17F)
private val weakColor = Color(0xFFFF8A80)

/** What the numbers are made of and how old they are. */
@Composable
internal fun matchupsSource(matchups: VOMatchups): String {
    val locale = LocalConfiguration.current.locales[0]
    val day = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale).format(LocalDate.parse(matchups.day))
    return stringResource(R.string.matchups_source, day)
}

/** The clearest enemies of both sides. A tap opens the full lists with the wiki advice. */
@Composable
internal fun MatchupsCards(matchups: VOMatchups, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(StyleKit.tileShape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            MatchupCard(stringResource(R.string.easy_to_win_heroes), matchups.strong, strongColor, Modifier.weight(1f))
            MatchupCard(stringResource(R.string.hard_to_win_heroes), matchups.weak, weakColor, Modifier.weight(1f))
        }
        Meaning()
    }
}

@Composable
private fun MatchupCard(title: String, heroes: List<VOMatchup>, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, color = color, maxLines = 1)
        BoxWithConstraints {
            // a large font takes the place of the last enemies, the clearest ones stay
            val letters = with(LocalDensity.current) { maxWidth / (numberSize.toDp() * LETTER_WIDTH) }
            val fitting = heroes.take(CARD_HEROES).runningFold(0) { sum, hero -> sum + hero.advantage.length }.count { it <= letters } - 1
            Row {
                heroes.take(fitting).forEach { hero ->
                    Column(Modifier.weight(hero.advantage.length.toFloat()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        AsyncImage(
                            model = hero.imageUrl,
                            contentDescription = hero.heroName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(horizontal = 1.dp)
                                .widthIn(max = 32.dp)
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(StyleKit.tile),
                        )
                        NumberText(hero.advantage, fontSize = numberSize, color = color)
                    }
                }
            }
        }
    }
}

/** All the enemies of both sides with their names and the winrate against each. */
@Composable
internal fun MatchupLists(matchups: VOMatchups, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val isWide = maxWidth >= twoLists * LocalDensity.current.fontScale
        Column {
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MatchupList(stringResource(R.string.easy_to_win_heroes), matchups.strong, strongColor, Modifier.weight(1f))
                    MatchupList(stringResource(R.string.hard_to_win_heroes), matchups.weak, weakColor, Modifier.weight(1f))
                }
            } else {
                MatchupList(stringResource(R.string.easy_to_win_heroes), matchups.strong, strongColor)
                MatchupList(stringResource(R.string.hard_to_win_heroes), matchups.weak, weakColor, Modifier.padding(top = 16.dp))
            }
            Meaning()
        }
    }
}

@Composable
private fun MatchupList(title: String, heroes: List<VOMatchup>, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = title.uppercase(), fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        heroes.forEach { hero ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = hero.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 44.dp, height = 26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(StyleKit.tile),
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    Text(hero.heroName, fontSize = 14.sp, lineHeight = 17.sp, color = AppTheme.color.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.matchups_wins, hero.winrate), fontSize = 11.sp, lineHeight = 14.sp, color = StyleKit.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                NumberText(hero.advantage, fontSize = 18.sp, color = color)
            }
        }
    }
}

@Composable
private fun Meaning() {
    Text(stringResource(R.string.matchups_meaning), Modifier.padding(top = 10.dp), fontSize = 12.sp, lineHeight = 16.sp, color = StyleKit.faint)
}
