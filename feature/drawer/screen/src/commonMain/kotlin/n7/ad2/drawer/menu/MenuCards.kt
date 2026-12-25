package n7.ad2.drawer.menu

import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the menu shows now: which section is open and the numbers that are known already.
 *
 * @param items may come later with [show]
 */
class MenuCards(private val scope: CoroutineScope, private val getInfo: GetMenuInfoUseCase, private val source: MenuInfoSource, items: List<VOMenu> = emptyList()) {

    private val _menu = MutableStateFlow(items)
    val menu: StateFlow<List<VOMenu>> = _menu.asStateFlow()

    private var loading: Job? = null

    fun show(items: List<VOMenu>) {
        _menu.value = items
    }

    /** The numbers grow old: the one who shows the menu for long asks for them again. */
    fun load() {
        loading?.cancel()
        loading = scope.launch {
            getInfo().collect { (type, info) -> change(type) { it.copy(info = info) } }
        }
    }

    fun pick(type: VOMenuType) {
        _menu.update { list -> list.map { menu -> menu.copy(isSelected = menu.type == type) } }
        if (type == VOMenuType.NEWS) markNewsRead()
    }

    /** "My match" opens over the menu, so the section under it stays selected. */
    fun onCompanionOpened() {
        _menu.update { list -> list.map { menu -> menu.copy(isNew = false) } }
        scope.launch { source.setCompanionOpened() }
    }

    private fun markNewsRead() {
        change(VOMenuType.NEWS) { it.copy(info = null) }
        scope.launch { source.setNewsSeenAt(Clock.System.now().epochSeconds) }
    }

    private fun change(type: VOMenuType, change: (VOMenu) -> VOMenu) = _menu.update { list -> list.map { menu -> if (menu.type == type) change(menu) else menu } }
}
