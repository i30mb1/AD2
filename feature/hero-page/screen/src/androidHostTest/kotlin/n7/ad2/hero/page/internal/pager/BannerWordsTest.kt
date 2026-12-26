package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.internal.cutTexts
import n7.ad2.hero.page.internal.text
import n7.ad2.hero.page.internal.texts
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.HeroAttributes
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.HeroRole
import n7.ad2.heroes.domain.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The banner has place for the name and all the facts of a hero, with the text made larger in the settings too. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BannerWordsTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val keeper = HeroDescription(
        name = "Keeper of the Light",
        primaryAttribute = HeroAttribute.INTELLIGENCE,
        attackType = AttackType.RANGED,
        roles = listOf(HeroRole(Role.DURABLE, 3), HeroRole(Role.INITIATOR, 2)),
        attributes = HeroAttributes(strength = 23.0, strengthGain = 3.7, agility = 18.0, agilityGain = 1.7, intelligence = 21.0, intelligenceGain = 2.1),
    )

    private var collapse by mutableFloatStateOf(0f)

    private fun show(collapse: Float, trailing: (@Composable () -> Unit)? = null) {
        this.collapse = collapse
        compose.setContent { AppTheme(isDarkTheme = true) { HeroBanner(keeper.name, artUrl = "", description = keeper, collapse = { this.collapse }, onBack = {}, trailing = trailing) } }
    }

    private fun assertWhole() {
        show(collapse = 0f)
        assertEquals(emptyList<String>(), compose.cutTexts())
        val last = compose.text("+2.1").bounds
        val density = compose.activity.resources.displayMetrics
        assertTrue("$last is out of the banner", last.bottom <= BANNER_HEIGHT.value * density.density && last.right <= density.widthPixels)
    }

    @Test
    @Config(qualifiers = "ru-w390dp-h763dp-xhdpi")
    fun `a phone shows the whole name and the facts`() = assertWhole()

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xhdpi", fontScale = 1.35f)
    fun `a narrow phone with a large font shows them too`() = assertWhole()

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xhdpi", fontScale = 2f)
    fun `the largest font does not push the attributes out of the banner`() = assertWhole()

    @Test
    @Config(qualifiers = "ru-w810dp-h1080dp", fontScale = 1.3f)
    fun `an iPad shows them too`() = assertWhole()

    private fun assertFoldedNameIsWhole() {
        show(collapse = 1f, trailing = { LocaleToggle("ru", onLanguage = {}) })
        assertFalse(compose.texts().filter { it.text == keeper.name }.minBy { it.bounds.top }.isCut)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xhdpi", fontScale = 1.35f)
    fun `the folded banner shows the whole name beside the languages`() = assertFoldedNameIsWhole()

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xhdpi", fontScale = 2f)
    fun `with the largest font too`() = assertFoldedNameIsWhole()

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xhdpi", fontScale = 1.35f)
    fun `the words fade out without shrinking while the banner folds`() {
        show(collapse = 0f)
        val open = compose.texts().map { it.bounds.size }
        collapse = .45f
        compose.waitForIdle()
        assertEquals(open, compose.texts().map { it.bounds.size })
    }
}
