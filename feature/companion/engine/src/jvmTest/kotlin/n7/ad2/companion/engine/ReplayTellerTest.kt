package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class ReplayTellerTest {

    private val teller = ReplayTeller(FakeCatalog)
    private val replay get() = checkNotNull(teller.tell())
    private val me get() = replay.heroes.first()

    private fun send(clock: Int, at: Point = HOME, marks: List<GsiMark> = emptyList(), kills: Int = 0) =
        teller.add(packet(clock, at = at, minimap = marks, player = { it.copy(kills = kills) }))

    private fun where(hero: ReplayHero, clock: Float) = replay.place(hero, clock)?.let { Point((it.x * 2 - 1) * Point.HALF_MAP, (1 - it.y * 2) * Point.HALF_MAP) }
    private fun assertAt(hero: ReplayHero, clock: Float, place: Point) = assertThat(where(hero, clock)!!.distanceTo(place)).isLessThan(30f)
    private fun tower(at: Point, team: Int = 2, image: String = "minimap_tower90") = GsiMark(image, team, "npc_dota_tower", at.x, at.y)

    @Test
    fun `nothing was seen`() {
        assertThat(teller.tell()).isNull()
        teller.add(packet(map = { it.copy(state = "DOTA_GAMERULES_STATE_HERO_SELECTION") }))
        assertThat(teller.tell()).isNull()
    }

    @Test
    fun `the player walks and is between two places in the middle of a step`() {
        repeat(5) { send(clock = -2 + it, at = Point(it * 300f, 0f)) }
        assertThat(replay.from to replay.until).isEqualTo(-2 to 2)
        assertThat(me.valve to me.side).isEqualTo(LEGION to ReplaySide.PLAYER)
        assertAt(me, -2f, Point(0f, 0f))
        assertAt(me, -1f, Point(300f, 0f))
        assertAt(me, 2f, Point(1200f, 0f))
        assertThat(replay.way(me, since = -2f, clock = 1f).single()).hasSize(3)
    }

    @Test
    fun `nobody flies over the map after a teleport`() {
        send(clock = 0, at = HOME)
        send(clock = 2, at = FAR)
        assertAt(me, .9f, HOME)
        assertAt(me, 1.1f, FAR)
        assertThat(replay.way(me, since = 0f, clock = 2f)).hasSize(2)
    }

    @Test
    fun `friends are always there, an invisible one too, enemies only while they are seen`() {
        val friend = ally(Point(1000f, 1000f))
        val enemy = GsiMark("minimap_enemyicon", 3, "npc_dota_hero_2", 2000f, 2000f)
        send(clock = 0, marks = listOf(friend, enemy))
        send(clock = 2, marks = listOf(friend.copy(image = "minimap_heroinvis")))
        send(clock = 4, marks = listOf(friend, enemy))
        // a hero without a place stands for a moment in the very middle
        send(clock = 6, marks = listOf(friend.copy(x = 0f, y = 0f), enemy))

        val (_, sniper, two) = replay.heroes
        assertThat(sniper.valve to sniper.side).isEqualTo(SNIPER to ReplaySide.ALLY)
        assertThat(two.side).isEqualTo(ReplaySide.ENEMY)
        assertThat(listOf(0f, 2f, 4f, 6f).map { where(sniper, it) != null }).containsExactly(true, true, true, false).inOrder()
        assertThat(listOf(0f, 2f, 4f, 6f).map { where(two, it) != null }).containsExactly(true, false, true, true).inOrder()
        assertThat(replay.heroes.all { it.places.size == 4 }).isTrue()
    }

    @Test
    fun `packets that came late leave no hole, a long silence does`() {
        send(clock = 0, at = Point(0f, 0f))
        send(clock = 10, at = Point(1000f, 0f))
        send(clock = 100, at = Point(2000f, 0f))
        assertAt(me, 5f, Point(500f, 0f))
        assertThat(where(me, 50f)).isNull()
        assertAt(me, 100f, Point(2000f, 0f))
    }

    @Test
    fun `a pause and a clock that went mad change nothing`() {
        send(clock = 10)
        send(clock = 10, at = FAR)
        send(clock = 4, at = FAR)
        send(clock = 1_000_000, at = FAR)
        send(clock = 12)
        assertThat(replay.until).isEqualTo(12)
        assertAt(me, 10f, HOME)
    }

    @Test
    fun `buildings fall on both sides, the one that was only not sent stands`() {
        val own = tower(Point(-1000f, -1000f))
        val barracks = tower(Point(3000f, 3000f), team = 3, image = "minimap_racks45")
        val ancient = tower(Point(5000f, 5000f), team = 3, image = "minimap_ancient")
        send(clock = 0, marks = listOf(own, barracks, ancient))
        // no map in the packet at all
        send(clock = 2)
        send(clock = 4, marks = listOf(own, ancient))
        send(clock = 6, marks = listOf(own, barracks, ancient))
        send(clock = 8, marks = listOf(barracks, ancient))
        send(clock = 10, marks = listOf(barracks, ancient))
        assertThat(replay.buildings.map { Triple(it.kind, it.isOwn, it.fellAt) }).containsExactly(
            Triple(BuildingKind.TOWER, true, 8), Triple(BuildingKind.BARRACKS, false, null), Triple(BuildingKind.ANCIENT, false, null),
        ).inOrder()
    }

    @Test
    fun `a dead friend is not on the map until he comes back`() {
        val place = Point(1000f, 1000f)
        val body = GsiMark("minimap_death", 0, null, 1001f, 999f)
        send(clock = 0, marks = listOf(ally(place)))
        send(clock = 2, marks = listOf(ally(place), body))
        // the mark of the death is gone long before the hero is back
        send(clock = 4, marks = listOf(ally(place)))
        send(clock = 6, marks = listOf(ally(HOME)))
        // now he only stands there
        send(clock = 8, marks = listOf(ally(HOME)))
        val friend = replay.heroes[1]
        assertThat(listOf(0f, 2f, 4f, 6f, 8f).map { where(friend, it) != null }).containsExactly(true, false, false, true, true).inOrder()
    }

    @Test
    fun `nobody knows when a building fell while the phone was away`() {
        val one = tower(Point(-1000f, -1000f))
        val two = tower(Point(1000f, 1000f))
        val three = tower(Point(3000f, 3000f))
        send(clock = 0, marks = listOf(one, two, three))
        // the first packet after a silence may have no map
        send(clock = 600)
        send(clock = 602, marks = listOf(two, three))
        send(clock = 604, marks = listOf(three))
        assertThat(replay.buildings.map { it.fellAt to it.isFallSeen }).containsExactly(602 to false, 604 to true, null to true).inOrder()
    }

    @Test
    fun `the ancient of the one who lost falls at the very end`() {
        val own = tower(Point(-5000f, -5000f), image = "minimap_ancient")
        val enemy = tower(Point(5000f, 5000f), team = 3, image = "minimap_ancient")
        repeat(3) { send(clock = it * 2, marks = listOf(own, enemy)) }
        fun fallen(isWin: Boolean?) = teller.tell(isWin)!!.buildings.map { it.fellAt }
        assertThat(fallen(isWin = true)).containsExactly(null, 4).inOrder()
        assertThat(fallen(isWin = false)).containsExactly(4, null).inOrder()
        assertThat(fallen(isWin = null)).containsExactly(null, null)
    }

    @Test
    fun `kills of the player, those before the phone came are not known`() {
        send(clock = 600, kills = 3)
        send(clock = 602, kills = 3)
        send(clock = 604, kills = 5)
        send(clock = 606, kills = 5)
        // what happened in a long silence has no time
        send(clock = 900, kills = 7)
        send(clock = 902, kills = 8)
        assertThat(replay.kills).containsExactly(604, 604, 902).inOrder()
    }

    @Test
    fun `goes to a file and back`() {
        repeat(3) { send(clock = it * 2, at = Point(it * 300f, 0f), marks = listOf(tower(HOME))) }
        val text = Json.encodeToString(replay)
        val back = Json.decodeFromString<MatchReplay>(text)
        assertThat(back.heroes.single().places).isEqualTo(me.places)
        assertThat(back.buildings).isEqualTo(replay.buildings)
    }

    private companion object {
        val HOME = Point(-5000f, -5000f)
        val FAR = Point(4000f, 4000f)
    }
}
