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

    private fun visible(vararg numbers: Int) = numbers.map { GsiMark("minimap_enemyicon", 3, "npc_dota_hero_$it", 10f * it, 20f) }

    private fun look(time: Int, marks: List<GsiMark> = emptyList(), score: Int = 0, kills: List<GsiKill> = emptyList(), isPicking: Boolean = false) =
        watch.update(
            packet(minimap = marks, map = { it.copy(gameTime = time, radiantScore = score) }).copy(kills = kills),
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

    @Test
    fun `the only one who has gone with the kill is dead and is known the next time`() {
        val first = GsiKill(victim = 3, time = 100.5f)
        look(99, visible(5, 6))
        look(100, visible(5, 6), score = 1, kills = listOf(first))
        look(101, visible(6), score = 1, kills = listOf(first))
        look(103, visible(6), score = 1, kills = listOf(first))
        assertThat(of(5, at = 103).isDead).isTrue()

        look(150, visible(5, 6), score = 1)
        assertThat(of(5, at = 150).isDead).isFalse()

        // both go into the dark, the number says who died
        look(200, visible(5, 6), score = 2, kills = listOf(GsiKill(3, 200f)))
        look(204, score = 2)
        assertThat(of(5, at = 204).isDead).isTrue()
        assertThat(of(6, at = 204).isDead).isFalse()
    }

    @Test
    fun `two who have gone together are not called dead, nor is anyone when an ally dies`() {
        look(100, visible(5, 6), score = 1, kills = listOf(GsiKill(3, 100f)))
        look(104, score = 1)
        assertThat(watch.show(104).none { it.isDead }).isTrue()

        look(200, visible(5, 6), score = 1, kills = listOf(GsiKill(0, 200f)))
        look(204, visible(6), score = 1)
        assertThat(watch.show(204).none { it.isDead }).isTrue()
    }

    @Test
    fun `the dead one is missing again only after the way back`() {
        look(100, visible(5), score = 1, kills = listOf(GsiKill(3, 100f)))
        look(104, score = 1)
        assertThat(of(5, at = 110).isDead).isTrue()
        assertThat(of(5, at = 200).isDead).isFalse()
        assertThat(of(5, at = 200).unseen).isLessThan(100)
    }
}
