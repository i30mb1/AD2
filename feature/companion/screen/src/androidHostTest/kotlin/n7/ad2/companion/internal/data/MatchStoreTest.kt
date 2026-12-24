package n7.ad2.companion.internal.data

import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.engine.DeathCause
import n7.ad2.companion.engine.MapShare
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.MatchSummary
import n7.ad2.companion.engine.StoryDeath
import n7.ad2.companion.engine.StoryPurchase
import n7.ad2.companion.internal.PlayedMatch
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

internal class MatchStoreTest {

    @get:Rule val folder = TemporaryFolder()

    private val file get() = folder.root.resolve("companion/matches.json")
    private fun match(id: String, kills: Int = 0) = MatchSummary(id, "npc_dota_hero_axe", true, true, kills, 1, 2, 1800, 500, 100, listOf("blink"), true)

    @Test
    fun `the newest match is on top and survives a restart`() {
        MatchStore(file.toOkioPath()).run {
            save(PlayedMatch(match("1"), playedAt = 10))
            save(PlayedMatch(match("2"), playedAt = 20))
        }
        assertThat(MatchStore(file.toOkioPath()).read().map { it.summary.matchId }).containsExactly("2", "1").inOrder()
    }

    @Test
    fun `the same match is replaced, not added`() {
        val store = MatchStore(file.toOkioPath())
        store.save(PlayedMatch(match("1", kills = 3), playedAt = 10))
        store.save(PlayedMatch(match("1", kills = 7), playedAt = 20))
        assertThat(store.read().single().summary.kills).isEqualTo(7)
    }

    @Test
    fun `a story is added to its match and goes away when the match goes on`() {
        val story = MatchStory(listOf(StoryPurchase("blink", 720)), listOf(StoryDeath(600, MapShare(.5f, .5f), 30, 900, listOf(DeathCause.ALONE))), true, false, true, 1800)
        val store = MatchStore(file.toOkioPath())
        store.save(PlayedMatch(match("1").copy(isFinished = false), playedAt = 10))
        store.save(PlayedMatch(match("2"), playedAt = 20))
        store.addStory("1", story)
        assertThat(MatchStore(file.toOkioPath()).read().map { it.story }).containsExactly(null, story).inOrder()
        store.save(PlayedMatch(match("1", kills = 9), playedAt = 30))
        assertThat(store.read().mapNotNull { it.story }).isEmpty()

        // the same result again, a moment later
        store.addStory("1", story)
        store.save(PlayedMatch(match("1", kills = 9), playedAt = 40))
        assertThat(store.read().first().story).isEqualTo(story)
    }

    @Test
    fun `the list of an older version is read`() {
        file.parentFile!!.mkdirs()
        val summary = """{"matchId":"1","heroValve":"npc_dota_hero_axe","isFinished":true,"isWin":true,"kills":1,"deaths":1,"assists":1,"durationSeconds":1,"goldPerMinute":1,"lastHits":1,"items":[],"isComplete":true}"""
        file.writeText("""[{"summary":$summary,"playedAt":5}]""")
        assertThat(MatchStore(file.toOkioPath()).read().single().story).isNull()
    }

    @Test
    fun `a broken file is an empty list`() {
        file.parentFile!!.mkdirs()
        file.writeText("{oops")
        assertThat(MatchStore(file.toOkioPath()).read()).isEmpty()
    }
}
