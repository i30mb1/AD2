package n7.ad2.news.internal

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

internal class NewsDateFormatTest {

    private val before = Locale.getDefault()

    @After
    fun tearDown() = Locale.setDefault(before)

    private fun noon(day: LocalDate): Long = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toEpochSecond()

    @Test
    fun `the list has the year of old news only and no dots`() {
        Locale.setDefault(Locale.forLanguageTag("ru"))
        assertEquals("7 окт 2025", formatShortNewsDate(noon(LocalDate.of(2025, 10, 7))))
        assertEquals("7 окт", formatShortNewsDate(noon(LocalDate.now().withMonth(10).withDayOfMonth(7))))
    }

    @Test
    fun `the page has the whole date in the language of the phone`() {
        val day = noon(LocalDate.of(2026, 9, 15))
        Locale.setDefault(Locale.forLanguageTag("ru"))
        assertEquals("15 сентября 2026", formatLongNewsDate(day))
        Locale.setDefault(Locale.US)
        assertEquals("15 September 2026", formatLongNewsDate(day))
    }

    @Test
    fun `news saved before the dates were stored have none`() {
        assertEquals("", formatShortNewsDate(0))
        assertEquals("", formatLongNewsDate(0))
    }
}
