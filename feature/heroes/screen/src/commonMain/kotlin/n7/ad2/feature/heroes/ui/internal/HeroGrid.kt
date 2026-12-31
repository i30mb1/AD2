package n7.ad2.feature.heroes.ui.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.view.SectionTitle
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val HERO_IMAGE_RATIO = 256f / 144f
private val MIN_TILE_WIDTH = 132.dp
private val GAP = 6.dp

/** The air at both sides of the grid. */
internal val LIST_SIDE = 4.dp

/** "Dawnbreaker" is whole on such a tile with letters of the usual size. */
private val NARROWEST_TILE = 90.dp

/** The upper of two lines of a name lies on a picture that may be light. */
private val nameShade = Brush.verticalGradient(0.3f to Color.Transparent, 0.6f to Color.Black.copy(alpha = 0.45f), 1f to Color.Black.copy(alpha = 0.8f))

/**
 * Portraits with the names on them, by attribute.
 *
 * @param contentPadding with [LIST_SIDE] at the sides
 * @param top stands over the heroes and is scrolled away with them
 */
@Composable
internal fun HeroGrid(
    groups: List<HeroGroup>,
    state: LazyGridState,
    contentPadding: PaddingValues,
    onHeroClick: (hero: VOHero.Body) -> Unit,
    modifier: Modifier = Modifier,
    top: LazyGridScope.() -> Unit = {},
) {
    BoxWithConstraints(modifier) {
        val perRow = (maxWidth / MIN_TILE_WIDTH).toInt().coerceAtLeast(3)
        val tile = (maxWidth - LIST_SIDE * 2 - GAP * (perRow - 1)) / perRow
        // the largest letters of Android do not grow over what a tile can hold
        val textScale = minOf(1f, tile / (NARROWEST_TILE * LocalDensity.current.fontScale))
        // one for all the tiles: it has many lines, and each of its own would draw them again
        val placeholder = painterResource(Res.drawable.hero_placeholder)
        LazyVerticalGrid(
            columns = GridCells.Fixed(perRow),
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            top()
            groups.forEach { group ->
                item(key = "header_${group.attribute}", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    SectionTitle(stringResource(group.attribute.title), Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 2.dp), trailing = group.heroes.size.toString())
                }
                items(group.heroes, key = { "${group.attribute}_${it.name}" }, contentType = { "hero" }) { hero -> HeroCard(hero, placeholder, textScale, onHeroClick) }
            }
        }
    }
}

internal val HeroAttribute.title: StringResource
    get() = when (this) {
        HeroAttribute.STRENGTH -> Res.string.heroes_strength
        HeroAttribute.AGILITY -> Res.string.heroes_agility
        HeroAttribute.INTELLIGENCE -> Res.string.heroes_intelligence
        HeroAttribute.UNIVERSAL -> Res.string.heroes_universal
    }

@Composable
private fun HeroCard(hero: VOHero.Body, placeholder: Painter, textScale: Float, onHeroClick: (hero: VOHero.Body) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(HERO_IMAGE_RATIO)
            .clip(StyleKit.chipShape)
            .background(StyleKit.tile)
            .clickable(role = Role.Button) { onHeroClick(hero) },
    ) {
        Picture(
            modifier = Modifier.fillMaxSize(),
            source = hero.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = placeholder,
        )
        Box(Modifier.fillMaxSize().background(nameShade))
        Text(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, end = 6.dp, bottom = 5.dp),
            text = hero.name,
            fontSize = 12.sp * textScale,
            lineHeight = 13.sp * textScale,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
