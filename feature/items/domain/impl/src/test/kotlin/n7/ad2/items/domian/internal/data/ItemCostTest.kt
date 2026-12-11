package n7.ad2.items.domian.internal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The list shows the price on every item, it is read from the item's own description. */
class ItemCostTest {

    @Test
    fun `the price is the number of the cost field`() {
        assertEquals(2250, parseItemCost("""{"name":"Blink Dagger","cost":"2250","boughtFrom":"Arcane"}"""))
    }

    @Test
    fun `an item that is not sold has no price - zero is not shown as a price`() {
        assertNull(parseItemCost("""{"name":"Aegis of the Immortal","cost":"0"}"""))
    }

    @Test
    fun `a description without the field or with a broken one has no price`() {
        assertNull(parseItemCost("""{"name":"Trusty Shovel"}"""))
        assertNull(parseItemCost("""{"name":"X","cost":"?"}"""))
    }
}
