package n7.ad2.drawer.menu

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.core.ui.fixedText
import n7.ad2.drawer.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val dimColor = Color(0xFF8E9297)
private val newMarkColor = Color(0xFFD32F2F)
private val cardShape = RoundedCornerShape(10.dp)
private val iconShape = RoundedCornerShape(8.dp)

/** From the edge of the screen to the cards. */
val menuEdge = 12.dp
val menuCardWidth = 186.dp

/** A phone on its side has less. */
private val LOW = 480.dp

/** With less the tile of the device leaves its place to the cards. */
private val TILE_FROM = 690.dp

/** What seven cards with the tile take. A usual phone has less: the lines come closer so that every section is seen at once. */
private val ROOMY = 830.dp

private const val THOUSAND = 1_000
private const val MILLION = 1_000_000
private const val WHOLE_FROM = 10

/** The picture behind the menu. */
@Composable
fun MenuBackground() = Image(painterResource(Res.drawable.menu_background), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())

/**
 * The menu under the screen: the logo, a card per section, the device tile and the version.
 * The parts go in one column with flexible gaps, so on a short screen they come closer instead of overlapping.
 *
 * @param versionStart the room for a button of the one who shows the menu, it is before the version
 */
@Composable
fun DrawerMenu(
    menu: List<VOMenu>,
    performance: List<VOPerformance>,
    isJank: Boolean?,
    version: String,
    onMenuClicked: (VOMenu) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = menuCardWidth,
    versionStart: Dp = menuEdge + 4.dp,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val isLow = maxHeight < LOW
        val fontScale = LocalDensity.current.fontScale
        val isTight = maxHeight < ROOMY * fontScale
        val hasTile = maxHeight >= TILE_FROM * fontScale
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = menuEdge, top = if (isLow) 12.dp else 24.dp, bottom = if (isLow) 40.dp else 72.dp),
        ) {
            Column(modifier = Modifier.padding(start = 4.dp)) {
                Text(text = "AD2", fontFamily = StyleKit.numberFont, fontSize = 44.sp, lineHeight = 44.sp, letterSpacing = 1.sp, color = AppTheme.color.primary)
                if (!isLow) Tagline()
            }
            Box(modifier = Modifier.weight(1f).padding(vertical = if (isLow) 4.dp else 12.dp), contentAlignment = Alignment.CenterStart) {
                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .clip(cardShape)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (isLow) 4.dp else if (isTight) 6.dp else 8.dp),
                ) {
                    menu.forEach { item -> MenuCard(item, isTight, onClick = { onMenuClicked(item) }) }
                }
            }
            if (performance.isNotEmpty() && hasTile) DeviceTile(performance, isJank, modifier = Modifier.width(cardWidth))
        }
        Text(
            text = version,
            fontSize = 11.sp,
            color = dimColor,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = versionStart, bottom = if (isLow) 12.dp else 29.dp),
        )
    }
}

@Composable
private fun Tagline() = Text(
    text = stringResource(Res.string.menu_tagline).uppercase(),
    fontSize = 10.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 1.6.sp,
    color = dimColor,
)

