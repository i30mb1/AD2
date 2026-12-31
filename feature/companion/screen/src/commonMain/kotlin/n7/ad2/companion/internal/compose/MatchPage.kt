package n7.ad2.companion.internal.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import n7.ad2.companion.engine.Advice
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.Comparison
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.MatchSummary
import n7.ad2.companion.engine.Role
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.engine.StoryPurchase
import n7.ad2.companion.engine.advice
import n7.ad2.companion.engine.benchmarks
import n7.ad2.companion.engine.compare
import n7.ad2.companion.engine.guess
import n7.ad2.companion.engine.isWholeIn
import n7.ad2.companion.internal.PlayedMatch
import n7.ad2.companion.resources.*
import n7.ad2.core.ui.goldText
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One played match: the result, the one thing to do better, the map of it, the deaths and what was bought.
 *
 * @param replay null - there is none or it is still being read
 * @param isBeingRead the recording will tell more in a moment
 * @param role what the player said about this hero, null - nothing yet
 * @param onWatching the match is being played back, or not any more
 */
@Composable
internal fun MatchPage(match: PlayedMatch, replay: MatchReplay?, isBeingRead: Boolean, role: Role?, catalog: Catalog, onRole: (Role) -> Unit, onWatching: (Boolean) -> Unit, onBack: () -> Unit) {
    val summary = match.summary
    val hero = catalog.hero(summary.heroValve)
    val story = match.story
    val isWide = windowSize.width >= WIDE
    Page(header = { PageHeader(stringResource(Res.string.companion_match_title), onBack) }, width = if (isWide) pageWidth * 2 else pageWidth) { bottom ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                    Column(Modifier.weight(1f)) {
                        Result(match, hero, role, onRole)
                        Course(summary, story, replay, catalog, onWatching)
                    }
                    Column(Modifier.weight(1f)) {
                        NextMatch(summary, story, isBeingRead, hero, catalog)
                        Purchases(summary, story, hero, catalog)
                    }
                }
            } else {
                Result(match, hero, role, onRole)
                NextMatch(summary, story, isBeingRead, hero, catalog)
                Course(summary, story, replay, catalog, onWatching)
                Purchases(summary, story, hero, catalog)
            }
            Spacer(Modifier.height(bottom + 12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Result(match: PlayedMatch, hero: Hero?, role: Role?, onRole: (Role) -> Unit) {
    val summary = match.summary
    val usual = remember(summary, match.story) {
        // nobody has to hear that everybody had more
        benchmarks(summary, match.story)?.takeIf { roles -> roles.values.any { it.compare(summary) != Comparison(null, null) } }
    }
    val known = usual?.let { role ?: it.guess(summary) }
    val comparison = usual?.get(known)?.compare(summary)
    HeroAndScore(match, hero, nameSize = 20, scoreSize = 34, Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp))
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 18.dp), Arrangement.spacedBy(24.dp), Arrangement.spacedBy(8.dp)) {
        Fact(clockText(summary.durationSeconds), stringResource(Res.string.companion_match_length))
        Fact(AnnotatedString(goldText(summary.goldPerMinute)), stringResource(Res.string.companion_match_gold), comparison?.gold)
        Fact(AnnotatedString(goldText(summary.lastHits)), stringResource(Res.string.companion_match_last_hits), comparison?.lastHits)
    }
    if (known != null) {
        Body(stringResource(Res.string.companion_benchmark_whom), 14, Modifier.padding(bottom = 8.dp), Palette.dim)
        Choice(roles, known, onRole, Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(bottom = 18.dp))
    }
}

private val roles = mapOf(Role.CORE to Res.string.companion_role_core, Role.SUPPORT to Res.string.companion_role_support)

/** @param more how many players of ten have less, null - nobody knows */
@Composable
private fun Fact(value: AnnotatedString, name: String, more: Int? = null) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Number(value, 26)
        Body(name, 14, color = Palette.dim)
        // two short lines: three facts have to stand side by side
        if (more != null) Body(stringResource(Res.string.companion_benchmark_more, more), 14, Modifier.widthIn(max = with(LocalDensity.current) { 14.sp.toDp() } * 8), Palette.dim)
    }
}

