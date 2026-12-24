package n7.ad2.companion.internal.data

import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.ReplayHero
import n7.ad2.companion.engine.ReplaySide
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

internal class ReplayStoreTest {

    @get:Rule val folder = TemporaryFolder()

    private val store get() = ReplayStore(folder.root.toOkioPath() / "replays")

    private fun replay(vararg places: Int) = MatchReplay(-10, listOf(ReplayHero("npc_dota_hero_axe", ReplaySide.PLAYER, places)), emptyList(), listOf(5))

    @Test
    fun `a replay is kept and replaced`() {
        assertThat(store.has("77")).isFalse()
        assertThat(store.read("77")).isNull()
        store.save("77", replay(1, 2))
        store.save("77", replay(1, 2, 3))
        assertThat(store.has("77")).isTrue()
        assertThat(store.read("77")!!.heroes.single().places).isEqualTo(intArrayOf(1, 2, 3))
        assertThat(store.has("7")).isFalse()
    }

    @Test
    fun `a broken file is no replay`() {
        folder.root.resolve("replays").mkdirs()
        folder.root.resolve("replays/77.gz").writeText("what is it")
        assertThat(store.read("77")).isNull()
    }
}
