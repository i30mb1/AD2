package n7.ad2.games.internal.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import n7.ad2.games.internal.games.show.DailyResult
import n7.ad2.games.internal.games.show.DailyStore
import n7.ad2.games.internal.games.show.DailyStreak
import n7.ad2.games.internal.games.show.RoundAnswer
import n7.ad2.games.internal.games.xo.XoStore
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.room.GameMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the player has from the versions before: the files and the keys are written here by hand on purpose */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class OldPreferencesTest {

    private val day = LocalDate(2026, 11, 1)

    private fun preferences(file: String) = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences(file, Context.MODE_PRIVATE)

    @Test
    fun `the streak of the crosses stays, the bot and the friends are apart`() {
        preferences("games_xo").edit().putInt("streak_SOLO", 4).putInt("streak_VERSUS", 2).apply()

        val store = XoStore(PreferencesSettings(preferences(XoStore.FILE)))

        Truth.assertThat(store.streak(GameMode.SOLO).current).isEqualTo(4)
        Truth.assertThat(store.streak(GameMode.VERSUS).current).isEqualTo(2)
    }

    @Test
    fun `the experience stays and grows in the same place`() {
        preferences("games_progress").edit().putInt("xp", 340).apply()

        val store = ProgressStore(PreferencesSettings(preferences(ProgressStore.FILE)))
        store.add(30)

        Truth.assertThat(store.progress().xp).isEqualTo(370)
        Truth.assertThat(preferences("games_progress").getInt("xp", 0)).isEqualTo(370)
    }

    @Test
    fun `the challenge played today is not offered again and its streak goes on`() {
        preferences("games_daily").edit().putString("result", "2026-11-01;1:180,0:0").putString("streak_day", "2026-11-01").putInt("streak_days", 3).apply()

        val store = DailyStore(PreferencesSettings(preferences(DailyStore.FILE)))

        Truth.assertThat(store.result(day)).isEqualTo(DailyResult(day, listOf(RoundAnswer(correct = true, points = 180), RoundAnswer(correct = false, points = 0))))
        Truth.assertThat(store.streak()).isEqualTo(DailyStreak(day, 3))

        val tomorrow = day.plus(1, DateTimeUnit.DAY)
        store.save(DailyResult(tomorrow, listOf(RoundAnswer(correct = true, points = 150))))

        val saved = preferences("games_daily")
        Truth.assertThat(saved.getString("result", null)).isEqualTo("2026-11-02;1:150")
        Truth.assertThat(saved.getString("streak_day", null)).isEqualTo("2026-11-02")
        Truth.assertThat(saved.getInt("streak_days", 0)).isEqualTo(4)
    }
}
