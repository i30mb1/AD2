package n7.ad2.companion.internal.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import n7.ad2.companion.engine.Enemy
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.Phase
import n7.ad2.feature.companion.ui.R

/** Who plays against: in colour while they are on the map, then grey with the seconds nobody has seen them. */
@Composable
internal fun Enemies(match: LiveMatch, modifier: Modifier = Modifier) {
    if (match.enemies.isEmpty()) return
    val isPlaying = match.phase == Phase.PLAY
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        if (!isPlaying) Body(stringResource(R.string.companion_against), 18, color = Palette.dim, weight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            match.enemies.forEach { EnemyFace(it, isPlaying, Modifier.weight(1f, fill = false).widthIn(max = if (isPlaying) 60.dp else 72.dp)) }
        }
    }
}

@Composable
private fun EnemyFace(enemy: Enemy, isPlaying: Boolean, modifier: Modifier) {
    val unseen = enemy.unseen
    val isMissing = isPlaying && !enemy.isDead && (unseen == null || unseen >= MISSING_AFTER)
    val isGrey = isPlaying && (enemy.isDead || isMissing)
    val words = when {
        !isPlaying -> enemy.hero.name
        enemy.isDead -> stringResource(R.string.companion_enemy_dead, enemy.hero.name)
        unseen == null -> stringResource(R.string.companion_enemy_unknown, enemy.hero.name)
        isMissing -> stringResource(R.string.companion_enemy_unseen, enemy.hero.name, unseen)
        else -> stringResource(R.string.companion_enemy_seen, enemy.hero.name)
    }
    val shape = RoundedCornerShape(7.dp)
    Box(modifier.aspectRatio(16 / 9f).clip(shape).background(Color(0xFF1C1715)).semantics { contentDescription = words }, Alignment.Center) {
        AsyncImage(
            model = heroPicture(enemy.hero),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().alpha(if (enemy.isDead && isPlaying) .18f else if (isGrey) .4f else 1f),
            contentScale = ContentScale.Crop,
            colorFilter = if (isGrey) grey else null,
        )
        Box(Modifier.fillMaxSize().pictureEdge(shape))
        when {
            enemy.isDead && isPlaying -> Glyph(R.drawable.companion_ic_cross, 20.dp, color = Palette.dim)
            isMissing && unseen != null -> Number(if (unseen > LONGEST) "$LONGEST+" else "$unseen", 24, Modifier.padding(top = 1.dp))
        }
    }
}

private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** A step behind a tree is not a reason to look at the phone. */
private const val MISSING_AFTER = 5
private const val LONGEST = 99
