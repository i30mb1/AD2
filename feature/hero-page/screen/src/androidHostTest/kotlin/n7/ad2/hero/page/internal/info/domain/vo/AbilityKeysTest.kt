package n7.ad2.hero.page.internal.info.domain.vo

import n7.ad2.heroes.domain.model.Ability
import n7.ad2.heroes.domain.model.AbilityKind
import n7.ad2.heroes.domain.model.TalentLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilityKeysTest {

    private fun ability(name: String, kind: AbilityKind = AbilityKind.BASIC) = Ability(name = name, kind = kind)

    @Test
    fun `the usual layout gets Q W E for basic abilities and R for the ultimate`() {
        val abilities = listOf(
            ability("Blade Fury"),
            ability("Healing Ward"),
            ability("Blade Dance"),
            ability("Swiftslash", AbilityKind.SCEPTER),
            ability("Bladeform", AbilityKind.INNATE),
            ability("Omnislash", AbilityKind.ULTIMATE),
        )
        assertEquals(
            mapOf("Blade Fury" to "Q", "Healing Ward" to "W", "Blade Dance" to "E", "Omnislash" to "R"),
            abilities.hotkeys(),
        )
    }

    @Test
    fun `heroes with more slots get no keys, theirs depend on the slot`() {
        val darkWillow = listOf(
            ability("Bramble Maze"),
            ability("Shadow Realm"),
            ability("Cursed Crown"),
            ability("Bedlam", AbilityKind.ULTIMATE),
            ability("Terrorize", AbilityKind.ULTIMATE),
        )
        assertEquals(emptyMap<String, String>(), darkWillow.hotkeys())
    }

    @Test
    fun `talents of an ability are the ones naming it, lowest level first`() {
        val talents = listOf(
            TalentLevel(25, left = "40% Blade Dance lifesteal", right = "+1s Omnislash duration"),
            TalentLevel(20, left = "+120 Blade Fury DPS", right = "+15% Blade Dance crit"),
            TalentLevel(10, left = "-1s Bladeform interval", right = "-12s Healing Ward cooldown"),
        )
        assertEquals(
            listOf(VOAbilityTalent(20, "+15% Blade Dance crit"), VOAbilityTalent(25, "40% Blade Dance lifesteal")),
            talents.about(ability("Blade Dance")),
        )
    }

    private fun isAbout(name: String, talent: String) = listOf(TalentLevel(10, left = talent, right = "")).about(ability(name)).isNotEmpty()

    @Test
    fun `an ability is found in a talent that writes its name in another way`() {
        assertTrue(isAbout("Spear of Mars", "+100 Spear Of Mars Damage"))
        assertTrue(isAbout("Scream Of Pain", "+100 к урону от Scream of Pain"))
        assertTrue(isAbout("Walrus PUNCH!", "+75% Walrus Punch Crit"))
        assertTrue(isAbout("E.M.P.", "+100 E.M.P. Damage"))
    }

    @Test
    fun `an ability is found by another form of its name`() {
        assertTrue(isAbout("Chaos Meteor", "+2 Chaos Meteors"))
        assertTrue(isAbout("Tether", "Attack Tethered Ally's Target (50% damage)"))
        assertTrue(isAbout("Shadow Strike", "+35 Attack Speed against Shadow Striked units"))
        assertTrue(isAbout("Magnetize", "Earth Spirit Magnetizes himself"))
    }

    @Test
    fun `a name inside another word is not the ability`() {
        assertFalse(isAbout("Enchant", "+5 Armor for Enchantress and her units"))
        assertFalse(isAbout("Hex", "+10 Vhex Damage"))
    }
}
