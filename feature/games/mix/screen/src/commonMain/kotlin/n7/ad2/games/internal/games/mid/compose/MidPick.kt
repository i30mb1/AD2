package n7.ad2.games.internal.games.mid.compose

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.Appear
import n7.ad2.games.internal.compose.Fold
import n7.ad2.games.internal.compose.GamePicture
import n7.ad2.games.internal.compose.GoldColor
import n7.ad2.games.internal.compose.LineColor
import n7.ad2.games.internal.compose.Unfold
import n7.ad2.games.internal.compose.pressClickable
import n7.ad2.games.internal.compose.pressSelectable
import n7.ad2.games.internal.games.mid.BotLevel
import n7.ad2.games.internal.games.mid.MidHero
import n7.ad2.games.internal.games.mid.MidViewModel
import n7.ad2.games.internal.paper.Ink
import n7.ad2.games.internal.paper.InkDim
import n7.ad2.games.internal.paper.PaperCard
import n7.ad2.games.internal.paper.PaperEdge
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** From this width the heroes stand in one row: a phone on its side and an iPad */
private val FourInRow = 600.dp

/** Before the lane: a hero, and in solo a bot of some level or training; over the network both say they are ready */
@Composable
internal fun ColumnScope.MidPick(state: MidViewModel.State, actions: MidActions) {
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(Res.string.mid), color = AppTheme.color.textColor, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(Res.string.mid_pick_hint), color = AppTheme.color.textSecondaryColor, fontSize = 13.sp, lineHeight = 18.sp)
        BoxWithConstraints(Modifier.selectableGroup()) {
            val inRow = if (maxWidth < FourInRow) 2 else 4
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                state.heroes.chunked(inRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { hero ->
                            HeroCard(hero, isSelected = hero == state.myHero, isEnabled = !state.myReady, onClick = { actions.onPickHero(hero) }, Modifier.weight(1f))
                        }
                        repeat(inRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (state.mode == GameMode.SOLO) SoloOptions(state, actions) else PeerStatus(state)
    }
    Spacer(Modifier.height(12.dp))
    GoButton(state, actions)
}

@Composable
private fun HeroCard(hero: MidHero, isSelected: Boolean, isEnabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val edge by animateColorAsState(if (isSelected) GoldColor else PaperEdge, label = "hero")
    Column(
        modifier = modifier
            .pressSelectable(selected = isSelected, enabled = isEnabled, onClick = onClick)
            .clip(shape)
            .background(PaperCard)
            .border(3.dp, edge, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GamePicture(
            source = hero.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(10.dp)),
        )
        Row(verticalAlignment = Alignment.Bottom) {
            // a long name on a narrow card is written smaller, not cut
            BasicText(
                text = hero.name,
                style = LocalTextStyle.current.merge(color = Ink, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp),
            )
            Text(stringResource(if (hero.projectileSpeed > 0) Res.string.mid_ranged else Res.string.mid_melee), color = InkDim, fontSize = 11.sp)
        }
        Stat(stringResource(Res.string.mid_damage), hero.damage.toString())
        Stat(stringResource(Res.string.mid_swing), stringResource(Res.string.mid_seconds, seconds(hero.attackPointMs.toLong())))
        Stat(stringResource(Res.string.mid_projectile), if (hero.projectileSpeed > 0) hero.projectileSpeed.toString() else stringResource(Res.string.mid_no_projectile))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Row {
        Text(label, color = InkDim, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(value, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SoloOptions(state: MidViewModel.State, actions: MidActions) {
    // one block: the levels fold away for the training without leaving a gap
    Column {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice(stringResource(Res.string.mid_vs_bot), isSelected = !state.training, Modifier.weight(1f)) { actions.onPickLevel(state.level) }
            Choice(stringResource(Res.string.mid_training), isSelected = state.training, Modifier.weight(1f), onClick = actions.onPickTraining)
        }
        Appear(visible = !state.training, enter = Unfold, exit = Fold) {
            Row(Modifier.selectableGroup().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotLevel.entries.forEach { level ->
                    Choice(stringResource(level.label()), isSelected = level == state.level, Modifier.weight(1f), small = true) { actions.onPickLevel(level) }
                }
            }
        }
        Crossfade(targetState = state.training, modifier = Modifier.padding(top = 14.dp), label = "mode hint") { training ->
            Text(stringResource(if (training) Res.string.mid_training_hint else Res.string.mid_rules_line), color = AppTheme.color.textSecondaryColor, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PeerStatus(state: MidViewModel.State) {
    val peer = state.peerName.orEmpty()
    val peerHero = state.peerHero
    val text = if (state.peerReady && peerHero != null) stringResource(Res.string.mid_peer_ready, peer, peerHero.name) else stringResource(Res.string.mid_peer_picking, peer)
    Text(text, color = AppTheme.color.textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Text(
        stringResource(if (state.mode == GameMode.COOP) Res.string.mid_coop_hint else Res.string.mid_versus_hint),
        color = AppTheme.color.textSecondaryColor,
        fontSize = 12.sp,
    )
}

@Composable
private fun Choice(text: String, isSelected: Boolean, modifier: Modifier, small: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val paper by animateColorAsState(if (isSelected) PaperCard else Color.Transparent, label = "choice")
    val line by animateColorAsState(if (isSelected) Color.Transparent else LineColor, label = "choice line")
    val ink by animateColorAsState(if (isSelected) Ink else AppTheme.color.textColor, label = "choice ink")
    Text(
        text = text,
        color = ink,
        fontSize = if (small) 12.sp else 14.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .heightIn(min = if (small) 40.dp else 48.dp)
            .pressSelectable(selected = isSelected, onClick = onClick)
            .clip(shape)
            .background(paper)
            .border(1.dp, line, shape)
            .padding(vertical = if (small) 11.dp else 14.dp),
    )
}

@Composable
private fun GoButton(state: MidViewModel.State, actions: MidActions) {
    val waiting = state.mode != GameMode.SOLO && state.myReady
    val text = when {
        state.mode == GameMode.SOLO -> stringResource(Res.string.mid_go)
        waiting -> stringResource(Res.string.mid_waiting, state.peerName.orEmpty())
        else -> stringResource(Res.string.mid_ready)
    }
    val enabled = state.heroes.isNotEmpty() && !waiting
    val paper by animateColorAsState(if (enabled) GoldColor else LineColor, label = "go")
    val ink by animateColorAsState(if (enabled) Ink else AppTheme.color.textSecondaryColor, label = "go ink")
    Text(
        text = text,
        color = ink,
        fontSize = 16.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(enabled = enabled, onClick = actions.onReady)
            .clip(RoundedCornerShape(14.dp))
            .background(paper)
            .padding(vertical = 16.dp),
    )
}

private fun BotLevel.label(): StringResource = when (this) {
    BotLevel.EASY -> Res.string.mid_level_easy
    BotLevel.MEDIUM -> Res.string.mid_level_medium
    BotLevel.PRO -> Res.string.mid_level_pro
}
