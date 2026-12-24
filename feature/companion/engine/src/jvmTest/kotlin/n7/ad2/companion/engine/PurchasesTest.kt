package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PurchasesTest {

    private val purchases = Purchases(FakeCatalog)
    private var now = 0L

    private fun see(items: Map<String, GsiItem>, gold: Int = 0, after: Int = 1, isKept: Boolean = false): Map<String, Int> {
        now += after * 1000L
        return purchases.update(items + SCROLL, gold, isKept, now)
    }

    @Test
    fun `the hero, the backpack and the stash are counted, empty places and the neutral one are not`() {
        val items = mapOf(
            "slot0" to GsiItem("item_mithril_hammer", OWN_ID),
            "slot8" to GsiItem("item_mithril_hammer", OWN_ID),
            "slot1" to GsiItem("empty"),
            "stash5" to GsiItem("item_recipe_desolator", OWN_ID),
            "neutral0" to GsiItem("item_ogre_axe", OWN_ID),
        )

        assertThat(see(items)).containsExactly("mithril_hammer", 2, "recipe_desolator", 1)
    }

    @Test
    fun `an eaten blessing leaves nothing on the way`() {
        purchases.update(slots("ultimate_scepter") + stash("recipe_ultimate_scepter_2") + SCROLL, 0, false, 1000, hasScepter = true)
        assertThat(purchases.update(SCROLL, 0, false, 2000, hasScepter = true)).isEmpty()
    }

    @Test
    fun `the recipe of the first level is inside the next one`() {
        see(slots("travel_boots") + stash("recipe_travel_boots"))
        assertThat(see(slots("travel_boots_2"))).containsExactly("travel_boots_2", 1)
    }

    @Test
    fun `things of an ally are not the player's`() {
        assertThat(see(slots("ogre_axe", purchaser = OWN_ID + 1))).isEmpty()
    }

    @Test
    fun `the number of the player is kept when the scroll is spent`() {
        see(emptyMap())
        val items = slots("ogre_axe", purchaser = OWN_ID + 1) + mapOf("slot3" to GsiItem("item_blink", OWN_ID), "teleport0" to GsiItem("empty"))

        assertThat(purchases.update(items, 0, false, 5000)).containsExactly("blink", 1)
    }

    @Test
    fun `a part that left the stash is with the courier for 180 seconds`() {
        see(stash("ogre_axe"))

        assertThat(see(emptyMap())).containsExactly("ogre_axe", 1)
        assertThat(see(emptyMap(), after = 179)).containsExactly("ogre_axe", 1)
        assertThat(see(emptyMap(), after = 1)).isEmpty()
    }

    @Test
    fun `a part the courier brought is counted once`() {
        see(stash("ogre_axe"))
        see(emptyMap())

        assertThat(see(slots("ogre_axe"))).containsExactly("ogre_axe", 1)
        assertThat(see(slots("ogre_axe"), after = 200)).containsExactly("ogre_axe", 1)
    }

    @Test
    fun `parts of a built item are gone, the ones with the courier too`() {
        see(stash("ogre_axe"))
        see(slots("mithril_hammer", "recipe_black_king_bar"))

        assertThat(see(slots("black_king_bar"))).containsExactly("black_king_bar", 1)
    }

    @Test
    fun `small parts of a part are gone with it`() {
        see(slots("circlet", "platemail", "hyperstone"))

        assertThat(see(slots("assault"))).containsExactly("assault", 1)
    }

    @Test
    fun `one hammer of two is gone`() {
        see(slots("mithril_hammer", "mithril_hammer", "ogre_axe"))

        assertThat(see(slots("mithril_hammer", "black_king_bar"))).containsExactly("mithril_hammer", 1, "black_king_bar", 1)
    }

    @Test
    fun `a part is sold when the gold grew by almost a half of the price in the same packet`() {
        see(slots("ogre_axe"), gold = 100)

        assertThat(see(emptyMap(), gold = 600)).isEmpty()
    }

    @Test
    fun `at the limit of the gold a sale adds nothing`() {
        see(slots("ogre_axe"), gold = 99_999)

        assertThat(see(emptyMap(), gold = 99_999)).isEmpty()
    }

    @Test
    fun `a thing given back for its whole price was not a purchase`() {
        see(slots("ogre_axe", "mithril_hammer"), gold = 0)
        see(slots("mithril_hammer"), gold = 1000)
        assertThat(purchases.undone).containsExactly("ogre_axe")

        see(emptyMap(), gold = 1800)
        assertThat(purchases.undone).isEmpty()
    }

    @Test
    fun `a small growth of the gold is not a sale`() {
        see(slots("ogre_axe"), gold = 100)

        assertThat(see(emptyMap(), gold = 540)).containsExactly("ogre_axe", 1)
    }

    @Test
    fun `one sale does not explain two lost parts`() {
        see(slots("ogre_axe", "mithril_hammer"), gold = 0)

        assertThat(see(emptyMap(), gold = 800)).containsExactly("ogre_axe", 1)
    }

    @Test
    fun `the bear of Lone Druid carries things to the end of the match`() {
        see(slots("mithril_hammer"), isKept = true)

        assertThat(see(emptyMap(), after = 2000, isKept = true)).containsExactly("mithril_hammer", 1)
    }

    @Test
    fun `at the limit of gold a thing that stayed for a moment is undone, an old one is sold`() {
        see(emptyMap(), gold = 99_999)
        see(slots("blink"), gold = 99_999)
        see(emptyMap(), gold = 99_999, after = 5)
        assertThat(purchases.undone).containsExactly("blink")

        see(slots("blink"), gold = 99_999)
        see(slots("blink"), gold = 99_999, after = 8)
        see(emptyMap(), gold = 99_999, after = 8)
        assertThat(purchases.undone).isEmpty()
    }
}
