package n7.ad2.heroes.ui.internal

import n7.ad2.feature.heroes.ui.internal.HeroGroup
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.feature.heroes.ui.internal.heroGroups
import n7.ad2.feature.heroes.ui.internal.shownGroups
import n7.ad2.heroes.domain.model.HeroAttribute
import org.junit.Assert.assertEquals
import org.junit.Test

/** The chips over the hero grid leave one attribute on the screen and say how many heroes each has. */
class HeroGroupsTest {

    private fun hero(name: String) = VOHero.Body(name, "", false)

    private val heroes = listOf(
        VOHero.Header(HeroAttribute.STRENGTH), hero("Axe"), hero("Pudge"),
        VOHero.Header(HeroAttribute.AGILITY), hero("Kez"),
    )

    @Test
    fun `heroes are grouped by the attribute they stand under`() {
        val groups = heroGroups(heroes)

        assertEquals(listOf(HeroAttribute.STRENGTH, HeroAttribute.AGILITY), groups.map { it.attribute })
        assertEquals(listOf(2, 1), groups.map { it.heroes.size })
    }

    @Test
    fun `a picked attribute leaves only its heroes`() {
        val shown = shownGroups(heroGroups(heroes), picked = HeroAttribute.AGILITY)

        assertEquals(listOf("Kez"), shown.single().heroes.map { it.name })
    }

    @Test
    fun `nothing picked shows every attribute`() {
        assertEquals(2, shownGroups(heroGroups(heroes), picked = null).size)
    }

    @Test
    fun `when the search left nothing of the picked attribute every found hero is shown`() {
        val found = heroGroups(listOf(VOHero.Header(HeroAttribute.STRENGTH), hero("Axe")))

        assertEquals(listOf(HeroGroup(HeroAttribute.STRENGTH, listOf(hero("Axe")))), shownGroups(found, picked = HeroAttribute.AGILITY))
    }
}
