package n7.ad2.feature.heroes.ui.internal

import android.app.Application
import android.os.Bundle
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import n7.ad2.Resources
import n7.ad2.android.DependenciesMap
import n7.ad2.android.HasDependencies
import n7.ad2.android.MainFragmentNavigator
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.feature.heroes.ui.api.HeroesDependencies
import n7.ad2.feature.heroes.ui.api.HeroesProvider
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.domain.model.Counterpicks
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.usecase.GetCounterpicksUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.heroes.domain.usecase.UpdateStateViewedForHeroUseCase
import n7.ad2.navigator.Navigator
import n7.ad2.navigator.api.HeroPageApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The way to the draft and back as the player goes it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp", application = DraftFragmentTest.App::class)
class DraftFragmentTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun back() {
        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `the enemies wait while the player looks at an advised hero and at the list`() {
        compose.runOnUiThread { activity.setMainFragment(HeroesFragment()) }
        compose.onNodeWithText("Pick a hero against the enemies").performClick()
        compose.onAllNodesWithContentDescription("Add an enemy").onFirst().performClick()
        compose.onNodeWithText("Axe").performClick()

        compose.onNodeWithText("Strong against Axe").performClick()
        compose.waitForIdle()
        assertEquals("Lion", activity.supportFragmentManager.fragments.last().arguments?.getString("hero"))

        back()
        compose.onNodeWithText("Strong against Axe").assertExists()
        back()
        compose.onNode(hasSetTextAction()).assertExists()

        compose.onNodeWithText("Pick a hero against the enemies").performClick()
        compose.onNodeWithContentDescription("Axe").assertExists()
        compose.onNodeWithText("Clear all").performClick()
        compose.onAllNodesWithContentDescription("Add an enemy").assertCountEquals(5)
    }

    class MainActivity : FragmentActivity(), MainFragmentNavigator {
        override fun setMainFragment(fragment: Fragment, body: FragmentTransaction.() -> Unit) {
            supportFragmentManager.beginTransaction().apply(body).replace(android.R.id.content, fragment).commit()
        }
    }

    class App : Application(), HasDependencies {
        override var dependenciesMap: DependenciesMap = mapOf(HeroesDependencies::class.java to Dependencies(this))
    }

    private class Dependencies(override val application: Application) : HeroesDependencies {
        override val res: Resources get() = error("nobody needs it")
        override val logger = Logger()
        override val dispatchersProvider = object : DispatchersProvider() {
            override val IO: CoroutineDispatcher = Dispatchers.Unconfined
        }
        override val navigator = object : Navigator by Navigator.empty() {
            override val heroesApi = HeroesProvider()
            override val heroPageApi = object : HeroPageApi {
                override fun getPagerFragment(heroName: String) = Fragment().apply { arguments = Bundle().apply { putString("hero", heroName) } }
            }
        }
        override val getHeroesUseCase = object : GetHeroesUseCase {
            override fun invoke() = flowOf(listOf(Hero("Axe", "", false, "strength"), Hero("Lion", "", false, "intelligence")))
        }
        override val getCounterpicksUseCase = object : GetCounterpicksUseCase {
            override suspend fun invoke(enemies: List<String>) = Counterpicks("2026-12-31", listOf(Counterpick("Lion", "", emptySet(), strong = enemies, weak = emptyList())))
        }
        override val updateStateViewedForHeroUseCase = object : UpdateStateViewedForHeroUseCase {
            override suspend fun invoke(name: String) = Unit
        }
    }
}
