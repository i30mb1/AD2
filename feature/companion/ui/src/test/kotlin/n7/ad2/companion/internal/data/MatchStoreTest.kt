package n7.ad2.companion.internal.data

import com.google.common.truth.Truth
import n7.ad2.companion.engine.MatchSummary
import n7.ad2.companion.internal.PlayedMatch
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

internal class MatchStoreTest {

    @get:Rule val folder = TemporaryFolder()

    private val file get() = folder.root.resolve("companion/matches.json")
    private fun match(id: String, kills: Int = 0) = MatchSummary(id, "npc_dota_hero_axe", true, true, kills, 1, 2, 1800, 500, 100, listOf("blink"), true)

    @Test
    fun `the newest match is on top and survives a restart`() {
        MatchStore(file).run {
            save(PlayedMatch(match("1"), playedAt = 10))
            save(PlayedMatch(match("2"), playedAt = 20))
        }
        Truth.assertThat(MatchStore(file).read().map { it.summary.matchId }).containsExactly("2", "1").inOrder()
    }

    @Test
    fun `the same match is replaced, not added`() {
        val store = MatchStore(file)
        store.save(PlayedMatch(match("1", kills = 3), playedAt = 10))
        store.save(PlayedMatch(match("1", kills = 7), playedAt = 20))
        Truth.assertThat(store.read().single().summary.kills).isEqualTo(7)
    }

    @Test
    fun `a broken file is an empty list`() {
        file.parentFile!!.mkdirs()
        file.writeText("{oops")
        Truth.assertThat(MatchStore(file).read()).isEmpty()
    }
}
