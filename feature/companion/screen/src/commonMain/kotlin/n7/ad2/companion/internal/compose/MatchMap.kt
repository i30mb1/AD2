package n7.ad2.companion.internal.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import n7.ad2.companion.engine.BuildingKind
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.Point
import n7.ad2.companion.engine.ReplaySide
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.Picture
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The minimap of the game with a numbered gravestone for every death.
 *
 * @param replay null - nobody knows more than the places of the deaths
 * @param playback the moment to show, with a [replay] only
 */
@Composable
internal fun MatchMap(story: MatchStory, replay: MatchReplay?, playback: Playback?, catalog: Catalog, modifier: Modifier = Modifier) {
    MapPicture(story.isRadiant, modifier) { side ->
        if (replay != null && playback != null) {
            Ways(replay, playback)
            Buildings(replay, playback)
        }
        Deaths(story.deaths, playback, side)
        if (replay != null && playback != null) Faces(replay, story.deaths, playback, side, catalog)
    }
}

/**
 * The minimap of the game with the base of the player named.
 *
 * @param areMarksRead they have words of their own for a screen reader
 * @param marks what is on it, by the side of the map; they are above the name of the base
 */
@Composable
internal fun MapPicture(
    isRadiant: Boolean,
    modifier: Modifier = Modifier,
    description: String = stringResource(Res.string.companion_death_map),
    areMarksRead: Boolean = false,
    marks: @Composable (side: Dp) -> Unit,
) {
    val words = if (areMarksRead) Modifier.semantics { contentDescription = description } else Modifier.clearAndSetSemantics { contentDescription = description }
    BoxWithConstraints(modifier.aspectRatio(1f).then(words)) {
        val shape = RoundedCornerShape(18.dp)
        // quieter than in the game, the marks have to be seen first
        Image(painterResource(Res.drawable.companion_map), null, Modifier.fillMaxSize().clip(shape).border(1.dp, Palette.hair, shape), contentScale = ContentScale.Crop, colorFilter = quiet)
        val corner = if (isRadiant) Alignment.BottomStart else Alignment.TopEnd
        Body(stringResource(Res.string.companion_own_base), 13, Modifier.align(corner).padding(10.dp).background(Palette.base.copy(alpha = .75f), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp), weight = FontWeight.Medium)
        marks(maxWidth)
    }
}

@Composable
private fun Deaths(deaths: List<StoryDeath>, playback: Playback?, side: Dp) {
    val apart = GRAVE / side
    val places = remember(deaths, apart) { spread(deaths.map { death -> death.place?.let(::onPicture) }, apart * TOUCHING, apart / 2) }
    places.forEachIndexed { index, place ->
        if (place == null) return@forEachIndexed
        val isNow = Modifier.graphicsLayer {
            val scale = deaths[index].graveSize(playback?.at)
            scaleX = scale
            scaleY = scale
        }
        Grave(index + 1, Modifier.offset(side * place.x - GRAVE / 2, side * place.y - GRAVE / 2).then(isNow))
    }
}

/** The whole way of the player, and the last minute of it while the match is shown. */
@Composable
private fun Ways(replay: MatchReplay, playback: Playback) {
    val player = replay.heroes.first()
    Spacer(
        Modifier.fillMaxSize().clipToBounds().drawWithCache {
            val whole = path(replay.way(player, replay.from.toFloat(), replay.until.toFloat()), size.width)
            val thin = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val thick = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                val at = playback.at
                if (at == null) drawPath(whole, Palette.gold.copy(alpha = .5f), style = thin) else drawPath(path(replay.way(player, at - TRAIL, at), size.width), Palette.gold.copy(alpha = .8f), style = thick)
            }
        },
    )
}