/** The one advice, or why there is none. Nothing at all when no mistake was repeated. */
@Composable
private fun NextMatch(summary: MatchSummary, story: MatchStory?, isBeingRead: Boolean, hero: Hero?, catalog: Catalog) {
    if (story == null || !story.isWholeIn(summary)) {
        val text = if (story != null) Res.string.companion_part_story else if (isBeingRead) Res.string.companion_story_soon else Res.string.companion_no_story
        Body(stringResource(text), 16, Modifier.padding(bottom = 8.dp), Palette.dim)
        return
    }
    val advice = remember(summary, story, hero) { story.advice(summary, hero, catalog) } ?: return
    AdvicePlate(stringResource(Res.string.companion_next_match), advice, Modifier.padding(vertical = 4.dp).wider())
}

/** What a match teaches, for the screen of the next one. */
internal class Lesson(val advice: Advice, val heroName: String)

internal fun PlayedMatch.lesson(catalog: Catalog): Lesson? {
    val hero = catalog.hero(summary.heroValve)
    return story?.advice(summary, hero, catalog)?.let { Lesson(it, heroName(hero)) }
}

@Composable
internal fun AdvicePlate(title: String, advice: Advice, modifier: Modifier = Modifier) {
    Column(modifier.plate().padding(horizontal = 20.dp, vertical = 18.dp), Arrangement.spacedBy(6.dp)) {
        Body(title, 14, color = Palette.gold, weight = FontWeight.SemiBold)
        when (advice) {
            is Advice.Deaths -> {
                Heading(stringResource(advice.cause.advice), 28)
                Body(pluralStringResource(Res.plurals.companion_advice_times, advice.times, advice.times, advice.of), 17, color = Palette.dim)
            }

            is Advice.Sooner -> {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    ItemPicture(advice.item, 64.dp)
                    Heading(stringResource(Res.string.companion_advice_sooner, advice.item.name), 26, Modifier.weight(1f))
                }
                Body(stringResource(Res.string.companion_advice_sooner_text, advice.minute, advice.usual), 17, color = Palette.dim)
            }
        }
    }
}

// ---- deaths

/** The map and the deaths under it: a tap on one shows how it came. */
@Composable
private fun Course(summary: MatchSummary, story: MatchStory?, replay: MatchReplay?, catalog: Catalog, onWatching: (Boolean) -> Unit) {
    if (story == null) return
    val playback = replay?.let { rememberPlayback(it) }
    val isWatching = playback?.isPlaying == true
    DisposableEffect(isWatching) {
        onWatching(isWatching)
        onDispose { onWatching(false) }
    }
    val map = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val hasMap = replay != null || story.deaths.any { it.place != null }
    if (hasMap) Title(Res.string.companion_replay_title)
    // both the map and the line of time have to be on the screen
    val side = mapSide(under = controlsHeight)
    Column(Modifier.bringIntoViewRequester(map)) {
        if (hasMap) MatchMap(story, replay, playback, catalog, Modifier.widthIn(max = side).fillMaxWidth())
        if (replay != null && playback != null) ReplayControls(playback, replay, story, catalog, Modifier.widthIn(max = side).padding(top = 8.dp))
    }
    Deaths(summary, story, onShow = playback?.let { { death -> it.show(death.at); scope.launch { map.bringIntoView() } } })
}

@Composable
private fun Deaths(summary: MatchSummary, story: MatchStory, onShow: ((StoryDeath) -> Unit)?) {
    // the match may have gone on without the phone
    if (summary.deaths == 0 && !summary.isFinished) return
    Title(Res.string.companion_deaths)
    if (summary.deaths == 0) {
        Body(stringResource(Res.string.companion_deaths_none), 18, color = Palette.green, weight = FontWeight.Medium)
        return
    }
    if (story.deaths.size < summary.deaths) {
        Body(stringResource(Res.string.companion_deaths_seen, story.deaths.size, summary.deaths), 16, Modifier.padding(bottom = 10.dp), Palette.dim)
    }
    story.deaths.forEachIndexed { index, death ->
        if (index > 0) HairLine()
        DeathRow(index + 1, death, onShow?.let { { it(death) } })
    }
}

