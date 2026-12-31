package n7.ad2.hero.page.internal.pager

import android.app.AppOpsManager
import android.app.Application
import android.os.Looper
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.getSystemService
import androidx.core.os.bundleOf
import androidx.fragment.app.testing.FragmentScenario
import androidx.fragment.app.testing.launchFragmentInContainer
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import n7.ad2.AppInformation
import n7.ad2.AppLocale
import n7.ad2.Resources
import n7.ad2.android.DependenciesMap
import n7.ad2.android.HasDependencies
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.hero.page.api.HeroPageDependencies
import n7.ad2.heroes.domain.model.Guide
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.Matchups
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.navigator.Navigator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** The replies are a tab of the page and no fragment of their own: what only Android can do has to work from here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp", application = HeroPageFragmentTest.App::class)
class HeroPageFragmentTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<App>()

    @Before
    fun setUp() {
        File(app.getExternalFilesDir("Ringtones/Axe"), "axe_1.mp3").writeText("sound")
    }

    private fun letWriteSettings(mode: Int) =
        shadowOf(app.getSystemService<AppOpsManager>()!!).setMode(AppOpsManager.OPSTR_WRITE_SETTINGS, Process.myUid(), app.packageName, mode)

    private fun openSheet(): FragmentScenario<HeroPageFragment> {
        val page = launchFragmentInContainer<HeroPageFragment>(bundleOf("HERO_NAME" to "Axe"))
        compose.onNode(isSelectable() and hasText("Sounds")).performClick()
        compose.onNodeWithContentDescription("Download or set as ringtone").performClick()
        return page
    }

    @Test
    fun `a line saved by the version before is still saved`() {
        openSheet()

        compose.onNodeWithText("Downloaded").assertExists()
    }

    @Test
    fun `the first time the system is asked to let the app change the sounds, back in the app the line is set by itself`() {
        letWriteSettings(AppOpsManager.MODE_ERRORED)
        val page = openSheet()

        compose.onNodeWithText("Notification").performClick()

        assertEquals("Allow AD2 to modify system settings and come back", ShadowToast.getTextOfLatestToast())
        assertEquals(Settings.ACTION_MANAGE_WRITE_SETTINGS, shadowOf(app).nextStartedActivity.action)

        letWriteSettings(AppOpsManager.MODE_ALLOWED)
        page.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)

        // the file is copied on a real thread
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            ShadowToast.shownToastCount() == 2
        }
        assertEquals("Response is now your notification sound", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a player who did not let it is not asked again until the next tap`() {
        letWriteSettings(AppOpsManager.MODE_ERRORED)
        val page = openSheet()
        compose.onNodeWithText("Call").performClick()
        shadowOf(app).nextStartedActivity
        ShadowToast.reset()

        page.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()

        assertNull(shadowOf(app).nextStartedActivity)
        assertNull(ShadowToast.getTextOfLatestToast())
    }

    class App : Application(), HasDependencies {
        override var dependenciesMap: DependenciesMap = mapOf(HeroPageDependencies::class.java to Dependencies(this))
    }

    private class Dependencies(override val application: Application) : HeroPageDependencies {
        override val logger = Logger()
        override val dispatchersProvider = object : DispatchersProvider() {
            override val IO: CoroutineDispatcher = Dispatchers.Unconfined
        }
        override val appInformation = object : AppInformation {
            override val isDebug = true
            override val appLocale = AppLocale.English
            override val appVersion = "1"
            override val isNightMode = true
        }
        override val resources = object : Resources {
            override fun getString(resourceID: Int): String = ""
            override fun getString(resourceID: Int, formatArgs: Any): String = ""
            override fun getAssets(path: String): InputStream =
                """[{"category": "Moving", "responses": [{"audio_url": "https://wiki/axe_1.mp3/revision/latest?cb=1", "title": "Axe is ready"}]}]""".byteInputStream()

            override fun getExternalFilesDir(path: String): File? = null
            override fun getFilesDir(): File? = null
            override fun getConfiguration(): Any? = null
        }
        override val getHeroDescriptionUseCase = object : GetHeroDescriptionUseCase {
            override fun invoke(name: String) = flowOf(HeroDescription(name = "Axe"))
        }
        override val getGuideForHeroUseCase = object : GetGuideForHeroUseCase {
            override fun invoke(name: String) = flowOf(emptyList<Guide>())
        }
        override val getMatchupsUseCase = object : GetMatchupsUseCase {
            override suspend fun invoke(heroName: String): Matchups? = null
        }
        override val getLatestPatchUseCase = object : GetLatestPatchUseCase {
            override fun invoke() = emptyFlow<Patch>()
        }
        override val navigator = Navigator.empty()
    }
}
