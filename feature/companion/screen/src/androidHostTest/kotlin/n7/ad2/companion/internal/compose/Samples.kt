package n7.ad2.companion.internal.compose

import android.view.View
import android.view.ViewGroup
import n7.ad2.companion.engine.BuildingKind
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.Item
import n7.ad2.companion.engine.Link
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.LiveState
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.MatchSummary
import n7.ad2.companion.engine.Part
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.engine.ReplayBuilding
import n7.ad2.companion.engine.ReplayHero
import n7.ad2.companion.engine.ReplaySide
import n7.ad2.companion.engine.ResourceCatalog
import n7.ad2.companion.engine.RuneTimer
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.engine.StoryPurchase
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.OpenReplay
import n7.ad2.companion.internal.PlayedMatch
import n7.ad2.companion.internal.ProfileState
import n7.ad2.companion.internal.Reminders

internal const val LEGION = "npc_dota_hero_legion_commander"

internal val catalog: Catalog = ResourceCatalog()

internal fun get(valve: String): Item = checkNotNull(catalog.item(valve)) { valve }

/** [buy] null is the recipe. */
internal fun goal(
    item: String,
    parts: List<String?>,
    next: Int,
    buy: String?,
    missing: Int = 0,
    owned: Set<Int> = emptySet(),
    isReady: Boolean = missing == 0,
    isSecretShop: Boolean = false,
): Plate.Goal {
    val whole = get(item)
    val list = parts.mapIndexed { i, part -> Part(part?.let(::get), part?.let { get(it).cost } ?: whole.recipeCost, i in owned) }
    val price = buy?.let { get(it).cost } ?: whole.recipeCost
    return Plate.Goal(whole, list, next, buy?.let(::get), missing, 1f - missing.toFloat() / price, isSecretShop, isReady)
}

private val barParts = listOf("ogre_axe", "mithril_hammer", null)
internal val needHammer = goal("black_king_bar", barParts, 1, "mithril_hammer", missing = 360, owned = setOf(0))
internal val hammerReady = goal("black_king_bar", barParts, 1, "mithril_hammer", owned = setOf(0))
internal val recipeReady = goal("assault", listOf("buckler", "platemail", "hyperstone", null), 3, null, owned = setOf(0))

internal val playing = LiveMatch(
    phase = Phase.PLAY,
    hero = catalog.hero(LEGION),
    clock = 18 * 60 + 40,
    rune = RuneTimer(RuneTimer.Kind.POWER, 80),
    plate = needHammer,
    options = listOf("black_king_bar", "blade_mail", "assault").map(::get),
    owned = mapOf("phase_boots" to 1, "ogre_axe" to 1),
)

internal fun live(match: LiveMatch? = playing, lastMatch: PlayedMatch? = null, change: LiveState.() -> LiveState = { this }) =
    CompanionState.Live(LiveState(Link.LIVE, match).change(), Reminders(), lastMatch)

internal fun played(hero: String, kda: String, isWin: Boolean?, playedAt: Long, items: List<String> = emptyList(), story: MatchStory? = null): PlayedMatch {
    val (kills, deaths, assists) = kda.split("/").map(String::toInt)
    return PlayedMatch(
        MatchSummary(
            matchId = "$hero$playedAt",
            heroValve = hero,
            isFinished = isWin != null,
            isWin = isWin,
            kills = kills,
            deaths = deaths,
            assists = assists,
            durationSeconds = 2400,
            goldPerMinute = 500,
            lastHits = 200,
            items = items,
            isComplete = true,
        ),
        playedAt,
        story,
    )
}

internal fun home(matches: List<PlayedMatch> = emptyList(), isAddressOld: Boolean = false, reminders: Reminders = Reminders(), justPlayed: String? = null, untold: Set<String> = emptySet(), replay: OpenReplay? = null, isOffline: Boolean = false, profile: ProfileState = ProfileState.Asked(number = null)) =
    CompanionState.Home(matches, isAddressOld, isDotaAround = false, reminders, justPlayed, untold, replay, isOffline, profile)

/** Forty minutes of a walk from one corner to the other, a friend beside, an enemy seen in the second half only, one tower of each side falls. */
internal val replay: MatchReplay = run {
    val places = List(1201) { it / 1200f }
    fun packed(x: Float, y: Float) = (x * 1023).toInt() * 1024 + (y * 1023).toInt()
    MatchReplay(
        from = 0,
        heroes = listOf(
            ReplayHero(LEGION, ReplaySide.PLAYER, places.map { packed(it, 1 - it) }.toIntArray()),
            ReplayHero("npc_dota_hero_lion", ReplaySide.ALLY, places.map { packed(it * .9f, 1 - it) }.toIntArray()),
            ReplayHero("npc_dota_hero_axe", ReplaySide.ENEMY, places.map { if (it < .5f) -1 else packed(.8f, .2f) }.toIntArray()),
        ),
        buildings = listOf(
            ReplayBuilding(BuildingKind.TOWER, MapShare(.43f, .57f), isOwn = true, fellAt = 600),
            ReplayBuilding(BuildingKind.TOWER, MapShare(.55f, .45f), isOwn = false, fellAt = 1300),
            ReplayBuilding(BuildingKind.ANCIENT, MapShare(.8f, .22f), isOwn = false, fellAt = null),
        ),
        kills = listOf(700, 1800),
    )
}

/** Four deaths, two of them alone over the river. */
internal val story = MatchStory(
    purchases = listOf(StoryPurchase("phase_boots", 310), StoryPurchase("blink", 1150), StoryPurchase("black_king_bar", 1570), StoryPurchase("overwhelming_blink", null)),
    deaths = listOf(
        StoryDeath(262, MapShare(.14f, .22f), 14, 1240, listOf(DeathCause.GOLD_UNSPENT)),
        StoryDeath(843, MapShare(.62f, .41f), 31, 300, listOf(DeathCause.ENEMIES_MISSING, DeathCause.ALONE)),
        StoryDeath(1490, MapShare(.72f, .3f), 48, 800, listOf(DeathCause.ENEMIES_MISSING)),
        StoryDeath(2105, MapShare(.4f, .66f), 71, 0, emptyList()),
    ),
    isRadiant = true,
    isTurbo = false,
    isWhole = true,
    until = 2395,
)

/** Writes down what the screens ask for. */
internal class RecordedActions : CompanionActions {
    val calls = mutableListOf<String>()
    override var hasNetworkSettings = true
    override fun onBack() = record("back")
    override fun onConnect() = record("connect")
    override fun onAllow() = record("allow")
    override fun onOpenNetworkSettings() = record("network")
    override fun onReadySeen() = record("ready")
    override fun onGoalPicked(valve: String) = record("goal $valve")
    override fun onUltimateSeen(valve: String) = record("ultimate $valve")
    override fun onDraft() = record("draft")
    override fun onJustPlayedShown() = record("shown")
    override fun onMatchOpened(matchId: String) = record("open $matchId")
    override fun onRemindersChanged(reminders: Reminders) = record("rune ${reminders.isRuneOn} teleport ${reminders.isTeleportOn}${if (reminders.isVoiceOn) " voice" else ""}")

    override fun onProfileAgreed(number: String) = record("agree $number")
    override fun onProfileForgotten() = record("forget")
    override fun onProfileShown() = record("profile")

    private fun record(call: String) {
        calls += call
    }
}

internal fun View.keepsScreenOn(): Boolean = keepScreenOn || (this as? ViewGroup)?.let { group -> (0..<group.childCount).any { group.getChildAt(it).keepsScreenOn() } } == true
