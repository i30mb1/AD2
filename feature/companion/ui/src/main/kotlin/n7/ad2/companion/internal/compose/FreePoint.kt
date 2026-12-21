package n7.ad2.companion.internal.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import n7.ad2.catalog.GameData
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.Skill
import n7.ad2.companion.internal.data.HeroTalents
import n7.ad2.feature.companion.ui.R

/** Where to put a free point. The next advice takes the place of the one that is done. */
@Composable
internal fun FreePoint(match: LiveMatch, areKeysOn: Boolean) {
    val talents = heroTalents(match.hero)
    AnimatedContent(
        targetState = match.skill,
        transitionSpec = { fadeIn(tween(COMES, easing = EaseOut)) + slideInVertically(tween(COMES, easing = EaseOut)) { it / 6 } togetherWith fadeOut(tween(GOES, easing = EaseOut)) },
        contentAlignment = Alignment.BottomStart,
        label = "skill",
    ) { skill -> if (skill != null) SkillLine(skill, (skill as? Skill.Talent)?.let { talents?.text(it) }, areKeysOn) }
}

/** @param talent what the talent gives, null when nobody knows */
@Composable
internal fun SkillLine(skill: Skill, talent: String?, areKeysOn: Boolean) {
    Row(Modifier.padding(bottom = 22.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        SkillPicture(skill)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Body(if (talent == null) stringResource(R.string.companion_skill) else skill.advice, 18, color = Palette.gold, weight = FontWeight.Medium)
                if (areKeysOn) Keys(skill)
            }
            Body(talent ?: skill.title, 22, weight = FontWeight.SemiBold, maxLines = 2)
        }
    }
}

private val Skill.title: String
    @Composable get() = when (this) {
        is Skill.Ability -> name
        is Skill.Talent -> when (side) {
            Skill.Side.LEFT -> stringResource(R.string.companion_talent_left)
            Skill.Side.RIGHT -> stringResource(R.string.companion_talent_right)
            null -> stringResource(R.string.companion_talent_level, level)
        }
    }

private val Skill.advice: String
    @Composable get() = stringResource(
        when ((this as? Skill.Talent)?.side) {
            Skill.Side.LEFT -> R.string.companion_skill_talent_left
            Skill.Side.RIGHT -> R.string.companion_skill_talent_right
            null -> R.string.companion_skill
        },
    )

/** Ctrl is held with the key of an ability. The tree of talents is opened first, then 1 is its left side and 2 the right one. */
@Composable
private fun Keys(skill: Skill) {
    val keys = when (skill) {
        is Skill.Ability -> listOf("Ctrl", skill.key?.toString() ?: return)
        is Skill.Talent -> listOfNotNull("U", skill.side?.let { if (it == Skill.Side.LEFT) "1" else "2" })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        keys.forEachIndexed { index, key ->
            if (index > 0 && skill is Skill.Ability) Body("+", 15, color = Palette.dim)
            Box(Modifier.background(Palette.ink, keyShape).border(1.dp, Color(0xFF8E8478), keyShape).padding(horizontal = 6.dp), Alignment.Center) {
                Body(key, 15, Modifier.widthIn(min = 12.dp), Palette.dark, FontWeight.Bold, TextAlign.Center)
            }
        }
    }
}

@Composable
private fun SkillPicture(skill: Skill) {
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.size(60.dp).clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF3A2F25), Color(0xFF241D18))))) {
        when (skill) {
            is Skill.Ability -> AsyncImage("file:///android_asset/images/abilities/${skill.valve}.webp", null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            is Skill.Talent -> Canvas(Modifier.fillMaxSize()) { tree(skill) }
        }
        Box(Modifier.fillMaxSize().pictureEdge(shape))
    }
}

/** The tree of talents as in the game: the level 10 is at the bottom, what is taken is warm, what to take shines. */
private fun DrawScope.tree(talent: Skill.Talent) {
    val middle = size.width / 2
    fun height(tier: Int) = size.height * (.78f - .16f * tier)
    val width = 2.4.dp.toPx()
    val grown = talent.taken.maxOrNull()?.let { (it - 10) / 5 } ?: -1
    drawLine(WOOD, Offset(middle, size.height * .9f), Offset(middle, height(3)), width, StrokeCap.Round)
    if (grown >= 0) drawLine(TAKEN, Offset(middle, size.height * .9f), Offset(middle, height(grown)), width, StrokeCap.Round)
    for (tier in 0..3) {
        val level = 10 + tier * 5
        for (side in Skill.Side.entries) {
            val isNext = level == talent.level && (talent.side == null || talent.side == side)
            val reach = size.width * (.36f - .06f * tier) * if (side == Skill.Side.LEFT) -1 else 1
            val from = Offset(middle, height(tier))
            val to = Offset(middle + reach, from.y - size.height * .13f)
            val branch = Path().apply {
                moveTo(from.x, from.y)
                quadraticTo(middle + reach * .75f, from.y - size.height * .02f, to.x, to.y)
            }
            if (isNext) drawCircle(Brush.radialGradient(listOf(Palette.gold.copy(alpha = .55f), Color.Transparent), to, 11.dp.toPx()), 11.dp.toPx(), to)
            drawPath(branch, if (isNext) Palette.gold else WOOD, style = Stroke(width, cap = StrokeCap.Round))
            drawCircle(if (isNext) Palette.gold else WOOD, (if (isNext) 4 else 2).dp.toPx(), to)
        }
        if (level in talent.taken) drawCircle(TAKEN, 2.6.dp.toPx(), Offset(middle, height(tier)))
    }
}

/** Names of the talents come from the hero page, they are read once for a hero. */
@Composable
private fun heroTalents(hero: Hero?): HeroTalents? {
    val context = LocalContext.current.applicationContext
    val language = if (LocalConfiguration.current.locales[0].language == "ru") "ru" else "en"
    val talents by produceState<HeroTalents?>(null, hero?.key, language) {
        value = null
        if (hero != null) {
            value = withContext(Dispatchers.IO) {
                try {
                    HeroTalents.parse(GameData.open(context, "heroes/${hero.key}/$language/description.json").use { it.readBytes().decodeToString() })
                } catch (_: IOException) {
                    null
                }
            }
        }
    }
    return talents
}

private val keyShape = RoundedCornerShape(5.dp)
private val WOOD = Color(0xFF6B5B4A)
private val TAKEN = Color(0xFFB98F3A)
private const val COMES = 220
private const val GOES = 140