@Composable
private fun MenuCard(item: VOMenu, isTight: Boolean, onClick: () -> Unit) {
    val accent = AppTheme.color.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isEnable) 1f else 0.5f)
            .clip(cardShape)
            .background(AppTheme.color.surface.copy(alpha = if (item.isSelected) 0.95f else 0.55f))
            .border(1.dp, if (item.isSelected) accent else Color.White.copy(alpha = 0.04f), cardShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = item.isSelected }
            .padding(horizontal = 10.dp, vertical = if (isTight) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(iconShape)
                .background(if (item.isSelected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            val icon = item.type.icon()
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = if (item.isSelected) accent else dimColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(start = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.type.title(),
                    fontSize = 15.sp,
                    lineHeight = if (isTight) 20.sp else TextUnit.Unspecified,
                    letterSpacing = 0.sp,
                    fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.isSelected) AppTheme.color.textColor else Color(0xFFDCDDDE),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isNew) NewMark(Modifier.padding(start = 8.dp))
            }
            val info = item.info
            Text(
                text = if (info != null) infoText(info) else stringResource(item.subtitle),
                fontSize = 11.sp,
                lineHeight = if (isTight) 16.sp else TextUnit.Unspecified,
                letterSpacing = 0.sp,
                color = if (info != null && info.isHighlighted) accent else dimColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NewMark(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.menu_new),
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(newMarkColor)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun infoText(info: VOMenuInfo): String = when (info) {
    is VOMenuInfo.Heroes -> pluralStringResource(Res.plurals.menu_heroes_count, info.count, info.count)
    is VOMenuInfo.Items -> pluralStringResource(Res.plurals.menu_items_count, info.count, info.count)
    is VOMenuInfo.News -> pluralStringResource(Res.plurals.menu_news_unread, info.unread, info.unread)
    is VOMenuInfo.LiveMatches -> pluralStringResource(Res.plurals.menu_live_matches, info.count, info.count)
    is VOMenuInfo.Viewers -> stringResource(Res.string.menu_viewers, shortText(info.count))
}

/** "841", "1,2 тыс.", "48 тыс.", "1,2 млн" */
@Composable
private fun shortText(count: Int): String = when {
    count < THOUSAND -> count.toString()
    count < MILLION -> stringResource(Res.string.menu_thousands, short(count, THOUSAND))
    else -> stringResource(Res.string.menu_millions, short(count, MILLION))
}

/** The rest is cut off, not rounded: 999 999 is never "1000 тыс.". */
private fun short(count: Int, unit: Int): String {
    val whole = count / unit
    val tenth = count % unit / (unit / 10)
    return if (whole >= WHOLE_FROM || tenth == 0) whole.toString() else fixedText(whole + tenth / 10.0, digits = 1)
}

/** Live and unread numbers are painted in the accent color, plain counts stay grey. */
private val VOMenuInfo.isHighlighted: Boolean
    get() = this is VOMenuInfo.LiveMatches || this is VOMenuInfo.Viewers || this is VOMenuInfo.News

/** A section this version of the app does not know has only the name the server gave. */
@Composable
fun VOMenuType.title(): String = when (this) {
    VOMenuType.COMPANION -> stringResource(Res.string.menu_companion)
    VOMenuType.HEROES -> stringResource(Res.string.menu_heroes)
    VOMenuType.ITEMS -> stringResource(Res.string.menu_items)
    VOMenuType.NEWS -> stringResource(Res.string.menu_news)
    VOMenuType.TOURNAMENTS -> stringResource(Res.string.menu_tournaments)
    VOMenuType.STREAMS -> stringResource(Res.string.menu_streams)
    VOMenuType.GAMES -> stringResource(Res.string.menu_games)
    VOMenuType.UNKNOWN -> name
}

private val VOMenu.subtitle: StringResource
    get() = when {
        !isEnable || type == VOMenuType.UNKNOWN -> Res.string.menu_disabled
        type == VOMenuType.COMPANION -> Res.string.menu_companion_subtitle
        type == VOMenuType.HEROES -> Res.string.menu_heroes_subtitle
        type == VOMenuType.ITEMS -> Res.string.menu_items_subtitle
        type == VOMenuType.NEWS -> Res.string.menu_news_subtitle
        type == VOMenuType.TOURNAMENTS -> Res.string.menu_tournaments_subtitle
        type == VOMenuType.STREAMS -> Res.string.menu_streams_subtitle
        else -> Res.string.menu_games_subtitle
    }

private fun VOMenuType.icon(): DrawableResource? = when (this) {
    VOMenuType.COMPANION -> Res.drawable.menu_companion
    VOMenuType.HEROES -> Res.drawable.menu_heroes
    VOMenuType.ITEMS -> Res.drawable.menu_items
    VOMenuType.NEWS -> Res.drawable.menu_news
    VOMenuType.TOURNAMENTS -> Res.drawable.menu_tournaments
    VOMenuType.STREAMS -> Res.drawable.menu_streams
    VOMenuType.GAMES -> Res.drawable.menu_games
    VOMenuType.UNKNOWN -> null
}
