package n7.ad2.companion.internal

import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import n7.ad2.companion.api.BadAnswer
import n7.ad2.companion.internal.data.CompanionStore
import n7.ad2.companion.internal.data.OpenDota
import n7.ad2.companion.internal.data.Profile
import n7.ad2.companion.internal.data.ProfileStore
import n7.ad2.companion.internal.data.accountNumber
import okio.IOException

/** The statistics of the player, as far as the player has let the app ask for them. */
internal sealed interface ProfileState {

    /** Nothing goes to OpenDota yet. [number] of the account is known from Dota, null - it has to be typed. */
    data class Asked(val number: String?) : ProfileState

    /**
     * @property number what the player has agreed to send
     * @property profile the last one that was loaded
     * @property problem why there is no newer one
     * @property isTyped the number is not the one Dota has said, there may be a mistake in it
     */
    data class Agreed(val number: String, val profile: Profile?, val isLoading: Boolean = false, val problem: Problem? = null, val isTyped: Boolean = false) : ProfileState

    enum class Problem {
        /** No answer at all: there is no internet or the site is down. */
        NO_INTERNET,

        /** Too many questions from this address. */
        BUSY,

        /** There is an answer, but not the right one. */
        SILENT,
    }
}

/**
 * Asks OpenDota about the player: never before the player agrees and never more often than [EVERY].
 * When the agreement is taken back, everything that was loaded goes away with it.
 */
internal class MyProfile(
    private val store: CompanionStore,
    private val profiles: ProfileStore,
    private val openDota: OpenDota,
    private val now: () -> Long,
    private val io: CoroutineDispatcher,
) {
    private companion object {
        const val EVERY = 15 * 60_000L
        const val TOO_MANY = 429
        const val NOBODY = 404
    }

    private val current = MutableStateFlow(store.profileNumber?.let { ProfileState.Agreed(it, profiles.read(), isTyped = isTyped(it)) } ?: asked())
    val state: StateFlow<ProfileState> = current.asStateFlow()

    private var loading: Job? = null

    private fun asked(): ProfileState = ProfileState.Asked(accountNumber(store.owner))

    private fun isTyped(number: String) = number != accountNumber(store.owner)

    fun agree(number: String) {
        // a second tap on the same button: the first one is being answered already
        if (current.value is ProfileState.Agreed) return
        store.profileNumber = number
        current.value = ProfileState.Agreed(number, profile = null, isTyped = isTyped(number))
    }

    fun forget() {
        loading?.cancel()
        store.profileNumber = null
        store.profileAskedAt = null
        profiles.delete()
        current.value = asked()
    }

    /** The player has agreed to send one number: when another account plays on the computer, it is asked about anew. */
    fun onOwnerChanged() {
        val agreed = current.value as? ProfileState.Agreed
        when {
            agreed == null -> current.value = asked()
            store.owner == null -> Unit
            store.owner == agreed.number -> current.value = agreed.copy(isTyped = false)
            else -> forget()
        }
    }

    suspend fun refresh() {
        val before = current.value as? ProfileState.Agreed ?: return
        if (before.isLoading) return
        val askedAt = store.profileAskedAt
        // to both sides: the clock of the phone may have been ahead
        if (askedAt != null && abs(now() - askedAt) < EVERY) {
            if (before.profile == null && before.problem == null) current.value = before.copy(problem = ProfileState.Problem.BUSY)
            return
        }
        coroutineScope {
            loading = coroutineContext.job
            current.value = before.copy(isLoading = true, problem = null)
            // Dota may have said the number in the meantime
            current.value = load(before).copy(isTyped = isTyped(before.number))
        }
    }

    private suspend fun load(before: ProfileState.Agreed): ProfileState.Agreed = try {
        val profile = try {
            withContext(io) { openDota.profile(before.number) }
        } catch (answer: BadAnswer) {
            if (answer.status == NOBODY) Profile.EMPTY else throw answer
        } finally {
            // an error comes through even when the agreement is taken back, it must not bring the number back
            currentCoroutineContext().ensureActive()
        }
        store.profileAskedAt = now()
        profiles.save(profile)
        ProfileState.Agreed(before.number, profile)
    } catch (answer: BadAnswer) {
        refused(before, if (answer.status == TOO_MANY) ProfileState.Problem.BUSY else ProfileState.Problem.SILENT)
    } catch (_: SerializationException) {
        refused(before, ProfileState.Problem.SILENT)
    } catch (_: IOException) {
        // nobody was asked, so it may be tried again at any moment
        before.copy(problem = ProfileState.Problem.NO_INTERNET)
    }

    private fun refused(before: ProfileState.Agreed, problem: ProfileState.Problem): ProfileState.Agreed {
        store.profileAskedAt = now()
        return before.copy(problem = problem)
    }
}
