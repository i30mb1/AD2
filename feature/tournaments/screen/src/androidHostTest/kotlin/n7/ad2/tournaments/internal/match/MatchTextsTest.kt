package n7.ad2.tournaments.internal.match

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** The texts are the ones the formats of Java gave when the screen was only on Android. */
class MatchTextsTest {

    private val locale = Locale.getDefault()
    private val zone = TimeZone.getDefault()

    @After
    fun tearDown() {
        Locale.setDefault(locale)
        TimeZone.setDefault(zone)
    }

    @Test
    fun `how a player plays has two digits after the point`() {
        for (deaths in 1..60) for (done in 0..400) {
            val kda = done.toDouble() / deaths
            assertEquals("$done/$deaths", "%.2f".format(Locale.US, kda), kdaText(kda))
        }
        for (thousandths in 0..20_000) assertEquals("%.2f".format(Locale.US, thousandths / 1000.0), kdaText(thousandths / 1000.0))
    }

    @Test
    fun `how long a game was`() {
        for (seconds in listOf(1, 59, 60, 65, 1234, 3661, 7200)) assertEquals("%d:%02d".format(Locale.US, seconds / 60, seconds % 60), durationText(seconds))
    }

    @Test
    fun `when a match begins is told in the language and the time zone of the phone`() {
        for (language in listOf("ru", "en")) for (city in listOf("Europe/Moscow", "Asia/Vladivostok", "America/New_York")) {
            Locale.setDefault(Locale.forLanguageTag(language))
            TimeZone.setDefault(TimeZone.getTimeZone(city))
            val old = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault())
            for (month in 0..12) {
                val seconds = 1_790_000_000L + month * 2_600_000
                assertEquals(old.format(Instant.ofEpochSecond(seconds)), dateText(seconds))
            }
        }
    }

    @Test
    fun `a time that is not there or can not be is not shown`() {
        assertEquals(listOf("", "", ""), listOf(0, -1, Long.MAX_VALUE).map(::dateText))
    }
}