@Composable
private fun DeathRow(number: Int, death: StoryDeath, onShow: (() -> Unit)?) {
    val tap = if (onShow != null) Modifier.tap(rowShape, stringResource(Res.string.companion_replay_show), onShow) else Modifier.semantics(mergeDescendants = true) {}
    Row(tap.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp)) {
        Grave(number)
        Number(clockText(death.at), 24, Modifier.widthIn(min = 62.dp))
        Column(Modifier.weight(1f)) {
            val cause = death.causes.firstOrNull()
            if (cause != null) Body(cause.text(death), 17, weight = FontWeight.Medium)
            Body(stringResource(Res.string.companion_death_away, death.seconds), 16, color = Palette.dim)
        }
        if (onShow != null) Glyph(Res.drawable.companion_ic_play, 22.dp, Modifier.align(Alignment.CenterVertically), Palette.dim)
    }
}

private val DeathCause.advice: StringResource
    get() = when (this) {
        DeathCause.BAR_UNUSED -> Res.string.companion_advice_bar
        DeathCause.ENEMIES_MISSING -> Res.string.companion_advice_missing
        DeathCause.ALONE -> Res.string.companion_advice_alone
        DeathCause.LOW_HEALTH -> Res.string.companion_advice_health
        DeathCause.GOLD_UNSPENT -> Res.string.companion_advice_gold
        DeathCause.NO_BUYBACK -> Res.string.companion_advice_buyback
    }

@Composable
private fun DeathCause.text(death: StoryDeath): String = when (this) {
    DeathCause.BAR_UNUSED -> stringResource(Res.string.companion_death_bar)
    DeathCause.ENEMIES_MISSING -> stringResource(Res.string.companion_death_missing)
    DeathCause.ALONE -> stringResource(Res.string.companion_death_alone)
    DeathCause.LOW_HEALTH -> stringResource(Res.string.companion_death_health)
    DeathCause.GOLD_UNSPENT -> stringResource(Res.string.companion_death_gold, goldText(death.gold))
    DeathCause.NO_BUYBACK -> stringResource(Res.string.companion_death_buyback)
}

// ---- purchases

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Purchases(summary: MatchSummary, story: MatchStory?, hero: Hero?, catalog: Catalog) {
    if (!story?.purchases.isNullOrEmpty()) {
        Title(Res.string.companion_purchases)
        story.purchases.forEachIndexed { index, purchase ->
            if (index > 0) HairLine()
            PurchaseRow(purchase, usual = hero?.builds?.minutes?.get(purchase.valve).takeIf { !story.isTurbo }, catalog)
        }
        return
    }
    val items = summary.items.mapNotNull(catalog::item)
    if (items.isEmpty()) return
    Title(Res.string.companion_final_items)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { ItemPicture(it, 72.dp, description = it.name) }
    }
}

/** @param usual the minute professionals have it. Only the difference is shown: their minutes go in another order and look like a mess. */
@Composable
private fun PurchaseRow(purchase: StoryPurchase, usual: Int?, catalog: Catalog) {
    val item = catalog.item(purchase.valve) ?: return
    val at = purchase.at
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 62.dp).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Number(at?.let(::clockText) ?: AnnotatedString("—"), 24, Modifier.widthIn(min = 62.dp))
        ItemPicture(item, 56.dp)
        Column(Modifier.weight(1f)) {
            Body(item.name, 18, weight = FontWeight.Medium, maxLines = 2)
            if (at != null && usual != null) {
                val late = at / 60 - usual
                val text = when {
                    late > 0 -> stringResource(Res.string.companion_purchase_later, late)
                    late < 0 -> stringResource(Res.string.companion_purchase_sooner, -late)
                    else -> stringResource(Res.string.companion_purchase_same)
                }
                Body(text, 15, color = if (late > 0) Palette.dim else Palette.green)
            }
        }
    }
}

@Composable
internal fun Title(text: StringResource) = Box(Modifier.padding(top = 22.dp, bottom = 10.dp)) { Heading(stringResource(text), 24) }

/** Two columns fit from here. */
internal val WIDE: Dp = 760.dp
