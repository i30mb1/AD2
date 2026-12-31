package n7.ad2.companion.internal

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import n7.ad2.companion.api.BadAnswer
import n7.ad2.companion.internal.data.CompanionStore
import n7.ad2.companion.internal.data.OpenDota
import n7.ad2.companion.internal.data.PreferencesSettings
import n7.ad2.companion.internal.data.ProfileStore
import n7.ad2.companion.internal.data.accountNumber
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** What is asked of OpenDota, when and what is left on the phone. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
internal class MyProfileTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule val folder = TemporaryFolder()

    private val preferences = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("companion", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = CompanionStore(PreferencesSettings(preferences))
    private val file get() = folder.root.resolve("profile.json")
    private val asked = mutableListOf<String>()
    private var time = 1_800_000_000_000
    private var wins = 12
    private var answer: suspend (url: String) -> String = ::real

    private fun real(url: String) = when (url.substringAfter("/players/").substringAfter('/', "")) {
        "" -> """{"profile":{"account_id":$ID},"rank_tier":53,"leaderboard_rank":null}"""
        "wl" -> """{"win":$wins,"lose":8}"""
        "heroes" -> """[{"hero_id":2,"games":20,"win":12}]"""
        else -> """[{"match_id":1,"player_slot":0,"radiant_win":true,"duration":2400,"hero_id":2,"start_time":1799990000,"kills":1,"deaths":2,"assists":3}]"""
    }

    private fun profile() = MyProfile(
        store,
        ProfileStore(folder.root.toOkioPath() / "profile.json"),
        OpenDota { url ->
            asked += url
            answer(url)
        },
        now = { time },
        io = dispatcher,
    )

    private val MyProfile.agreed get() = state.value as ProfileState.Agreed

    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

    @Test
    fun `nothing is asked before the player agrees`() = test {
        store.owner = ID
        val profile = profile()
        assertThat(profile.state.value).isEqualTo(ProfileState.Asked(ID))
        profile.refresh()
        assertThat(asked).isEmpty()
    }

    @Test
    fun `only a number of Dota is taken for one`() {
        assertThat(accountNumber(" 302214028 ")).isEqualTo("302214028")
        listOf(null, "", "0", "me", "12a", "-5", "76561198262479756").forEach { assertThat(accountNumber(it)).isNull() }
        store.owner = "me"
        assertThat(profile().state.value).isEqualTo(ProfileState.Asked(null))
    }

    @Test
    fun `after the agreement the statistics are loaded and stay on the phone, the number is not among them`() = test {
        val profile = profile()
        profile.agree(ID)
        assertThat(asked).isEmpty()
        profile.refresh()
        assertThat(asked.map { it.substringAfter("/players/") }).containsExactly(ID, "$ID/wl", "$ID/matches?limit=20", "$ID/heroes")
        assertThat(profile.agreed.profile?.wins).isEqualTo(12)
        assertThat(profile.agreed.isLoading).isFalse()
        assertThat(file.readText()).doesNotContain(ID)

        asked.clear()
        val next = profile()
        assertThat(next.agreed.number).isEqualTo(ID)
        assertThat(next.agreed.profile).isEqualTo(profile.agreed.profile)
        assertThat(asked).isEmpty()
    }

    @Test
    fun `it is asked again only in 15 minutes, a restart of the app changes nothing`() = test {
        profile().run {
            agree(ID)
            refresh()
        }
        asked.clear()
        wins = 13
        time += 15 * 60_000 - 1
        val profile = profile()
        profile.refresh()
        assertThat(asked).isEmpty()
        time += 1
        profile.refresh()
        assertThat(asked).hasSize(4)
        assertThat(profile.agreed.profile?.wins).isEqualTo(13)
    }

    @Test
    fun `without the internet the last answer stays and may be asked again at once`() = test {
        val profile = profile()
        profile.agree(ID)
        profile.refresh()
        time += 60 * 60_000
        answer = { throw IOException("no way to the host") }
        profile.refresh()
        assertThat(profile.agreed.problem).isEqualTo(ProfileState.Problem.NO_INTERNET)
        assertThat(profile.agreed.profile?.wins).isEqualTo(12)

        val gate = CompletableDeferred<Unit>()
        answer = { url ->
            gate.await()
            real(url)
        }
        wins = 13
        launch { profile.refresh() }
        runCurrent()
        // the player sees that the button has worked
        assertThat(profile.agreed.problem).isNull()
        gate.complete(Unit)
        runCurrent()
        assertThat(profile.agreed.problem).isNull()
        assertThat(profile.agreed.profile?.wins).isEqualTo(13)
    }

    @Test
    fun `when OpenDota asks to wait it is left alone for 15 minutes`() = test {
        answer = { throw BadAnswer(429) }
        val profile = profile()
        profile.agree(ID)
        profile.refresh()
        assertThat(profile.agreed.problem).isEqualTo(ProfileState.Problem.BUSY)
        // one refusal is enough
        assertThat(asked).hasSize(1)

        answer = ::real
        profile.refresh()
        assertThat(asked).hasSize(1)
        // and the one who comes back a minute later is told why there is nothing
        val next = profile()
        next.refresh()
        assertThat(asked).hasSize(1)
        assertThat(next.agreed.problem).isEqualTo(ProfileState.Problem.BUSY)

        time += 15 * 60_000
        next.refresh()
        assertThat(next.agreed.profile?.wins).isEqualTo(12)
        assertThat(next.agreed.problem).isNull()
    }

    @Test
    fun `a broken answer is told about, an unknown player has just no matches`() = test {
        answer = { "" }
        val profile = profile()
        profile.agree(ID)
        profile.refresh()
        assertThat(profile.agreed.problem).isEqualTo(ProfileState.Problem.SILENT)

        time += 15 * 60_000
        answer = { throw BadAnswer(404) }
        profile.refresh()
        assertThat(profile.agreed.problem).isNull()
        assertThat(profile.agreed.profile?.games).isEqualTo(0)
    }

    @Test
    fun `the agreement is taken back - nothing is left and nothing is asked`() = test {
        store.owner = ID
        val profile = profile()
        profile.agree(ID)
        profile.refresh()
        assertThat(file.exists()).isTrue()
        asked.clear()

        profile.forget()
        assertThat(profile.state.value).isEqualTo(ProfileState.Asked(ID))
        assertThat(file.exists()).isFalse()
        assertThat(preferences.all.keys).containsExactly("owner")
        time += 60 * 60_000
        profile.refresh()
        assertThat(asked).isEmpty()
        assertThat(profile().state.value).isEqualTo(ProfileState.Asked(ID))
    }

    @Test
    fun `the agreement is taken back while it is being loaded`() = test {
        val gate = CompletableDeferred<Unit>()
        answer = { url ->
            gate.await()
            real(url)
        }
        val profile = profile()
        profile.agree(ID)
        launch { profile.refresh() }
        runCurrent()
        assertThat(profile.agreed.isLoading).isTrue()
        profile.forget()
        gate.complete(Unit)
        runCurrent()
        assertThat(asked).hasSize(1)
        assertThat(file.exists()).isFalse()
        assertThat(profile.state.value).isEqualTo(ProfileState.Asked(null))

        // the next agreement does not have to wait
        profile.agree(ID)
        profile.refresh()
        assertThat(profile.agreed.profile?.wins).isEqualTo(12)
    }

    // the request itself does not know that nobody waits for it any more
    @Test
    fun `the agreement is taken back while the request is failing`() = test {
        listOf(IOException("no way to the host"), BadAnswer(429)).forEach { failure ->
            val gate = CompletableDeferred<Unit>()
            answer = {
                withContext(NonCancellable) { gate.await() }
                throw failure
            }
            val profile = profile()
            profile.agree(ID)
            launch { profile.refresh() }
            runCurrent()
            profile.forget()
            gate.complete(Unit)
            runCurrent()
            assertThat(profile.state.value).isEqualTo(ProfileState.Asked(null))
            assertThat(store.profileAskedAt).isNull()
        }
    }

    @Test
    fun `a second tap on the button changes nothing - what is taken back stays so`() = test {
        val gate = CompletableDeferred<Unit>()
        answer = { url ->
            gate.await()
            real(url)
        }
        val profile = profile()
        repeat(2) {
            profile.agree(ID)
            launch { profile.refresh() }
            runCurrent()
        }
        assertThat(asked).hasSize(1)
        profile.forget()
        gate.complete(Unit)
        runCurrent()
        assertThat(profile.state.value).isEqualTo(ProfileState.Asked(null))
        assertThat(file.exists()).isFalse()
    }

    @Test
    fun `a typed number may be corrected after the answer too, until Dota says the same`() = test {
        val profile = profile()
        profile.agree(ID)
        profile.refresh()
        assertThat(profile.agreed.isTyped).isTrue()

        val gate = CompletableDeferred<Unit>()
        answer = { url ->
            gate.await()
            throw IOException("no way to the host")
        }
        time += 15 * 60_000
        launch { profile.refresh() }
        runCurrent()
        store.owner = ID
        profile.onOwnerChanged()
        gate.complete(Unit)
        runCurrent()
        assertThat(profile.agreed.problem).isEqualTo(ProfileState.Problem.NO_INTERNET)
        assertThat(profile.agreed.isTyped).isFalse()
    }

    @Test
    fun `an agreement is about one account - another one is asked again`() = test {
        val profile = profile()
        profile.agree(ID)
        profile.refresh()
        store.owner = ID
        profile.onOwnerChanged()
        assertThat(profile.agreed.number).isEqualTo(ID)
        // the phone is being connected anew, nobody has played yet
        store.owner = null
        profile.onOwnerChanged()
        assertThat(profile.agreed.number).isEqualTo(ID)

        store.owner = "77"
        profile.onOwnerChanged()
        assertThat(profile.state.value).isEqualTo(ProfileState.Asked("77"))
        assertThat(file.exists()).isFalse()
    }

    private companion object {
        /** A professional from the public list of OpenDota. */
        const val ID = "302214028"
    }
}
