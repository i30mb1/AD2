package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import n7.ad2.companion.engine.Enemy
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.Picture
import org.jetbrains.compose.resources.stringResource

/**
 * Who plays against: in colour while they are on the map, then grey with the seconds nobody has seen them.
 *
 * @param danger the strongest of them against the hero of the player, named before the match begins
 * @param onTap the player saw the ultimate of this one; null when nothing can be tapped
 */
@Composable
internal fun Enemies(match: LiveMatch, danger: Hero?, onTap: ((Hero) -> Unit)?, modifier: Modifier = Modifier) {
    if (match.enemies.isEmpty()) return
    val isPlaying = match.phase == Phase.PLAY
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        if (!isPlaying) {
            val words = danger?.let { stringResource(Res.string.companion_danger, it.name) }
            Body(words ?: stringResource(Res.string.companion_against), 18, color = if (danger != null) Palette.pink else Palette.dim, weight = FontWeight.Medium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            match.enemies.forEach { enemy ->
                val isCounted = onTap != null && isPlaying && enemy.hero.ultimate != null
                val label = stringResource(Res.string.companion_ultimate_count)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = if (isPlaying) 60.dp else 72.dp)
                        .then(if (isCounted) Modifier.tap(faceShape, label) { onTap.invoke(enemy.hero) }.heightIn(min = 48.dp) else Modifier.semantics(mergeDescendants = true) {}),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EnemyFace(enemy, isPlaying)
                    enemy.ultimate?.let { UltimateTime(it) }
                    enemy.buyback?.let { BuybackTime(it) }
                }
            }
        }
        // said before the horn: later there is no time to read
        if (onTap != null && match.phase == Phase.START && match.enemies.any { it.hero.ultimate != null }) {
            Body(stringResource(Res.string.companion_ultimate_hint), 16, Modifier.widthIn(max = 340.dp), Palette.dim)
        }
    }
}

@Composable
private fun UltimateTime(seconds: Int) {
    val words = if (seconds > 0) stringResource(Res.string.companion_ultimate_in, clockText(seconds)) else stringResource(Res.string.companion_ultimate_ready)
    Box(Modifier.padding(top = 4.dp).semantics { contentDescription = words }, Alignment.Center) {
        if (seconds > 0) Number(clockText(seconds), 20, color = Palette.gold) else Number(stringResource(Res.string.companion_ultimate), 17, color = Palette.pink, lineHeight = 20)
    }
}

/** Smaller than the ultimate and with its name: the number alone would be taken for one. */
@Composable
private fun BuybackTime(seconds: Int) {
    val words = stringResource(Res.string.companion_enemy_buyback_in, clockText(seconds))
    Column(Modifier.padding(top = 4.dp).semantics { contentDescription = words }, horizontalAlignment = Alignment.CenterHorizontally) {
        Number(stringResource(Res.string.companion_enemy_buyback), 13, color = Palette.dim)
        Number(clockText(seconds), 16, color = Palette.dim)
    }
}

@Composable
private fun EnemyFace(enemy: Enemy, isPlaying: Boolean) {
    val unseen = enemy.unseen
    val isMissing = isPlaying && !enemy.isDead && (unseen == null || unseen >= MISSING_AFTER)
    val isGrey = isPlaying && (enemy.isDead || isMissing)
    val words = when {
        !isPlaying -> enemy.hero.name
        enemy.isDead -> stringResource(Res.string.companion_enemy_dead, enemy.hero.name)
        unseen == null -> stringResource(Res.string.companion_enemy_unknown, enemy.hero.name)
        isMissing -> stringResource(Res.string.companion_enemy_unseen, enemy.hero.name, unseen)
        else -> stringResource(Res.string.companion_enemy_seen, enemy.hero.name)
    }
    Box(Modifier.aspectRatio(16 / 9f).clip(faceShape).background(Color(0xFF1C1715)).semantics { contentDescription = words }, Alignment.Center) {
        Picture(
            source = heroPicture(enemy.hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().alpha(if (enemy.isDead && isPlaying) .18f else if (isGrey) .4f else 1f),
            contentScale = ContentScale.Crop,
            colorFilter = if (isGrey) grey else null,
        )
        Box(Modifier.fillMaxSize().pictureEdge(faceShape))
        when {
            enemy.isDead && isPlaying -> Glyph(Res.drawable.companion_ic_cross, 20.dp, color = Palette.dim)
            isMissing && unseen != null -> Number(if (unseen > LONGEST) "$LONGEST+" else "$unseen", 24, Modifier.padding(top = 1.dp))
        }
    }
}

private val faceShape = RoundedCornerShape(7.dp)
private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** A step behind a tree is not a reason to look at the phone. */
private const val MISSING_AFTER = 5
private const val LONGEST = 99
