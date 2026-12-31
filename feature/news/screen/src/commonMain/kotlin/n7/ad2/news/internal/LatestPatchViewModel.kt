package n7.ad2.news.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase

/** What the card over the news says. No [heroes] and no [items] - the patch did not touch them or only its date is known. */
internal data class PatchCard(val version: String, val date: String, val heroes: Int, val items: Int)

class LatestPatchViewModel internal constructor(private val getLatestPatch: GetLatestPatchUseCase) : ViewModel() {

    private val _card = MutableStateFlow<PatchCard?>(null)

    /** Null until a patch is known: the news say nothing about it. */
    internal val card: StateFlow<PatchCard?> = _card.asStateFlow()
    private var loadJob: Job? = null

    /** The news are looked at: a patch may have come out since the last time. */
    internal fun refresh() {
        if (loadJob?.isActive == true) return
        loadJob = getLatestPatch().onEach { _card.value = it.toCard() }.launchIn(viewModelScope)
    }

    private fun Patch.toCard() = PatchCard(version, formatShortNewsDate(date), heroes = count(PatchSectionKind.HEROES), items = count(PatchSectionKind.ITEMS))

    private fun Patch.count(kind: PatchSectionKind): Int = sections.find { it.kind == kind }?.count ?: 0
}
