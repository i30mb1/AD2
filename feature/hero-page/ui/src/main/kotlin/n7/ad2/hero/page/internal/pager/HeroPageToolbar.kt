package n7.ad2.hero.page.internal.pager

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.core.ui.compose.view.SegmentedTabs
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.compose.view.TileButton
import n7.ad2.feature.hero.page.ui.R
import n7.ad2.hero.page.internal.info.components.AttributeIcon
import n7.ad2.hero.page.internal.info.components.InfoColors
import n7.ad2.hero.page.internal.info.components.format
import n7.ad2.hero.page.internal.info.components.label
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.HeroAttributes
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.HeroRole
import n7.ad2.heroes.domain.model.Role as HeroRoleType

internal val BANNER_HEIGHT = 172.dp
internal val TOOLBAR_HEIGHT = 56.dp
private const val ROLES_IN_BANNER = 2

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
    trailing: (@Composable () -> Unit)? = null,
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    // the details fade out in the first half of the fold, the toolbar avatar fades in during the second half
    val fadeOut = Modifier.graphicsLayer { alpha = (1f - collapse() * 2f).coerceIn(0f, 1f) }
    val fadeIn = Modifier.graphicsLayer { alpha = (collapse() * 2f - 1f).coerceIn(0f, 1f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .foldedHeight(collapse)
            .clip(androidx.compose.ui.graphics.RectangleShape),
    ) {
        AsyncImage(
            model = artUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(BANNER_HEIGHT)
                .graphicsLayer { alpha = 1f - collapse() },
        )
        // the art fills the banner: dark on the left under the text, and fading into the page at the bottom
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to AppTheme.color.background.copy(alpha = 0.92f),
                        0.45f to AppTheme.color.background.copy(alpha = 0.55f),
                        0.8f to Color.Transparent,
                    ),
                )
                .background(
                    Brush.verticalGradient(
                        0f to AppTheme.color.background.copy(alpha = 0.35f),
                        0.35f to Color.Transparent,
                        0.75f to AppTheme.color.background.copy(alpha = 0.75f),
                        1f to AppTheme.color.background,
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TOOLBAR_HEIGHT)
                .padding(start = 10.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TileButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.hero_back),
                onClick = { backDispatcher?.onBackPressed() },
                modifier = Modifier.clip(StyleKit.tileShape).drawBehind { drawRect(Color.Black, alpha = 0.4f * (1f - collapse())) },
                background = Color.Transparent,
            )
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .then(fadeIn)
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AppTheme.color.surface),
            )
            Text(
                text = heroName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = AppTheme.color.textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .then(fadeIn)
                    .padding(start = 10.dp),
            )
            trailing?.invoke()
        }
        Column(
            modifier = Modifier
                .padding(start = 16.dp, top = 58.dp)
                .width(300.dp)
                .then(fadeOut),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (description != null) {
                    AttributeIcon(description.primaryAttribute, Modifier.size(22.dp))
                    Box(Modifier.width(6.dp))
                }
                Text(
                    text = heroName,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                    color = AppTheme.color.textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (description != null) {
                Text(
                    text = facts(description),
                    style = AppTheme.style.body,
                    color = AppTheme.color.textColor.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Attributes(description.attributes, description.primaryAttribute)
            }
        }
    }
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
        add("${stringResource(R.string.complexity)} ${description.complexity}/3")
        if (roles.isNotEmpty()) add(roles.joinToString(", "))
    }.joinToString(" · ")
}

@Composable
private fun Attributes(attributes: HeroAttributes, primary: HeroAttribute) {
    val isUniversal = primary == HeroAttribute.UNIVERSAL
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Attribute(R.drawable.strength, attributes.strength, attributes.strengthGain, InfoColors.strength, isUniversal || primary == HeroAttribute.STRENGTH)
        Attribute(R.drawable.agility, attributes.agility, attributes.agilityGain, InfoColors.agility, isUniversal || primary == HeroAttribute.AGILITY)
        Attribute(R.drawable.intelligence, attributes.intelligence, attributes.intelligenceGain, InfoColors.intelligence, isUniversal || primary == HeroAttribute.INTELLIGENCE)
    }
}

/** The primary attribute is painted in its color, the others stay white. */
@Composable
private fun Attribute(icon: Int, base: Double, gain: Double, color: Color, isPrimary: Boolean) {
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

@Preview
@Composable
private fun HeroBannerPreview() {
    val description = HeroDescription(
        name = "Juggernaut",
        primaryAttribute = HeroAttribute.AGILITY,
        attackType = AttackType.MELEE,
        complexity = 1,
        roles = listOf(HeroRole(HeroRoleType.CARRY, 2), HeroRole(HeroRoleType.ESCAPE, 1), HeroRole(HeroRoleType.PUSHER, 1)),
        attributes = HeroAttributes(20.0, 2.0, 32.0, 2.8, 14.0, 1.4),
    )
    AppTheme(isDarkTheme = true) {
        Column(Modifier.background(AppTheme.color.background)) {
            HeroBanner("Juggernaut", "", description, collapse = { 0f })
            HeroPageTabs(listOf("Инфа", "Реплики", "Гайды"), selected = 0, onSelect = {})
            Box(Modifier.height(16.dp))
            HeroBanner("Juggernaut", "", description, collapse = { 1f })
        }
    }
}
