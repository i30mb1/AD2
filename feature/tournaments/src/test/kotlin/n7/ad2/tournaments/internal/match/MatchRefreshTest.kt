package n7.ad2.tournaments.internal.match

import kotlin.time.Duration.Companion.seconds
import n7.ad2.tournaments.internal.data.MatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The page of a match that is on is read again by itself: the score and the game time change without leaving it. */
class MatchRefreshTest {

    @Test
    fun `a live match is read again every half a minute`() {
        assertEquals(30.seconds, refreshDelay(MatchStatus.LIVE))
    }

    @Test
    fun `a match that has not started is checked once a minute to catch its start`() {
        assertEquals(60.seconds, refreshDelay(MatchStatus.UPCOMING))
    }

    @Test
    fun `a finished match is not read again`() {
        assertNull(refreshDelay(MatchStatus.FINISHED))
    }
}
