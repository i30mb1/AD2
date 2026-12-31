package n7.ad2.companion.internal.compose

import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.engine.Buyback
import n7.ad2.companion.engine.Craft
import n7.ad2.companion.engine.Death
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.Enemy
import n7.ad2.companion.engine.Forgotten
import n7.ad2.companion.engine.LateBuyback
import n7.ad2.companion.engine.LateGame
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.engine.Plate
import n7.ad2.companion.engine.RuneSpot
import n7.ad2.companion.engine.RuneTimer
import n7.ad2.companion.engine.Signal
import n7.ad2.companion.engine.Skill
import n7.ad2.companion.engine.StartItem
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.engine.StoryPurchase
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.Reminders
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class CompanionScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val actions = RecordedActions()
    private var state: CompanionState by mutableStateOf(CompanionState.Intro)
    private val vibrator get() = shadowOf(compose.activity.getSystemService(VibratorManager::class.java).defaultVibrator)
    private val zeus = checkNotNull(catalog.hero("npc_dota_hero_zuus"))
    private val rune = Signal.Rune(1, RuneSpot.BOTTOM, 12, .425f, .63f)

    private fun show(first: CompanionState) {
        state = first
        compose.setContent { CompanionScreen(state, actions, catalog) }
    }

    private fun text(id: StringResource, vararg args: Any) = runBlocking { getString(id, *args) }
    private fun seen(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
    private fun seen(id: StringResource, vararg args: Any) = seen(text(id, *args))
    private fun gone(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).assertDoesNotExist()
    private fun gone(id: StringResource, vararg args: Any) = gone(text(id, *args))
    private fun tap(id: StringResource, vararg args: Any) = compose.onNodeWithText(text(id, *args)).performClick()
    private fun tapIcon(id: StringResource, vararg args: Any) = compose.onNodeWithContentDescription(text(id, *args)).performClick()
    private fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    private fun pass(millis: Long) {
        // a touch before it is seen by the effects only when the main thread had its turn
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    @Test
    fun `every screen that is not a match has an arrow back`() {
        show(CompanionState.Intro)
        listOf(CompanionState.Intro, home(), home(listOf(played(LEGION, "1/2/3", true, 1L))), CompanionState.Lost).forEach { next ->
            state = next
            compose.waitForIdle()
            compose.onAllNodesWithContentDescription(text(Res.string.companion_back)).assertCountEquals(1)
        }
    }

    // ---- connecting

    @Test
    fun `the first screen connects and shows an example`() {
        show(CompanionState.Intro)

        tap(Res.string.companion_connect)
        assertThat(actions.calls).containsExactly("connect")

        tap(Res.string.companion_intro_demo)
        seen(Res.string.companion_demo)
        seen("360")
        pressBack()
        seen(Res.string.companion_intro_title)
        assertThat(actions.calls).containsExactly("connect")
    }

    @Test
    fun `when the system does not ask any more the button names its settings`() {
        show(CompanionState.Allow(isBlocked = false))
        tap(Res.string.companion_allow_button)

        state = CompanionState.Allow(isBlocked = true)
        tap(Res.string.companion_allow_settings)

        assertThat(actions.calls).containsExactly("allow", "allow")
    }

    @Test
    fun `every other step has its thought and its button`() {
        show(CompanionState.NoNetwork)
        tap(Res.string.companion_network_button)

        state = CompanionState.Setup(CompanionState.Setup.Step.PAGE, "192.168.1.15:3000")
        seen("192.168.1.15:3000")
        state = CompanionState.Setup(CompanionState.Setup.Step.FILE, "192.168.1.15:3000")
        seen(Res.string.companion_file_title)
        state = CompanionState.Setup(CompanionState.Setup.Step.DOTA, "192.168.1.15:3000")
        seen(Res.string.companion_dota_title)
        seen(Res.string.companion_dota_hint)
        state = CompanionState.Setup(CompanionState.Setup.Step.DOTA, "192.168.1.15:3000", isFileOld = true)
        gone(Res.string.companion_dota_hint)
        seen(Res.string.companion_dota_old_file)
        tapIcon(Res.string.companion_back)

        state = CompanionState.Ready(isDotaAround = true)
        tap(Res.string.companion_ready_button)
        state = CompanionState.Lost
        tap(Res.string.companion_connect_again)

        assertThat(actions.calls).containsExactly("network", "back", "ready", "connect").inOrder()
    }

    // ---- the match

    @Test
    fun `an ordinary minute`() {
        show(live())

        seen("18:40")
        seen("1:20")
        seen(Res.string.companion_rune_power)
        seen(Res.string.companion_until_item, "Mithril Hammer")
        seen("360")
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isTrue()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun `an ordinary minute fits a small phone with large texts`() {
        show(live(playing.copy(skill = Skill.Talent(15, Skill.Side.RIGHT))))

        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        listOf("18:40", "1:20", "360").forEach { number ->
            val place = compose.onNodeWithText(number, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertThat(place.top).isAtLeast(screen.top)
            assertThat(place.bottom).isLessThan(screen.bottom)
            assertThat(place.right).isLessThan(screen.right)
        }
    }

    @Test
    fun `a free point says where to put it`() {
        show(live())
        gone(Res.string.companion_skill)

        state = live(playing.copy(skill = Skill.Ability("legion_commander_duel", "Duel")))
        seen(Res.string.companion_skill)
        seen("Duel")
        state = live(playing.copy(skill = Skill.Talent(10, Skill.Side.LEFT)))
        seen(Res.string.companion_talent_left)
        state = live(playing.copy(skill = Skill.Talent(15, Skill.Side.RIGHT)))
        seen(Res.string.companion_talent_right)
        state = live(playing.copy(skill = Skill.Talent(20, null)))
        seen(Res.string.companion_talent_level, 20)
    }

    @Test
    fun `the keys of a point stand beside it until they are switched off`() {
        show(live(playing.copy(skill = Skill.Ability("legion_commander_duel", "Duel", 'R'))))
        seen("Ctrl")
        seen("R")
        // the tree is opened and the side is chosen
        state = live(playing.copy(skill = Skill.Talent(10, Skill.Side.RIGHT)))
        gone("Ctrl")
        seen("U")
        seen("2")
        state = live(playing.copy(skill = Skill.Talent(10, Skill.Side.LEFT)))
        seen("1")
        state = CompanionState.Live(live(playing.copy(skill = Skill.Talent(10, Skill.Side.LEFT))).live, Reminders(areKeysOn = false))
        gone("U")
        seen(Res.string.companion_talent_left)
        state = live(playing.copy(skill = Skill.Ability("ogre_magi_multicast", "Multicast")))
        gone("Ctrl")
    }

    @Test
    fun `a talent says what it gives`() {
        compose.setContent { SkillLine(Skill.Talent(10, Skill.Side.LEFT), "+200 Health", areKeysOn = true) }
        seen("+200 Health")
        seen(Res.string.companion_skill_talent_left)
    }

    @Test
    fun `the plate names what the gold is enough for`() {
        show(live(playing.copy(plate = hammerReady)))
        seen(Res.string.companion_enough)
        seen("Mithril Hammer")

        state = live(playing.copy(plate = recipeReady))
        seen(Res.string.companion_recipe)
        seen(Res.string.companion_for_item, "Assault Cuirass")

        val platemail = goal("assault", listOf("buckler", "platemail", "hyperstone", null), 1, "platemail", owned = setOf(0), isReady = false, isSecretShop = true)
        state = live(playing.copy(plate = platemail))
        seen("Platemail")
        seen(Res.string.companion_secret_shop)

        state = live(playing.copy(plate = Plate.SaveForBuyback(700)))
        seen(Res.string.companion_until_buyback)
        seen("700")
        state = live(playing.copy(plate = Plate.SaveForBuyback(0)))
        seen(Res.string.companion_has_buyback)
    }

    @Test
    fun `late in the match the plate keeps the buyback`() {
        show(live(playing.copy(plate = needHammer.copy(late = LateBuyback(LateGame.CLOCK, saving = 640)))))
        seen(Res.string.companion_save_buyback)
        seen("640")
        seen(Res.string.companion_late_clock)
        gone("360")

        state = live(playing.copy(plate = needHammer.copy(late = LateBuyback(LateGame.OWN_BARRACKS, saving = 0))))
        seen(Res.string.companion_until_item, "Mithril Hammer")
        seen("360")
        seen(Res.string.companion_buyback_kept)

        state = live(playing.copy(plate = hammerReady.copy(late = LateBuyback(LateGame.ENEMY_BARRACKS, saving = 0))))
        seen(Res.string.companion_buyback_left)

        state = live(playing.copy(plate = needHammer.copy(late = LateBuyback(LateGame.ENEMY_BARRACKS, saving = 300))))
        seen(Res.string.companion_late_enemy)
        state = live(playing.copy(plate = needHammer.copy(late = LateBuyback(LateGame.OWN_BARRACKS, saving = 300))))
        seen(Res.string.companion_late_own)

        state = live(playing.copy(plate = needHammer.copy(late = LateBuyback(LateGame.CLOCK, saving = 0, cooldown = 400))))
        seen(Res.string.companion_buyback_cooldown, "6:40")

        // the reason of the number is said before the shop
        state = live(playing.copy(plate = needHammer.copy(isSecretShop = true, late = LateBuyback(LateGame.CLOCK, saving = 0))))
        seen(Res.string.companion_buyback_kept)
        state = live(playing.copy(plate = needHammer.copy(late = LateBuyback(LateGame.CLOCK, saving = 0))))
        openPick()
        seen(Res.string.companion_pick_missing_buyback, "360")
    }

    @Test
    fun `a pause stops the clock, a far rune is called far`() {
        show(live(playing.copy(isPaused = true, rune = RuneTimer(RuneTimer.Kind.POWER, 12, isFar = true))))

        seen(Res.string.companion_paused)
        gone("18:40")
        seen(Res.string.companion_rune_far)
    }

    @Test
    fun `while heroes are picked there is what to buy and who plays against`() {
        show(live(LiveMatch(Phase.PICK, hero = null, clock = null)))
        seen(Res.string.companion_pick_hero)

        val start = Plate.Start(listOf(StartItem(get("tango"), 1, isOwned = false), StartItem(get("branches"), 2, isOwned = false)), cost = 200)
        state = live(LiveMatch(Phase.PICK, catalog.hero(LEGION), clock = null, plate = start, enemies = listOf(Enemy(zeus, unseen = null))))
        compose.onNodeWithContentDescription("Legion Commander").assertExists()
        gone(Res.string.companion_pick_hero)
        seen(Res.string.companion_start)
        seen("200")
        seen("Iron Branch \u00d72")
        seen(Res.string.companion_against)
        compose.onNodeWithContentDescription("Zeus").assertIsDisplayed()
    }

    @Test
    fun `while a hero is being picked the advice of the last match is back`() {
        val picking = LiveMatch(Phase.PICK, hero = null, clock = null)
        val last = played(LEGION, "11/4/17", isWin = true, playedAt = 1, story = story)
        val title = text(Res.string.companion_last_match, "Legion Commander")
        show(live(picking, last))
        seen(Res.string.companion_pick_hero)
        seen(title)
        seen(Res.string.companion_advice_missing)
        seen(runBlocking { getPluralString(Res.plurals.companion_advice_times, 2, 2, 4) })

        // the plate is needed for the first things to buy
        state = live(LiveMatch(Phase.PICK, catalog.hero(LEGION), clock = null), last)
        gone(title)

        // no mistake was repeated, a part of the match was not seen, nobody has read its recording yet
        listOf(story.copy(deaths = story.deaths.takeLast(1), purchases = emptyList()), story.copy(isWhole = false), null).forEach {
            state = live(picking, last.copy(story = it))
            seen(Res.string.companion_pick_hero)
            gone(title)
        }
    }

    @Test
    fun `while a hero is being picked a button leads to the help with it`() {
        show(live(LiveMatch(Phase.PICK, hero = null, clock = null)))
        tap(Res.string.companion_draft)
        assertThat(actions.calls).containsExactly("draft")

        // the hero is there already, or it is only a picture of the screen
        state = live(LiveMatch(Phase.PICK, catalog.hero(LEGION), clock = null))
        gone(Res.string.companion_draft)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h568dp-mdpi", fontScale = 2f)
    fun `on a small phone with the largest letters the button is whole and for a finger`() {
        show(live(LiveMatch(Phase.PICK, hero = null, clock = null), played(LEGION, "11/4/17", isWin = true, playedAt = 1, story = story)))
        val button = compose.onNodeWithText(text(Res.string.companion_draft)).performScrollTo().getUnclippedBoundsInRoot()
        assertThat(button.bottom - button.top).isAtLeast(48.dp)
        assertThat(button.left).isAtLeast(0.dp)
        assertThat(button.right).isAtMost(320.dp)
    }

    @Test
    fun `an item that came late is named while a hero is being picked`() {
        val usual = checkNotNull(catalog.hero(LEGION)?.builds?.minutes?.get("blink"))
        val late = story.copy(deaths = emptyList(), purchases = listOf(StoryPurchase("blink", (usual + 6) * 60)))
        show(live(LiveMatch(Phase.PICK, hero = null, clock = null), played(LEGION, "11/0/17", isWin = true, playedAt = 1, story = late)))

        seen(Res.string.companion_advice_sooner, "Blink Dagger")
        seen(Res.string.companion_advice_sooner_text, usual + 6, usual)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-xhdpi", fontScale = 1.3f)
    fun `on a phone that lies the advice fits beside the words`() {
        val last = played(LEGION, "11/4/17", isWin = false, playedAt = 1, story = story.copy(deaths = listOf(StoryDeath(2300, null, 95, 600, listOf(DeathCause.NO_BUYBACK)))))
        show(live(LiveMatch(Phase.PICK, hero = null, clock = null), last))

        seen(Res.string.companion_pick_hero)
        seen(Res.string.companion_last_match, "Legion Commander")
        seen(Res.string.companion_advice_buyback)
    }

    @Test
    fun `an enemy is grey with the seconds nobody has seen them`() {
        fun against(vararg enemies: Enemy) = live(playing.copy(enemies = enemies.toList()))
        fun described(id: StringResource, vararg args: Any) = compose.onNodeWithContentDescription(text(id, *args)).assertIsDisplayed()
        show(against(Enemy(zeus, unseen = 4)))
        described(Res.string.companion_enemy_seen, "Zeus")
        gone("4")

        state = against(Enemy(zeus, unseen = 12))
        described(Res.string.companion_enemy_unseen, "Zeus", 12)
        seen("12")
        state = against(Enemy(zeus, unseen = 140))
        seen("99+")
        state = against(Enemy(zeus, unseen = 12, isDead = true))
        described(Res.string.companion_enemy_dead, "Zeus")
        gone("12")
        state = against(Enemy(zeus, unseen = null))
        described(Res.string.companion_enemy_unknown, "Zeus")
        gone(Res.string.companion_against)
    }

    @Test
    fun `a tap on an enemy counts the ultimate`() {
        val sniper = checkNotNull(catalog.hero("npc_dota_hero_sniper"))
        show(live(playing.copy(enemies = listOf(Enemy(zeus, unseen = 0), Enemy(sniper, unseen = 0)))))
        compose.onNodeWithContentDescription(text(Res.string.companion_enemy_seen, "Zeus")).performClick()
        compose.onNodeWithContentDescription(text(Res.string.companion_enemy_seen, "Sniper")).performClick()
        assertThat(actions.calls).containsExactly("ultimate npc_dota_hero_zuus")

        state = live(playing.copy(enemies = listOf(Enemy(zeus, unseen = 12, ultimate = 95))))
        seen("1:35")
        seen("12")
        state = live(playing.copy(enemies = listOf(Enemy(zeus, unseen = 0, ultimate = 0))))
        seen(Res.string.companion_ultimate)
        gone(Res.string.companion_ultimate_hint)
        state = live(playing.copy(phase = Phase.START, clock = -40, enemies = listOf(Enemy(zeus, unseen = null))))
        seen(Res.string.companion_ultimate_hint)
    }

    @Test
    fun `the buyback of an enemy is counted under the face and is in one with it for a screen reader`() {
        fun words(vararg parts: String) = hasContentDescriptionExactly(*parts)
        val sniper = checkNotNull(catalog.hero("npc_dota_hero_sniper"))
        val buyback = text(Res.string.companion_enemy_buyback_in, "6:20")
        show(live(playing.copy(enemies = listOf(Enemy(zeus, unseen = 0, ultimate = 95, buyback = 380), Enemy(sniper, unseen = 0, buyback = 380)))))
        compose.onNode(words(text(Res.string.companion_enemy_seen, "Zeus"), text(Res.string.companion_ultimate_in, "1:35"), buyback)).assertIsDisplayed()
        // nothing to tap here, it is still one stop
        compose.onNode(words(text(Res.string.companion_enemy_seen, "Sniper"), buyback)).assertIsDisplayed()

        state = live(playing.copy(enemies = listOf(Enemy(zeus, unseen = 0))))
        gone(Res.string.companion_enemy_buyback)
    }

    @Test
    fun `a forgotten thing goes before the free one`() {
        show(live(playing.copy(craft = Craft.FIRST, forgotten = Forgotten(get("diadem"), isInBackpack = false))))
        seen("Diadem")
        seen(Res.string.companion_at_base)
        gone(Res.string.companion_craft)
        state = live(playing.copy(forgotten = Forgotten(get("blade_mail"), isInBackpack = true)))
        seen(Res.string.companion_in_backpack)
        state = live(playing.copy(forgotten = Forgotten(get("black_king_bar"), isInBackpack = false, isRecipe = true)))
        seen(Res.string.companion_at_base_recipe, "Black King Bar")
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-xhdpi")
    fun `on its side nothing lies on the faces`() {
        val enemies = listOf(Enemy(zeus, unseen = 0, ultimate = 95))
        show(live(playing.copy(enemies = enemies, forgotten = Forgotten(get("manta"), isInBackpack = false), skill = Skill.Ability("legion_commander_duel", "Duel"))))
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(bounds("Manta Style").top).isAtLeast(bounds("1:35").bottom)
    }

    @Test
    fun `the free item of the jungle has a quiet line`() {
        show(live(playing.copy(craft = Craft.FIRST)))
        seen(Res.string.companion_craft)
        seen(Res.string.companion_craft_text)
        state = live(playing.copy(craft = Craft.BETTER))
        seen(Res.string.companion_craft_better)
        assertThat(vibrator.isVibrating).isFalse()
    }

    @Test
    fun `when all the parts are paid for nothing is left to buy`() {
        val parts = listOf("ogre_axe", "mithril_hammer", null)
        show(live(playing.copy(plate = goal("black_king_bar", parts, 2, "black_king_bar", owned = setOf(0, 1, 2), isReady = false))))
        seen(Res.string.companion_bought_all)
        gone(Res.string.companion_enough)
        seen("Black King Bar")

        compose.onNodeWithText("Black King Bar").performClick()
        seen(Res.string.companion_bought_all)
        gone(Res.string.companion_pick_enough)
    }

    @Test
    fun `an enemy near the rune is on the picture of the call`() {
        val near = Enemy(zeus, unseen = 0, place = MapShare(.5f, .5f))
        val far = Enemy(checkNotNull(catalog.hero("npc_dota_hero_lina")), unseen = 0, place = MapShare(.9f, .1f))
        show(live(playing.copy(enemies = listOf(near, far))) { copy(signal = rune) })
        compose.onNodeWithContentDescription("Zeus").assertIsDisplayed()
        compose.onNodeWithContentDescription("Lina").assertDoesNotExist()
    }

    @Test
    fun `before the horn the clock runs down and the question waits`() {
        val options = listOf("phase_boots", "blink", "blade_mail").map(::get)
        show(live(LiveMatch(Phase.START, catalog.hero(LEGION), clock = -45, plate = Plate.Question(options, bought = null))))

        seen("\u22120:45")
        compose.onNodeWithText("Blink Dagger").performClick()

        assertThat(actions.calls).containsExactly("goal blink")
    }

    @Test
    fun `death - how long and what about the buyback`() {
        show(live(playing.copy(rune = null, death = Death(38, isShort = false, buyback = Buyback.STAYS))))
        seen(Res.string.companion_respawn)
        seen("0:38")
        seen(Res.string.companion_buyback_stays)

        state = live(playing.copy(rune = null, death = Death(38, isShort = false, buyback = Buyback.SPENT)))
        seen(Res.string.companion_buyback_spent)

        state = live(playing.copy(rune = null, death = Death(14, isShort = true)))
        seen("0:14")
        gone(Res.string.companion_buyback_spent)
    }

    // ---- what to build

    private fun openPick() = compose.onNodeWithText("360", substring = true).performClick()

    @Test
    fun `the plate opens what else to build, a tap builds it and closes the page`() {
        show(live())
        openPick()

        seen(Res.string.companion_pick_title)
        seen("4,050")
        seen(Res.string.companion_pick_missing, "360")
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescriptionExactly(text(Res.string.companion_pick_build, "Blade Mail")))
        compose.onNodeWithContentDescription(text(Res.string.companion_pick_build, "Black King Bar")).assertDoesNotExist()
        tapIcon(Res.string.companion_pick_build, "Blade Mail")

        assertThat(actions.calls).containsExactly("goal blade_mail")
        gone(Res.string.companion_pick_title)
        seen("18:40")
    }

    @Test
    fun `an item says which enemy it is bought against`() {
        val zeus = checkNotNull(catalog.hero("npc_dota_hero_zuus"))
        val goal = checkNotNull(playing.plate as? Plate.Goal).item
        val other = playing.options.first { it.valve != goal.valve }
        show(live(playing.copy(against = mapOf(goal.valve to zeus))))
        seen(Res.string.companion_goal_against, goal.name, "Zeus")

        state = live(playing.copy(against = mapOf(other.valve to zeus)))
        gone(Res.string.companion_goal_against, goal.name, "Zeus")
        openPick()
        seen(Res.string.companion_item_against, "Zeus")
    }

    @Test
    fun `no teleport closes the page, the words are under it`() {
        show(live())
        openPick()
        state = live { copy(signal = Signal.NoTeleport(7)) }
        gone(Res.string.companion_pick_title)
        compose.onAllNodesWithText(text(Res.string.companion_no_teleport)).onFirst().assertExists()
    }

    @Test
    fun `without advice the plate still leads to the search`() {
        show(live(playing.copy(plate = Plate.Question(emptyList(), null), options = emptyList())))
        seen(Res.string.companion_question)
        gone(Res.string.companion_other)
        tap(Res.string.companion_choose)
        compose.onNode(hasSetTextAction()).assertExists()
    }

    @Test
    fun `another item is searched by a part of its name`() {
        show(live())
        openPick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text(Res.string.companion_pick_search)))
        tap(Res.string.companion_pick_search)

        compose.onNode(hasSetTextAction()).performTextInput("radi")
        compose.onNodeWithText("Radiance").performClick()
        assertThat(actions.calls).containsExactly("goal radiance")
        seen("18:40")
    }

    @Test
    fun `nothing found is said in words`() {
        show(live(playing.copy(plate = Plate.Question(listOf(get("black_king_bar")), get("ogre_axe")))))
        seen(Res.string.companion_bought, "Ogre Axe")
        tap(Res.string.companion_other)

        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        seen(Res.string.companion_search_empty)
    }

    @Test
    fun `back closes the pages one by one and only then the screen`() {
        show(live())
        openPick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text(Res.string.companion_pick_search)))
        tap(Res.string.companion_pick_search)

        pressBack()
        seen(Res.string.companion_pick_title)
        tapIcon(Res.string.companion_back)
        seen("18:40")
        assertThat(actions.calls).isEmpty()
        assertThat(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    @Test
    fun `a forgotten page goes away in 20 seconds after the last touch`() {
        show(live())
        openPick()
        pass(15_000)
        compose.onNodeWithText(text(Res.string.companion_pick_title)).performClick()
        pass(15_000)
        seen(Res.string.companion_pick_title)

        pass(6_000)
        seen("18:40")
    }

    @Test
    fun `the player is back in the game - the page is closed at once`() {
        val dead = playing.copy(rune = null, death = Death(3, isShort = true))
        show(live(dead))
        openPick()
        seen("0:03")

        state = live()
        seen("18:40")
    }

    @Test
    fun `an open page lives through a rotation`() {
        state = live()
        val restoration = StateRestorationTester(compose)
        restoration.setContent { CompanionScreen(state, actions, catalog) }
        openPick()

        restoration.emulateSavedInstanceStateRestore()

        seen(Res.string.companion_pick_title)
    }

    // ---- signals

    @Test
    fun `the rune is called over anything and goes away by itself`() {
        show(live())
        openPick()

        state = live { copy(signal = rune) }
        seen(Res.string.companion_check_bottom)
        seen("0:12")

        state = live()
        compose.waitForIdle()
        gone(Res.string.companion_check_bottom)
        seen(Res.string.companion_pick_title)
    }

    @Test
    fun `no teleport is a line on the main screen`() {
        show(live { copy(signal = Signal.NoTeleport(4)) })
        seen(Res.string.companion_no_teleport)
        seen("18:40")

        state = live()
        gone(Res.string.companion_no_teleport)
    }

    @Test
    fun `one vibration for a signal, two pulses for a rune and one for a teleport`() {
        show(live { copy(signal = rune) })
        compose.waitForIdle()
        assertThat(vibrator.pattern.filterIndexed { i, _ -> i % 2 == 1 }).hasSize(2)

        vibrator.cancelNow()
        state = live { copy(signal = rune.copy(seconds = 11)) }
        compose.waitForIdle()
        assertThat(vibrator.isVibrating).isFalse()

        state = live { copy(signal = Signal.NoTeleport(2)) }
        compose.waitForIdle()
        assertThat(vibrator.isVibrating).isTrue()
        assertThat(vibrator.milliseconds).isGreaterThan(0)
    }

    @Test
    fun `no vibration in the background`() {
        show(live())
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        state = live { copy(signal = rune) }
        compose.waitForIdle()

        assertThat(vibrator.isVibrating).isFalse()
    }

    @Test
    fun `TalkBack is told about a new signal and about nothing else`() {
        show(live())
        val spoken = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive)
        compose.onAllNodes(spoken).assertCountEquals(1)

        state = live { copy(signal = Signal.NoTeleport(1)) }
        compose.onNode(spoken and hasContentDescriptionExactly(text(Res.string.companion_no_teleport))).assertExists()
    }

    // ---- settings

    @Test
    fun `the switches of the reminders`() {
        show(CompanionState.Live(live().live, Reminders(isRuneOn = true, isTeleportOn = false)))
        tap(Res.string.companion_settings)

        compose.onNodeWithText(text(Res.string.companion_rune_power)).assertIsOn().performClick()
        compose.onNodeWithText(text(Res.string.companion_no_teleport)).assertIsOff().performClick()
        tap(Res.string.companion_connect_again)

        assertThat(actions.calls).containsExactly("rune false teleport false", "rune true teleport true", "connect").inOrder()
    }

    @Test
    fun `the voice is off until it is asked for`() {
        show(live())
        tap(Res.string.companion_settings)
        compose.onNodeWithText(text(Res.string.companion_voice)).assertIsOff().performClick()
        assertThat(actions.calls).containsExactly("rune true teleport true voice")
    }

    @Test
    fun `the switches are there between matches too`() {
        show(home(reminders = Reminders(isRuneOn = false)))
        tap(Res.string.companion_settings)
        compose.onNodeWithText(text(Res.string.companion_rune_power)).assertIsOff()
        seen(Res.string.companion_connect_again)
    }

    // ---- the list

    @Test
    fun `played matches with the result, the day and the score`() {
        val now = System.currentTimeMillis()
        val day = 24 * 60 * 60 * 1000L
        show(
            home(
                listOf(
                    played(LEGION, "11/5/17", isWin = true, now),
                    played("npc_dota_hero_axe", "6/9/14", isWin = false, now - day),
                    played("npc_dota_hero_lion", "1/2/3", isWin = null, now),
                ),
                isAddressOld = false,
            ),
        )

        seen(Res.string.companion_home_waiting)
        seen("Legion Commander")
        seen("11/5/17")
        seen("${text(Res.string.companion_win)}, ${text(Res.string.companion_today)}")
        seen("${text(Res.string.companion_loss)}, ${text(Res.string.companion_yesterday)}")
        seen("Today")
    }

    @Test
    fun `no matches yet`() {
        show(home())

        seen(Res.string.companion_home_empty)
        seen(Res.string.companion_home_empty_text)
        tapIcon(Res.string.companion_back)
        assertThat(actions.calls).containsExactly("back")
    }

    @Test
    fun `a new address of the phone leads to the first step`() {
        show(home(isAddressOld = true))

        seen(Res.string.companion_home_moved)
        gone(Res.string.companion_home_waiting)
        // nothing will come to the old address
        gone(Res.string.companion_home_empty)
        tap(Res.string.companion_home_update)
        assertThat(actions.calls).containsExactly("connect")

        pass(61_000)
        gone(Res.string.companion_home_dark)
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isFalse()
    }

    @Test
    fun `without a network the matches are there and the warning leads to its settings`() {
        show(home(listOf(played(LEGION, "11/5/17", isWin = true, System.currentTimeMillis())), isOffline = true))

        seen(Res.string.companion_home_offline)
        gone(Res.string.companion_home_waiting)
        seen("Legion Commander")
        tap(Res.string.companion_network_button)
        assertThat(actions.calls).containsExactly("network")

        // Wi-Fi often drops for a few seconds only: the phone on the table must not fall asleep before the game
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isTrue()
    }

    @Test
    fun `where the settings of Wi-Fi can not be opened there is no button for them`() {
        actions.hasNetworkSettings = false
        show(CompanionState.NoNetwork)
        seen(Res.string.companion_network_text)
        gone(Res.string.companion_network_button)

        state = home(isOffline = true)
        seen(Res.string.companion_home_offline)
        gone(Res.string.companion_network_button)
    }

    @Test
    fun `without a network and without matches starting Dota is not enough`() {
        show(home(isOffline = true))

        seen(Res.string.companion_home_offline)
        gone(Res.string.companion_home_empty)
    }

    @Test
    fun `after a quiet minute the screen is almost black, a touch brings it back`() {
        show(home())
        pass(59_000)
        gone(Res.string.companion_home_dark)
        pass(2_000)
        seen(Res.string.companion_home_dark)
        seen(Res.string.companion_home_dark_text)

        compose.onRoot().performClick()
        pass(1_000)
        gone(Res.string.companion_home_dark)
        assertThat(actions.calls).isEmpty()
    }

    // Dota says nothing until its first game is loaded: the phone has to live through the search and the draft
    @Test
    fun `the phone waits for a game 45 minutes and then may sleep`() {
        show(home())
        pass(44 * 60_000L)
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isTrue()

        pass(60_000L + 1_000)
        compose.waitForIdle()
        assertThat(compose.activity.window.decorView.keepsScreenOn()).isFalse()
    }

    private fun org.robolectric.shadows.ShadowVibrator.cancelNow() = compose.activity.getSystemService(VibratorManager::class.java).defaultVibrator.cancel()
}
