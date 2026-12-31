package n7.ad2.companion.internal

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentTransaction
import androidx.test.core.app.ApplicationProvider
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import n7.ad2.android.DependenciesMap
import n7.ad2.android.HasDependencies
import n7.ad2.android.MainFragmentNavigator
import n7.ad2.companion.api.CompanionDependencies
import n7.ad2.companion.engine.ResourceCatalog
import n7.ad2.navigator.Navigator
import n7.ad2.navigator.api.HeroesApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The page that helps to pick a hero is another fragment: the match has to go on under it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h891dp", application = CompanionFragmentTest.App::class)
class CompanionFragmentTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val settings = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("companion", Context.MODE_PRIVATE)
        .also { it.edit().putString("token", "key").putBoolean("is_connected_before", true).putString("sent_address", "127.0.0.1:$PORT").commit() }
    private val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    private val activity = controller.get()

    /** The port is let go. */
    @After
    fun close() {
        controller.pause().stop().destroy()
        settings.edit().clear().commit()
    }

    @Test
    fun `the phone hears the match while the help with the pick is open`() {
        compose.runOnUiThread { activity.setMainFragment(CompanionFragment()) }
        waitFor { send("HERO_SELECTION", hero = "") == 200 }
        waitFor { compose.onAllNodesWithText(DRAFT).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithText(DRAFT).performClick()
        compose.waitForIdle()
        assertEquals("the draft", activity.supportFragmentManager.fragments.last().tag())
        assertEquals("Dota is answered under the page", 200, send("STRATEGY_TIME", hero = LEGION))

        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitFor { compose.onAllNodesWithContentDescription("Legion Commander").fetchSemanticsNodes().isNotEmpty() }
    }

    /** The numbers are in the assets of another module and are found by the names of the heroes. */
    @Test
    fun `the enemy who is the strongest against the hero is named before the match`() {
        val weak = activity.assets.open("matchups.json").bufferedReader().readText().substringAfter("\"Legion Commander\":").substringAfter("\"weak\":[")
        val worst = weak.substringAfter("\"hero\":\"").substringBefore('"')
        val catalog = ResourceCatalog()
        val heroes = (1..200).mapNotNull(catalog::hero)
        val dangerous = heroes.single { it.name == worst }.valve
        val others = heroes.map { it.valve }.filter { it != dangerous && it != LEGION }.take(8)
        // the heroes of both teams stand on the same five places, the team of the player is the first
        val marks = (listOf(LEGION) + others + dangerous).mapIndexed { i, unit -> """"o$i":{"image":"minimap_plaincircle","unitname":"$unit","xpos":${i % 5 * 100 + 100},"ypos":100}""" }

        compose.runOnUiThread { activity.setMainFragment(CompanionFragment()) }
        waitFor { send("STRATEGY_TIME", hero = LEGION, minimap = marks.joinToString()) == 200 }
        waitFor { compose.onAllNodesWithText("Dangerous to you: $worst").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun Fragment.tag() = arguments?.getString("name")

    private fun waitFor(condition: () -> Boolean) = compose.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    /** What Dota does. @return the answer of the phone, 0 when there is none */
    private fun send(state: String, hero: String, minimap: String = ""): Int = try {
        val connection = URL("http://127.0.0.1:$PORT/").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        val map = """{"name":"start","matchid":"77","game_time":10,"clock_time":-60,"game_state":"DOTA_GAMERULES_STATE_$state","win_team":"none"}"""
        val player = """{"accountid":"1","activity":"playing","team_name":"radiant"}"""
        connection.outputStream.use { it.write("""{"auth":{"token":"key"},"map":$map,"player":$player,"hero":{"name":"$hero"},"minimap":{$minimap}}""".encodeToByteArray()) }
        connection.responseCode
    } catch (_: IOException) {
        0
    }

    class MainActivity : FragmentActivity(), MainFragmentNavigator {
        override fun setMainFragment(fragment: Fragment, body: FragmentTransaction.() -> Unit) {
            supportFragmentManager.beginTransaction().apply(body).replace(android.R.id.content, fragment).commit()
        }
    }

    class App : Application(), HasDependencies {
        override var dependenciesMap: DependenciesMap = mapOf(
            CompanionDependencies::class.java to object : CompanionDependencies {
                override val navigator = object : Navigator by Navigator.empty() {
                    override val heroesApi = object : HeroesApi {
                        override fun getFragment() = error("nobody needs it")
                        override fun getDraftFragment() = Fragment().apply { arguments = Bundle().apply { putString("name", "the draft") } }
                    }
                }
            },
        )
    }
}

private const val LEGION = "npc_dota_hero_legion_commander"
private const val DRAFT = "Pick against the enemies"

/** Not the one Dota uses: the computer of the developer may be busy with it. */
private const val PORT = 38_417
