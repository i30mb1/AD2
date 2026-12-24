package n7.ad2.games.internal.leaderboard

import com.google.common.truth.Truth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import n7.ad2.games.internal.data.MapSettings
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import org.junit.Test

internal class SettingsRecordsTest {

    private fun record(id: String, score: Int, at: Long = 0, mode: GameMode = GameMode.SOLO) = Record(id, id, "invoker", mode, score, at)

    @Test
    fun `the best result of a player stays, the best player is first`() = runBlocking<Unit> {
        val records = SettingsRecords(MapSettings())

        Truth.assertThat(records.submit(record("me", 100))).isTrue()
        Truth.assertThat(records.submit(record("me", 90))).isFalse()
        Truth.assertThat(records.submit(record("me", 300, at = 5))).isTrue()
        Truth.assertThat(records.merge(listOf(record("galaxy", 300, at = 1), record("me", 200)))).containsExactly(record("galaxy", 300, at = 1))
        records.submit(record("me", 7, mode = GameMode.COOP))

        Truth.assertThat(records.observe("invoker", GameMode.SOLO).first()).containsExactly(record("galaxy", 300, at = 1), record("me", 300, at = 5)).inOrder()
        Truth.assertThat(records.observe("xo", GameMode.SOLO).first()).isEmpty()
    }

    @Test
    fun `the records are there after the app is closed`() = runBlocking<Unit> {
        val settings = MapSettings()
        SettingsRecords(settings).submit(record("me", 100, at = 7))

        Truth.assertThat(SettingsRecords(settings).all()).containsExactly(record("me", 100, at = 7))
    }

    @Test
    fun `a broken text is as no records`() = runBlocking<Unit> {
        Truth.assertThat(SettingsRecords(MapSettings("records" to "[{")).all()).isEmpty()
    }
}