private fun path(pieces: List<List<MapShare>>, side: Float) = Path().apply {
    pieces.forEach { piece ->
        piece.forEachIndexed { index, place ->
            val (x, y) = onPicture(place) * side
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}

/** Towers are big squares, barracks small ones; the fallen leave a dark spot. */
@Composable
private fun Buildings(replay: MatchReplay, playback: Playback) = Canvas(Modifier.fillMaxSize()) {
    val at = playback.at ?: replay.until.toFloat()
    replay.buildings.forEach { building ->
        val side = when (building.kind) {
            BuildingKind.TOWER -> 8.dp
            BuildingKind.BARRACKS -> 5.dp
            BuildingKind.ANCIENT -> 13.dp
        }.toPx()
        val corner = onPicture(building.place) * size.width - Offset(side / 2, side / 2)
        val isStanding = building.fellAt?.let { it > at } != false
        val edge = 1.5.dp.toPx()
        drawRect(Palette.base.copy(alpha = if (isStanding) 1f else .45f), corner - Offset(edge, edge), Size(side + 2 * edge, side + 2 * edge))
        if (isStanding) drawRect(if (building.isOwn) Palette.green else Palette.red, corner, Size(side, side))
    }
}

/** Nobody is on the map while the whole match is on it. The player is above the others. */
@Composable
private fun Faces(replay: MatchReplay, deaths: List<StoryDeath>, playback: Playback, side: Dp, catalog: Catalog) {
    replay.heroes.asReversed().forEach { row ->
        val hero = catalog.hero(row.valve) ?: return@forEach
        val (size, ring) = when (row.side) {
            ReplaySide.PLAYER -> 30.dp to Palette.gold
            ReplaySide.ALLY -> 22.dp to Palette.green
            ReplaySide.ENEMY -> 22.dp to Palette.red
        }
        val move = Modifier.graphicsLayer {
            val at = playback.at
            val place = at?.let { replay.place(row, it) }?.let(::onPicture)
            // the gravestone is there instead
            val isDead = row.side == ReplaySide.PLAYER && at != null && deaths.any { it.isLyingAt(at) }
            alpha = if (place == null || isDead) 0f else 1f
            if (place == null) return@graphicsLayer
            translationX = (side * place.x - size / 2).toPx()
            translationY = (side * place.y - size / 2).toPx()
        }
        Picture(heroPicture(hero), null, move.size(size).background(ring, CircleShape).border(2.dp, ring, CircleShape).clip(CircleShape), contentScale = ContentScale.Crop)
    }
}

/** Moves the marks that lie on each other apart, so that every number is seen; [edge] is how close to the side of the map they may be. */
internal fun spread(places: List<Offset?>, distance: Float, edge: Float): List<Offset?> {
    val moved = places.map { place -> place?.let { Offset(it.x.coerceIn(edge, 1 - edge), it.y.coerceIn(edge, 1 - edge)) } }.toMutableList()
    repeat(PASSES) {
        for (one in moved.indices) for (other in one + 1..moved.lastIndex) {
            val from = moved[one] ?: continue
            val to = moved[other] ?: continue
            val between = to - from
            val gap = distance - between.getDistance()
            if (gap <= 0f) continue
            // two on the same spot go to different sides, every pair to its own
            val way = if (between.getDistance() > 0f) between / between.getDistance() else Offset(cos(other.toFloat()), sin(other.toFloat()))
            moved[one] = (from - way * (gap / 2)).let { Offset(it.x.coerceIn(edge, 1 - edge), it.y.coerceIn(edge, 1 - edge)) }
            moved[other] = (to + way * (gap / 2)).let { Offset(it.x.coerceIn(edge, 1 - edge), it.y.coerceIn(edge, 1 - edge)) }
        }
    }
    return moved
}

/** The hero is dead at that moment and it is known where. */
internal fun StoryDeath.isLyingAt(clock: Float) = place != null && clock >= at && clock < at + seconds

/** @param clock null - the whole match is shown; when the hero is back the faces matter more than an old gravestone */
internal fun StoryDeath.graveSize(clock: Float?): Float = when {
    clock == null || isLyingAt(clock) -> 1f
    clock < at -> 0f
    else -> SMALL
}

/** The gravestone of the game with the number of the death. */
@Composable
internal fun Grave(number: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(GRAVE), Alignment.Center) {
        Image(painterResource(Res.drawable.companion_grave), null, Modifier.fillMaxSize())
        Number("$number", if (number < 10) 17 else 14, color = Palette.base)
    }
}

/** As large as fits the screen together with the [under] things that belong to the map. */
@Composable
internal fun mapSide(under: Dp): Dp = (windowSize.height - ROOM - under).coerceIn(MAP_LEAST, MAP_WIDTH)

/** The picture is a little smaller than the map of the engine: build_map.py says by how much. */
internal fun onPicture(place: MapShare): Offset = Offset((place.x - .5f) * MAP_OVER_PICTURE + .5f, (place.y - .5f) * MAP_OVER_PICTURE + .5f)

private const val HALF_PICTURE = 8362f
private const val MAP_OVER_PICTURE = Point.HALF_MAP / HALF_PICTURE
private val quiet = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(.7f)
        timesAssign(ColorMatrix().apply { setToScale(.72f, .68f, .66f, 1f) })
    },
)
private val GRAVE = 38.dp
private val MAP_WIDTH = 480.dp
private val MAP_LEAST = 160.dp

/** The bar of the system, the header of the page and some air. */
private val ROOM = 100.dp

private const val SMALL = .75f

/** Seconds of the way behind the player. */
private const val TRAIL = 60f

/** A little of one mark may lie under another. */
private const val TOUCHING = .8f
private const val PASSES = 60
