package n7.ad2.hero.page.internal.info.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.Facet
import n7.ad2.heroes.domain.model.TalentLevel
import org.jetbrains.compose.resources.stringResource

/** Same layout as the in-game tree: level 25 on top, left and right options around the level. */
@Composable
internal fun TalentsSection(talents: List<TalentLevel>) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        talents.sortedByDescending { it.level }.forEachIndexed { index, talent ->
            if (index > 0) VSpace(6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TalentOption(talent.left, TextAlign.End, Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(34.dp)
                        .border(1.5.dp, InfoColors.pure, RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center,
                ) {
                    // a large font must not push the digits out of the ring
                    NumberText(talent.level.toString(), fontSize = with(LocalDensity.current) { minOf(20.sp.toDp(), 22.dp).toSp() }, color = InfoColors.pure)
                }
                TalentOption(talent.right, TextAlign.Start, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TalentOption(text: String, align: TextAlign, modifier: Modifier) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 44.dp)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = if (align == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Text(text, style = AppTheme.style.body.copy(lineHeight = 16.sp), color = AppTheme.color.textColor, textAlign = align)
    }
}

@Composable
internal fun FacetsSection(facets: List<Facet>) {
    SectionBody {
        facets.forEachIndexed { index, facet ->
            if (index > 0) InfoDivider(Modifier.padding(vertical = 10.dp))
            Text(facet.name, style = AppTheme.style.H5, fontWeight = FontWeight.Bold, color = AppTheme.color.textColor)
            if (facet.description.isNotEmpty()) {
                VSpace(4.dp)
                RichText(facet.description, color = AppTheme.color.textSecondaryColor)
            }
        }
    }
}

@Composable
internal fun LoreSection(bio: String, trivia: List<String>) {
    SectionBody {
        if (bio.isNotEmpty()) {
            Caption(stringResource(Res.string.hero_fragment_bio))
            VSpace(6.dp)
            RichText(text = bio, color = AppTheme.color.textSecondaryColor)
        }
        if (trivia.isNotEmpty()) {
            if (bio.isNotEmpty()) VSpace(20.dp)
            Caption(stringResource(Res.string.hero_fragment_trivia))
            VSpace(6.dp)
            trivia.forEach { fact -> BulletText(fact, color = AppTheme.color.textColor) }
        }
    }
}
