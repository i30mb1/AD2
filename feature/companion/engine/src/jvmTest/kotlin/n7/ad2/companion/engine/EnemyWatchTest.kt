package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EnemyWatchTest {

    private val watch = EnemyWatch(FakeCatalog)
    private val enemies = (5..9).map { "npc_dota_hero_$it" }
    private val allies = (1..4).map { "npc_dota_hero_$it" }

    /** Five places of the screen before the match: in the packet the own five stand on them first, then the others. */
    private val stand = listOf(1088f to 0f, 176f to 370f, 176f to -370f, 752f to 144f, 752f to -144f)
    private val ten = (listOf(LEGION) + allies + enemies).mapIndexed { index, name ->
        GsiMark("minimap_plaincircle", 2, name, stand[index % 5].first, stand[index % 5].second)
    }

    private fun visible(vararg numbers: Int, step: Int = 0) = numbers.map { GsiMark("minimap_enemyicon", 3, "npc_dota_hero_$it", 10f * it + step, 20f) }

    private fun look(
        time: Int,
        marks: List<GsiMark> = emptyList(),
        score: Int = 0,
        theirScore: Int = 0,
        kills: List<GsiKill> = emptyList(),
        buybacks: List<GsiBuyback> = emptyList(),
        isPicking: Boolean = false,
    ) = watch.update(
        packet(minimap = marks, map = { it.copy(gameTime = time, radiantScore = score, direScore = theirScore) }).copy(kills = kills, buybacks = buybacks),
        isPicking,
        time,
    )

    private fun names() = watch.show(0).map { it.hero.valve }
    private fun of(number: Int, at: Int) = watch.show(at).first { it.hero.valve == "npc_dota_hero_$number" }

    @Test
    fun `the second five of the screen before the match are the enemies`() {
        look(0, listOf(GsiMark("minimap_plaincircle", 2, LEGION)) + ten, isPicking = true)

        assertThat(names()).containsExactlyElementsIn(enemies).inOrder()
        assertThat(watch.show(0).map { it.unseen }.distinct()).containsExactly(null)
    }

    @Test
    fun `not all ten are known - nobody is guessed`() {
        look(0, ten.dropLast(1), isPicking = true)
        assertThat(names()).isEmpty()
    }

    @Test
    fun `an ally taken for an enemy leaves when the team stands on the map`() {
        look(0, listOf(ten.first()) + ten.drop(5) + ten.slice(1..4), isPicking = true)
        assertThat(names()).containsExactlyElementsIn(enemies.take(1) + allies)

        look(10, allies.map { GsiMark("minimap_herocircle", 2, it) })
        assertThat(names()).containsExactly(enemies.first())
        look(20, visible(6))
        assertThat(names()).containsExactlyElementsIn(enemies.take(2))
    }

    @Test
    fun `seconds without an enemy go from the last time on the map`() {
        look(100, visible(5, 6))
        look(103, visible(6))

        assertThat(of(5, at = 107).unseen).isEqualTo(7)
        assertThat(of(5, at = 107).place).isNull()
        assertThat(of(6, at = 103).unseen).isEqualTo(0)
        assertThat(of(6, at = 103).place).isNotNull()
    }

    private val everybody = visible(5, 6, 7, 8, 9)
    private fun dead(at: Int) = watch.show(at).filter { it.isDead }.map { it.hero.valve.last().digitToInt() }

    /** The mark of the dead one lies on the map for some seconds where the hero fell, the others walk. */
    @Test
    fun `the dead one is the one who does not move after the kill, and is known the next time`() {
        val first = GsiKill(victim = 3, time = 100.5f)
        look(100, everybody, score = 1, kills = listOf(first))
        look(101, everybody, score = 1, kills = listOf(first))
        assertThat(dead(101)).isEmpty()
        look(103, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1, kills = listOf(first))
        assertThat(dead(103)).containsExactly(5)
        assertThat(of(5, at = 103).place).isNull()
        // nobody has seen the hero since, but it is not missing
        look(112, score = 1)
        assertThat(dead(111)).containsExactly(5)

        look(150, visible(5, 6, 7, 8, 9, step = 9), score = 1)
        assertThat(dead(150)).isEmpty()

        look(200, everybody, score = 2, kills = listOf(GsiKill(3, 200f)))
        assertThat(dead(200)).containsExactly(5)
        // the mark makes its last step to the place of the death
        look(202, visible(5, step = 3), score = 2)
        assertThat(dead(202)).containsExactly(5)
    }

    @Test
    fun `who walks again has come back for gold`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        look(102, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1)
        assertThat(dead(102)).containsExactly(5)
        look(105, visible(5, step = 40), score = 1)
        assertThat(dead(105)).isEmpty()
        assertThat(of(5, at = 105).unseen).isEqualTo(0)
    }

    @Test
    fun `a body that was found later is not a living hero`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        look(102, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1)
        assertThat(dead(102)).containsExactly(5)
        // the next time he falls where nobody looks
        look(150, visible(6, 7, 8, 9), score = 1)
        look(151, visible(6, 7, 8, 9), score = 2, kills = listOf(GsiKill(3, 151f)))
        look(155, visible(5, step = 90), score = 2)
        look(156, visible(5, step = 90), score = 2)
        assertThat(dead(156)).containsExactly(5)
        look(157, visible(5, step = 95), score = 2)
        assertThat(dead(157)).isEmpty()
    }

    @Test
    fun `nobody is called dead by a guess, nor when an ally dies`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        look(104, visible(5, 6) + visible(7, 8, 9, step = 5), score = 1)
        look(120, score = 1)
        assertThat(dead(109)).isEmpty()

        look(200, everybody, score = 1, kills = listOf(GsiKill(0, 200f)))
        look(201, everybody, score = 1)
        look(204, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1)
        assertThat(dead(204)).isEmpty()
    }

    @Test
    fun `two deaths of one player are enough when the others walked at different times`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        look(104, visible(5, 6) + visible(7, 8, 9, step = 5), score = 1)
        look(200, visible(6), score = 2, kills = listOf(GsiKill(3, 200f)))
        look(201, visible(6), score = 2)
        look(204, visible(6, step = 5), score = 2)
        assertThat(dead(204)).containsExactly(5)
    }

    @Test
    fun `the dead one is missing again only after the way back`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        look(104, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1)
        look(130, score = 1)
        assertThat(of(5, at = 200).isDead).isFalse()
        assertThat(of(5, at = 200).unseen).isEqualTo(88)
    }

    private fun buybacks(at: Int) = watch.show(at).mapNotNull { enemy -> enemy.buyback?.let { enemy.hero.valve.last().digitToInt() to it } }.toMap()

    /** The player number 3 is the hero 5. */
    private fun killFifth(at: Int = 100) {
        look(at, everybody, score = 1, kills = listOf(GsiKill(3, at.toFloat())))
        look(at + 1, everybody, score = 1)
        look(at + 3, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1)
    }

    @Test
    fun `who has bought back is alive at once and can not do it again for eight minutes`() {
        killFifth()
        assertThat(dead(103)).containsExactly(5)

        val buyback = listOf(GsiBuyback(player = 3, time = 110.2f))
        look(110, score = 1, buybacks = buyback)
        assertThat(dead(110)).isEmpty()
        assertThat(buybacks(110)).containsExactly(5, 480)
        assertThat(of(5, at = 115).unseen).isEqualTo(5)

        // the same event is in the packets for some seconds
        look(114, score = 1, buybacks = buyback)
        assertThat(buybacks(114)).containsExactly(5, 476)
        assertThat(buybacks(589)).containsExactly(5, 1)
        assertThat(buybacks(590)).isEmpty()
    }

    @Test
    fun `a buyback is told only when the number is one enemy, and is counted from its own moment`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        look(104, visible(5, 6) + visible(7, 8, 9, step = 5), score = 1)
        look(120, score = 1, buybacks = listOf(GsiBuyback(3, 120f)))
        assertThat(buybacks(120)).isEmpty()

        look(200, visible(6), score = 2, kills = listOf(GsiKill(3, 200f)))
        look(201, visible(6), score = 2)
        look(204, visible(6, step = 5), score = 2)
        assertThat(buybacks(204)).containsExactly(5, 396)
        // it was before this death
        assertThat(dead(204)).containsExactly(5)
    }

    @Test
    fun `a buyback of a teammate is on nobody's face`() {
        killFifth()
        look(120, everybody, score = 1, theirScore = 1, kills = listOf(GsiKill(0, 120f)))
        look(125, score = 1, theirScore = 1, buybacks = listOf(GsiBuyback(0, 125f)))
        assertThat(buybacks(125)).isEmpty()
    }

    /** Nobody knows then which of the numbers is a teammate. */
    @Test
    fun `a number that has died together with one of the other team is not an enemy yet`() {
        look(100, everybody, score = 1, theirScore = 1, kills = listOf(GsiKill(0, 100f), GsiKill(3, 100f)))
        look(101, everybody, score = 1, theirScore = 1)
        look(104, visible(5) + visible(6, 7, 8, 9, step = 5), score = 1, theirScore = 1)
        look(110, score = 1, theirScore = 1, buybacks = listOf(GsiBuyback(0, 110f), GsiBuyback(3, 110f)))
        assertThat(dead(104)).isEmpty()
        assertThat(buybacks(110)).isEmpty()
    }

    /** The packet with the death of an enemy was lost and a teammate fell to a creep meanwhile. */
    @Test
    fun `two numbers of one enemy mean that nobody is known`() {
        killFifth()
        look(150, score = 1, buybacks = listOf(GsiBuyback(3, 150f)))
        assertThat(buybacks(150)).containsExactly(5, 480)

        look(200, everybody, score = 2, kills = listOf(GsiKill(0, 200f)))
        look(201, everybody, score = 2)
        look(204, visible(5) + visible(6, 7, 8, 9, step = 5), score = 2)
        assertThat(buybacks(204)).isEmpty()
    }

    @Test
    fun `a known enemy dies together with a teammate`() {
        killFifth()
        look(150, visible(5, 6, 7, 8, 9, step = 9), score = 1)
        look(200, everybody, score = 2, theirScore = 1, kills = listOf(GsiKill(0, 200f), GsiKill(3, 200f)))
        assertThat(dead(200)).containsExactly(5)
    }

    @Test
    fun `who walks at once after a buyback does not leave the death to another one`() {
        look(100, everybody, score = 1, kills = listOf(GsiKill(3, 100f)))
        look(101, everybody, score = 1)
        val walking = visible(5, step = 90) + visible(6, 7, 8, step = 5) + visible(9)
        look(103, walking, score = 1, buybacks = listOf(GsiBuyback(3, 103f)))
        look(104, walking, score = 1)
        assertThat(dead(104)).isEmpty()
        assertThat(buybacks(104)).isEmpty()
    }

    private fun level(level: Int) = watch.update(packet(minimap = everybody, hero = { it.copy(level = level) }), isPicking = false, time = 100)
    private fun ultimate(at: Int, of: Int = 5) = of(of, at).ultimate

    @Test
    fun `a used ultimate is counted down to the moment it is there again`() {
        level(6)
        assertThat(ultimate(at = 100)).isNull()
        watch.markUltimate("npc_dota_hero_5", 100)
        assertThat(ultimate(at = 100)).isEqualTo(100)
        assertThat(ultimate(at = 170)).isEqualTo(30)
        assertThat(ultimate(at = 170, of = 6)).isNull()
        // it is said for a while that it is ready
        assertThat(ultimate(at = 205)).isEqualTo(0)
        assertThat(ultimate(at = 230)).isNull()
        watch.markUltimate("npc_dota_hero_5", 230)
        assertThat(ultimate(at = 230)).isEqualTo(100)
    }

    @Test
    fun `the cooldown is of the level of the player`() {
        listOf(1 to 100, 11 to 100, 12 to 80, 18 to 60, 30 to 60).forEach { (level, cooldown) ->
            level(level)
            watch.markUltimate("npc_dota_hero_6", 100)
            assertThat(ultimate(at = 100, of = 6)).isEqualTo(cooldown)
            watch.markUltimate("npc_dota_hero_6", 100)
        }
    }

    @Test
    fun `the second tap takes it back, an ultimate without a cooldown is not counted`() {
        level(6)
        watch.markUltimate("npc_dota_hero_5", 100)
        watch.markUltimate("npc_dota_hero_5", 103)
        assertThat(ultimate(at = 103)).isNull()

        // later it is a new cast: the real cooldown may be shorter
        watch.markUltimate("npc_dota_hero_5", 110)
        watch.markUltimate("npc_dota_hero_5", 150)
        assertThat(ultimate(at = 150)).isEqualTo(100)

        watch.markUltimate("npc_dota_hero_9", 100)
        assertThat(ultimate(at = 100, of = 9)).isNull()
        watch.markUltimate("nobody", 100)
    }
}
