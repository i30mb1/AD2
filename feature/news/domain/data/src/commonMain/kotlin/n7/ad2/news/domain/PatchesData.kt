package n7.ad2.news.domain

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchVersion
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase
import n7.ad2.news.domain.internal.KeptAnswers
import n7.ad2.news.domain.internal.PatchNames
import n7.ad2.news.domain.internal.PatchReader
import n7.ad2.news.domain.internal.parsePatchVersions

/**
 * The changes of the patches right from Valve: a patch is read on the day it comes out, the app does not have to be updated.
 *
 * @param httpGet the text behind an address, it fails when there is none
 * @param readAsset the text of a file that comes with the app, it fails when there is no such file
 * @param hasAsset tells it without reading the file
 * @param folder where the phone keeps what can be loaded again
 * @param language of the texts, "ru" or "en"
 */
class PatchesData(
    httpGet: suspend (url: String) -> String,
    readAsset: (path: String) -> String,
    hasAsset: (path: String) -> Boolean,
    folder: String,
    private val language: () -> String,
    private val io: CoroutineDispatcher,
) {

    private val answers = KeptAnswers(folder, httpGet)
    private val names by lazy { PatchNames(readAsset, hasAsset) }

    val getPatches: GetPatchesUseCase = object : GetPatchesUseCase {
        override fun invoke(): Flow<List<PatchVersion>> = patches().flowOn(io)
    }

    val getPatch: GetPatchUseCase = object : GetPatchUseCase {
        override fun invoke(version: String): Flow<Patch> = patch(version).flowOn(io)
    }

    val getLatestPatch: GetLatestPatchUseCase = object : GetLatestPatchUseCase {
        override fun invoke(): Flow<Patch> = flow {
            patches().map { it.first() }.distinctUntilChanged().collect { newest ->
                emitAll(patch(newest.version).catch { emit(Patch(newest.version, newest.date, sections = emptyList())) })
            }
        }.catch { }.flowOn(io)
    }

    private fun patches(): Flow<List<PatchVersion>> {
        val valve = valveLanguage()
        return answers.get("patches_$valve.json", "$DATAFEED/patchnoteslist?language=$valve", isOld = { _, savedAt -> (Clock.System.now() - savedAt).absoluteValue > LIST_LIVES }) { answer ->
            parsePatchVersions(answer).take(LATEST)
        }
    }

    private fun patch(version: String): Flow<Patch> {
        val language = language()
        val valve = valveLanguage()
        return answers.get("${version}_$valve.json", "$DATAFEED/patchnotes?version=$version&language=$valve", ::isUnsettled) { answer -> PatchReader(names, language).read(answer) }
    }

    /** Valve corrects its words in the first days, after them the kept text is the last one. */
    private fun isUnsettled(patch: Patch, savedAt: Instant): Boolean =
        Clock.System.now() - savedAt > PATCH_LIVES && savedAt < Instant.fromEpochSeconds(patch.date) + CORRECTED_FOR

    private fun valveLanguage() = if (language() == "ru") "russian" else "english"

    private companion object {
        const val DATAFEED = "https://www.dota2.com/datafeed"

        /** About a year: who looks for an older patch looks for it on the site. */
        const val LATEST = 12

        /** To both sides: the clock of the phone may have been ahead when the list was kept. */
        val LIST_LIVES = 1.hours
        val PATCH_LIVES = 1.days
        val CORRECTED_FOR = 7.days
    }
}
