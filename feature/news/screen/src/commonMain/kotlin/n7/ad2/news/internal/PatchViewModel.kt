package n7.ad2.news.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase

/** @param target the hero or the item the page opens at, the other patches open from the top */
class PatchViewModel internal constructor(
    private val version: String,
    private val target: PatchTarget?,
    private val getPatches: GetPatchesUseCase,
    private val getPatch: GetPatchUseCase,
) : ViewModel() {

    /** @param count null when it is not a list of things */
    internal data class SectionChip(val kind: PatchSectionKind, val count: Int?)

    /**
     * @param versions the patches to pick from, empty until they are known
     * @param sections what the patch has
     * @param section the picked one, null is all of them
     * @param start the row the page opens at
     */
    internal data class State(
        val version: String,
        val date: String = "",
        val versions: List<String> = emptyList(),
        val sections: List<SectionChip> = emptyList(),
        val section: PatchSectionKind? = null,
        val rows: List<PatchRow> = emptyList(),
        val start: Int? = null,
        val isLoading: Boolean = true,
        val isError: Boolean = false,
    )

    private val _state = MutableStateFlow(State(version))
    internal val state: StateFlow<State> = _state.asStateFlow()

    private var patch: Patch? = null
    private var versionsJob: Job? = null
    private var patchJob: Job? = null

    init {
        loadVersions()
        load()
    }

    internal fun open(version: String) {
        if (version == _state.value.version) return
        patch = null
        _state.update { State(version, versions = it.versions) }
        load()
    }

    internal fun retry() {
        if (_state.value.versions.isEmpty()) loadVersions()
        load()
    }

    internal fun setSection(section: PatchSectionKind?) = _state.update { it.copy(section = section, rows = patch?.rows(section).orEmpty(), start = null) }

    /** Without the list the page has nothing to pick from, the patch itself does not wait for it. */
    private fun loadVersions() {
        versionsJob?.cancel()
        versionsJob = getPatches()
            .onEach { patches -> _state.update { state -> state.copy(versions = patches.map { it.version }) } }
            .catch { }
            .launchIn(viewModelScope)
    }

    private fun load() {
        patchJob?.cancel()
        _state.update { it.copy(isLoading = true, isError = false) }
        patchJob = getPatch(_state.value.version)
            .onEach(::show)
            .catch { _state.update { it.copy(isLoading = false, isError = true) } }
            .launchIn(viewModelScope)
    }

    private fun show(patch: Patch) {
        val isFirst = this.patch == null
        this.patch = patch
        _state.update { state ->
            val rows = patch.rows(state.section)
            state.copy(
                date = formatLongNewsDate(patch.date),
                sections = patch.sections.map { SectionChip(it.kind, it.count) },
                rows = rows,
                // corrected words must not move the page under the eyes
                start = if (isFirst && state.version == version) rows.indexOfTarget() else state.start,
                isLoading = false,
            )
        }
    }

    private fun List<PatchRow>.indexOfTarget(): Int? =
        if (target == null) null else indexOfFirst { it is PatchRow.Entry && it.entry.target == target }.takeIf { it >= 0 }
}
