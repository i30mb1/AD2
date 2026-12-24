package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.engine.PlateBuilder.SecretShop
import org.junit.Test

class PlateBuilderTest {

    private val builder = PlateBuilder(FakeCatalog)

    private fun plate(goal: String, gold: Int, vararg owned: String, shop: SecretShop = SecretShop.FAR, shown: Plate.Goal? = null) =
        builder.build(FakeCatalog.get(goal), bag(*owned), gold, shop, shown)

    private val Plate.Goal.short get() = Triple(buy?.valve, next, missingGold)

    @Test
    fun `the cheapest part when nothing can be bought`() {
        val plate = plate("black_king_bar", 640)

        assertThat(plate.short).isEqualTo(Triple("ogre_axe", 0, 360))
        assertThat(plate.progress).isWithin(.001f).of(.64f)
        assertThat(plate.isReady).isFalse()
        assertThat(plate.parts).containsExactly(
            Part(FakeCatalog.get("ogre_axe"), 1000, false),
            Part(FakeCatalog.get("mithril_hammer"), 1600, false),
            Part(null, 1450, false),
        ).inOrder()
    }

    @Test
    fun `the dearest part the gold is enough for`() {
        val plate = plate("black_king_bar", 1500)

        assertThat(plate.short).isEqualTo(Triple(null, 2, 0))
        assertThat(plate.isReady).isTrue()
        assertThat(plate.progress).isEqualTo(1f)
    }

    @Test
    fun `the whole item when the gold is enough for all that is left`() {
        assertThat(plate("black_king_bar", 2450, "mithril_hammer").short).isEqualTo(Triple("black_king_bar", 0, 0))
        assertThat(plate("black_king_bar", 2449, "mithril_hammer").short).isEqualTo(Triple(null, 2, 0))
    }

    @Test
    fun `the last part is the whole item`() {
        assertThat(plate("black_king_bar", 1450, "mithril_hammer", "ogre_axe").short).isEqualTo(Triple("black_king_bar", 2, 0))
    }

    @Test
    fun `a bought recipe is ticked`() {
        assertThat(plate("black_king_bar", 0, "recipe_black_king_bar").parts.map(Part::isOwned)).containsExactly(false, false, true).inOrder()
    }

    @Test
    fun `one hammer closes one of two places`() {
        assertThat(plate("desolator", 0, "mithril_hammer").parts.map(Part::isOwned)).containsExactly(true, false, false).inOrder()
        assertThat(plate("desolator", 1600, "mithril_hammer").short).isEqualTo(Triple("mithril_hammer", 1, 0))
    }

    @Test
    fun `an item without parts is its own part`() {
        val plate = plate("blink", 2000)

        assertThat(plate.parts).containsExactly(Part(FakeCatalog.get("blink"), 2250, false))
        assertThat(plate.short).isEqualTo(Triple("blink", 0, 250))
    }

    @Test
    fun `a part of parts - the number is about the small part, the chain has the whole one`() {
        val plate = plate("assault", 100)

        assertThat(plate.short).isEqualTo(Triple("circlet", 0, 55))
        assertThat(plate.parts.map(Part::cost)).containsExactly(425, 1400, 2000, 1300).inOrder()
        assertThat(plate("assault", 100, "circlet").short).isEqualTo(Triple("buckler", 0, 170))
        assertThat(plate("assault", 270, "circlet").short).isEqualTo(Triple("buckler", 0, 0))
    }

    @Test
    fun `progress counts only what is still to pay`() {
        val plate = plate("assault", 135, "circlet")

        assertThat(plate.missingGold).isEqualTo(135)
        assertThat(plate.progress).isWithin(.001f).of(.5f)
    }

    @Test
    fun `the shown part stays until something dearer can be bought`() {
        val hammer = plate("black_king_bar", 1600)
        assertThat(hammer.buy?.valve).isEqualTo("mithril_hammer")

        val spent = plate("black_king_bar", 1500, shown = hammer)
        assertThat(spent.short).isEqualTo(Triple("mithril_hammer", 1, 100))
        assertThat(spent.isReady).isFalse()

        val axe = plate("black_king_bar", 900)
        assertThat(plate("black_king_bar", 1450, shown = axe).short).isEqualTo(Triple(null, 2, 0))
        assertThat(plate("black_king_bar", 1000, "mithril_hammer", shown = hammer).short).isEqualTo(Triple("ogre_axe", 0, 0))
    }

    @Test
    fun `a part of another goal is not kept`() {
        val hammer = plate("desolator", 1600)

        assertThat(plate("black_king_bar", 100, shown = hammer).short).isEqualTo(Triple("ogre_axe", 0, 900))
    }

    @Test
    fun `in the field the secret part is named and is not golden`() {
        val plate = plate("assault", 1500, "buckler")

        assertThat(plate.short).isEqualTo(Triple("platemail", 1, 0))
        assertThat(plate.isSecretShop).isTrue()
        assertThat(plate.isReady).isFalse()
    }

    @Test
    fun `at the secret shop it is golden`() {
        val plate = plate("assault", 1500, "buckler", shop = SecretShop.HERE)

        assertThat(plate.short).isEqualTo(Triple("platemail", 1, 0))
        assertThat(plate.isSecretShop).isFalse()
        assertThat(plate.isReady).isTrue()
    }

    @Test
    fun `dead or at the fountain the ordinary shop goes first`() {
        val plate = plate("assault", 9000, "buckler", shop = SecretShop.LAST)
        assertThat(plate.short).isEqualTo(Triple(null, 3, 0))
        assertThat(plate.isReady).isTrue()

        val onlySecret = plate("assault", 1400, "buckler", "recipe_assault", "hyperstone", shop = SecretShop.LAST)
        assertThat(onlySecret.short).isEqualTo(Triple("assault", 1, 0))
        assertThat(onlySecret.isSecretShop).isTrue()
        assertThat(onlySecret.isReady).isFalse()
    }

    @Test
    fun `a part nobody knows the price of - only the whole item`() {
        val plate = plate("odd_thing", 1000)

        assertThat(plate.short).isEqualTo(Triple("odd_thing", 0, 2000))
        assertThat(plate.parts).hasSize(1)
    }

    @Test
    fun `everything is bought and waits for the courier - nothing to buy, so not golden`() {
        val plate = plate("blade_mail", 3000, "broadsword", "splintmail", "recipe_blade_mail")

        assertThat(plate.parts.all(Part::isOwned)).isTrue()
        assertThat(plate.missingGold).isEqualTo(0)
        assertThat(plate.isReady).isFalse()
    }

    @Test
    fun `everything is bought while the gold goes to the buyback - still nothing to buy`() {
        val plate = plate("blade_mail", -1500, "broadsword", "splintmail", "recipe_blade_mail")

        assertThat(plate.missingGold).isEqualTo(0)
        assertThat(plate.isReady).isFalse()
    }

    @Test
    fun `every real item is bought whole for exactly its price`() {
        val catalog = ResourceCatalog()
        val wrong = catalog.goals.filter { goal ->
            fun buy(gold: Int) = PlateBuilder(catalog).build(goal, emptyMap(), gold, SecretShop.HERE, shown = null)
            buy(goal.cost).run { buy != goal || !isReady } || buy(goal.cost - 1).run { buy == goal && isReady } || buy(0).run { missingGold !in 1..goal.cost || isReady }
        }

        assertThat(wrong.map(Item::valve)).isEmpty()
    }
}
