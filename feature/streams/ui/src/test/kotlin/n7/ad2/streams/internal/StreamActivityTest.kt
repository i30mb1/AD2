package n7.ad2.streams.internal

import android.app.Application
import android.content.Context
import android.os.LocaleList
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CopyOnWriteArrayList
import n7.ad2.android.DependenciesMap
import n7.ad2.android.HasDependencies
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.streams.api.StreamsDependencies
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Without the internet: every request is answered with nothing. */
internal class TwitchlessApp : Application(), HasDependencies {

    /** The logins whose video was asked for. */
    val videos = CopyOnWriteArrayList<String>()

    override var dependenciesMap: DependenciesMap = mapOf(
        StreamsDependencies::class.java to object : StreamsDependencies {
            override val application get() = this@TwitchlessApp
            override val dispatchersProvider = DispatchersProvider()
            override val okHttpClient = OkHttpClient.Builder().addInterceptor { chain ->
                val question = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
                if (question.isNotEmpty()) videos += question.substringAfter("\"login\":\"").substringBefore('"')
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body("{}".toResponseBody()).build()
            }.build()
        },
    )
}

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TwitchlessApp::class, qualifiers = "w800dp-h360dp-land")
internal class StreamActivityTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as TwitchlessApp

    /** Opens [first] and then [second] while the page is still there, as from under picture in picture. */
    private fun open(first: String, second: String) {
        // the flying chat never lets the clock of the test rest
        app.getSharedPreferences("streams", Context.MODE_PRIVATE).edit().putString("chat_mode", "OFF").commit()
        ActivityScenario.launch<StreamActivity>(StreamActivity.newInstance(app as Context, first)).use { page ->
            compose.waitUntil(WAIT) { app.videos.size == 1 }
            page.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, StreamActivity.newInstance(app as Context, second)) }
            compose.waitUntil(WAIT) { app.videos.size == 2 }
            compose.waitForIdle()
        }
        assertEquals(listOf(first, second), app.videos)
    }

    @Test
    fun `another stream takes the place of the open one`() = open("dota2ti", "other")

    /** The page may have waited until the address of its video is too old. */
    @Test
    fun `the same stream that is opened again is loaded again`() = open("dota2ti", "dota2ti")

    /** The system chooses Russian for the app and leaves the list of the phone as it was, the texts of the page look at that list. */
    @Test
    @Config(qualifiers = "ru-w800dp-h360dp-land")
    fun `a phone in Ukrainian and Russian has the page in Russian`() {
        app.getSharedPreferences("streams", Context.MODE_PRIVATE).edit().putString("chat_mode", "OFF").commit()
        val before = LocaleList.getDefault()
        try {
            LocaleList.setDefault(LocaleList.forLanguageTags("uk-UA,ru-RU"))
            ActivityScenario.launch<StreamActivity>(StreamActivity.newInstance(app as Context, "dota2ti")).use { page ->
                page.onActivity { activity ->
                    assertEquals("ru", LocaleList.getDefault()[0].language)
                    LocaleList.setDefault(LocaleList.forLanguageTags("uk-UA,ru-RU"))
                    activity.onConfigurationChanged(activity.resources.configuration)
                    assertEquals("ru", LocaleList.getDefault()[0].language)
                }
            }
        } finally {
            LocaleList.setDefault(before)
        }
    }

    private companion object {
        const val WAIT = 10_000L
    }
}
