package n7.ad2.hero.page.internal.pager

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.Picture
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.SegmentedTabs
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.hero.page.internal.LimitedFont
import n7.ad2.hero.page.internal.OneLineText
import n7.ad2.hero.page.internal.info.components.AttributeIcon
import n7.ad2.hero.page.internal.info.components.InfoColors
import n7.ad2.hero.page.internal.info.components.format
import n7.ad2.hero.page.internal.info.components.label
import n7.ad2.hero.page.resources.*
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.HeroAttributes
import n7.ad2.heroes.domain.model.HeroDescription
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val BANNER_HEIGHT = 172.dp
internal val TOOLBAR_HEIGHT = 56.dp
private const val ROLES_IN_BANNER = 2

/** More than any phone is wide. */
private val ART_WIDTH = 450.dp
private const val MAX_FONT_SCALE = 1.35f

/**
 * Hero art with the name, the short facts and the attributes. [collapse] 0 is the open banner, 1 is a plain
 * toolbar with a small avatar: the banner folds while a tab's list scrolls, so the page keeps its height for content.
 * It changes every frame of a scroll, so it is read where things are placed and drawn, not where they are composed.
 */
@Composable
internal fun HeroBanner(
    heroName: String,
    artUrl: String,
    description: HeroDescription?,
    collapse: () -> Float,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    // the details fade out in the first half of the fold, the toolbar avatar fades in during the second half
    val fadeOut = Modifier.graphicsLayer { alpha = (1f - collapse() * 2f).coerceIn(0f, 1f) }
    val fadeIn = Modifier.graphicsLayer { alpha = (collapse() * 2f - 1f).coerceIn(0f, 1f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .foldedHeight(collapse)
            .clip(androidx.compose.ui.graphics.RectangleShape),
    ) {
        // the art is small: it fills the banner of a phone, on a wide screen it stands at the right
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .widthIn(max = ART_WIDTH)
                .fillMaxWidth()
                .height(BANNER_HEIGHT),
        ) {
            Picture(
                source = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - collapse() },
            )
            ArtShade()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TOOLBAR_HEIGHT)
                .padding(start = 10.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TileButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(Res.string.hero_back),
                onClick = onBack,
                modifier = Modifier.clip(StyleKit.tileShape).drawBehind { drawRect(Color.Black, alpha = 0.4f * (1f - collapse())) },
                background = Color.Transparent,
            )
            Picture(
                source = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .then(fadeIn)
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AppTheme.color.surface),
            )
            OneLineText(
                text = heroName,
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Black, color = AppTheme.color.textColor),
                smallest = 10.dp,
                modifier = Modifier
                    .weight(1f)
                    .then(fadeIn)
                    .padding(start = 10.dp, end = if (trailing != null) 8.dp else 0.dp),
            )
            trailing?.invoke()
        }
        // the banner does not grow, so its words stop growing before they leave it
        LimitedFont(MAX_FONT_SCALE) {
            Column(
                modifier = Modifier
                    // the height of the banner changes every frame of the fold, the words are not measured again for it
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .padding(start = 16.dp, end = 16.dp, top = 58.dp)
                    .fillMaxWidth()
                    .then(fadeOut),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (description != null) {
                        AttributeIcon(description.primaryAttribute, Modifier.size(22.dp))
                        Box(Modifier.width(6.dp))
                    }
                    OneLineText(
                        text = heroName,
                        style = LocalTextStyle.current.copy(fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.4).sp, color = AppTheme.color.textColor),
                        smallest = 18.dp,
                    )
                }
                if (description != null) {
                    OneLineText(facts(description), AppTheme.style.body.copy(color = AppTheme.color.textColor.copy(alpha = 0.86f)), smallest = 9.dp)
                    Attributes(description.attributes, description.primaryAttribute)
                }
            }
        }
    }
}

/** Dark on the left under the words and fading into the page at the bottom. An art that does not fill the banner has no edges at its sides. */
@Composable
private fun ArtShade() {
    val page = AppTheme.color.background
    Box(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val isWhole = size.width < ART_WIDTH.roundToPx()
                val sides = if (isWhole) {
                    Brush.horizontalGradient(0f to page.copy(alpha = 0.92f), 0.45f to page.copy(alpha = 0.55f), 0.8f to Color.Transparent)
                } else {
                    Brush.horizontalGradient(0f to page, 0.35f to page.copy(alpha = 0.35f), 0.6f to Color.Transparent, 0.8f to Color.Transparent, 1f to page)
                }
                val bottom = Brush.verticalGradient(0f to page.copy(alpha = 0.35f), 0.35f to Color.Transparent, 0.75f to page.copy(alpha = 0.75f), 1f to page)
                onDrawBehind {
                    drawRect(sides)
                    drawRect(bottom)
                }
            },
    )
}

private fun Modifier.foldedHeight(collapse: () -> Float): Modifier = layout { measurable, constraints ->
    val height = constraints.constrainHeight(lerp(BANNER_HEIGHT, TOOLBAR_HEIGHT, collapse()).roundToPx())
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, height) { placeable.place(0, 0) }
}

/** "Melee · Complexity 1/3 · Carry, Escape": the strongest roles only, the rest is in the "Info" tab. */
@Composable
private fun facts(description: HeroDescription): String {
    val roles = description.roles
        .sortedByDescending { it.level }
        .take(ROLES_IN_BANNER)
        .map { stringResource(it.role.label) }
    return buildList {
        add(stringResource(description.attackType.label))
        add("${stringResource(Res.string.complexity)} ${description.complexity}/3")
        if (roles.isNotEmpty()) add(roles.joinToString(", "))
    }.joinToString(" · ")
}

@Composable
private fun Attributes(attributes: HeroAttributes, primary: HeroAttribute) {
    val isUniversal = primary == HeroAttribute.UNIVERSAL
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Attribute(Res.drawable.strength, attributes.strength, attributes.strengthGain, InfoColors.strength, isUniversal || primary == HeroAttribute.STRENGTH)
        Attribute(Res.drawable.agility, attributes.agility, attributes.agilityGain, InfoColors.agility, isUniversal || primary == HeroAttribute.AGILITY)
        Attribute(Res.drawable.intelligence, attributes.intelligence, attributes.intelligenceGain, InfoColors.intelligence, isUniversal || primary == HeroAttribute.INTELLIGENCE)
    }
}

/** The primary attribute is painted in its color, the others stay white. */
@Composable
private fun Attribute(icon: DrawableResource, base: Double, gain: Double, color: Color, isPrimary: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(14.dp))
        NumberText(base.format(), fontSize = 22.sp, color = if (isPrimary) color else AppTheme.color.textColor, modifier = Modifier.padding(start = 5.dp))
        NumberText("+${gain.format()}", fontSize = 16.sp, color = color, modifier = Modifier.padding(start = 4.dp))
    }
}

/** The tabs of the page as one tile, the open one is filled with the accent color like every picked thing in the app. */
@Composable
internal fun HeroPageTabs(titles: List<String>, selected: Int, onSelect: (index: Int) -> Unit) {
    SegmentedTabs(
        titles = titles,
        selected = selected,
        onSelect = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
