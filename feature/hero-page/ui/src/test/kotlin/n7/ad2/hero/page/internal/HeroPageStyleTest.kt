package n7.ad2.hero.page.internal

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import n7.ad2.AppLocale
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.internal.info.components.AbilityPanel
import n7.ad2.hero.page.internal.pager.HeroPageTabs
import n7.ad2.hero.page.internal.pager.LocaleToggle
import n7.ad2.heroes.domain.model.Ability
import n7.ad2.heroes.domain.model.AbilityParam
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the hero page says with color alone has to be there for a screen reader, and nothing of an ability is hidden in another tab. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class HeroPageStyleTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the open tab of the hero page is the selected one`() {
        compose.setContent { AppTheme(isDarkTheme = true) { HeroPageTabs(listOf("Info", "Responses", "Guides"), selected = 1, onSelect = {}) } }

        compose.onNodeWithText("Responses").assertIsSelected()
        compose.onNodeWithText("Info").assertIsNotSelected()
    }

    @Test
    fun `the language the responses are in is the selected one`() {
        compose.setContent { AppTheme(isDarkTheme = true) { LocaleToggle(AppLocale.English, onLocaleChange = {}) } }

        compose.onNodeWithText("EN").assertIsSelected()
        compose.onNodeWithText("RU").assertIsNotSelected()
    }

    @Test
    fun `an ability shows what the shard gives it, without a trip to the Aghanim tab`() {
        val ability = Ability(
            name = "Healing Ward",
            shard = "Increases ward heal and health.",
            params = listOf(AbilityParam("MAX HEALTH AS HEAL", "2%/3%/4%/5%", shard = "1.5%")),
        )
        compose.setContent { AppTheme(isDarkTheme = true) { AbilityPanel(ability, talents = emptyList(), changes = emptyList()) } }

        compose.onNodeWithText("Increases ward heal and health.").assertExists()
    }

    @Test
    fun `a number a talent changes shows the bonus next to it`() {
        val ability = Ability(name = "Blade Fury", params = listOf(AbilityParam("DAMAGE PER SECOND", "85/115/145/175", talent = "+120")))
        compose.setContent { AppTheme(isDarkTheme = true) { AbilityPanel(ability, talents = emptyList(), changes = emptyList()) } }

        compose.onNodeWithText("+120").assertExists()
    }
}
