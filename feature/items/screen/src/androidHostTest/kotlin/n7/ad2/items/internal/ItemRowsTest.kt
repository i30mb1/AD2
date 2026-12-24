package n7.ad2.items.internal

import org.junit.Assert.assertEquals
import org.junit.Test

/** A section of the item grid never ends with a row that is mostly empty: the leftover items are shared by the last rows. */
class ItemRowsTest {

    @Test
    fun `a section that divides evenly is plain rows`() {
        assertEquals(listOf(3, 3, 3), rowSizes(count = 9, perRow = 3))
    }

    @Test
    fun `one leftover item joins the last row`() {
        assertEquals(listOf(3, 3, 3, 4), rowSizes(count = 13, perRow = 3))
    }

    @Test
    fun `two leftover items make the last two rows one item wider`() {
        assertEquals(listOf(3, 4, 4), rowSizes(count = 11, perRow = 3))
        assertEquals(listOf(4, 4), rowSizes(count = 8, perRow = 3))
    }

    @Test
    fun `a section too small to share its leftover keeps a short last row`() {
        assertEquals(listOf(3, 2), rowSizes(count = 5, perRow = 3))
        assertEquals(listOf(2), rowSizes(count = 2, perRow = 3))
    }

    @Test
    fun `an empty section has no rows`() {
        assertEquals(emptyList<Int>(), rowSizes(count = 0, perRow = 3))
    }
}
