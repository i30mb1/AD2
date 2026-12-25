package n7.ad2.drawer.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.launch
import n7.ad2.apppreference.Preference
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.drawer.internal.domain.usecase.GetMenuItemsUseCase
import n7.ad2.drawer.internal.survey.Survey
import n7.ad2.drawer.menu.GetMenuInfoUseCase
import n7.ad2.drawer.menu.MenuCards
import n7.ad2.drawer.menu.MenuInfoSource
import n7.ad2.drawer.menu.VOMenu

internal class DrawerViewModel @AssistedInject constructor(
    getMenuItemsUseCase: GetMenuItemsUseCase,
    getMenuInfoUseCase: GetMenuInfoUseCase,
    infoSource: MenuInfoSource,
    private val preferences: Preference,
    private val survey: Survey,
    private val dispatchers: DispatchersProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(): DrawerViewModel
    }

    private val cards = MenuCards(viewModelScope, getMenuInfoUseCase, infoSource)
    val menu: StateFlow<List<VOMenu>> = cards.menu

    init {
        viewModelScope.launch {
            cards.show(getMenuItemsUseCase().single())
            cards.load()
        }
    }

    suspend fun isLogWidgetEnabled(): Boolean = preferences.isLogWidgetEnabled()

    fun updateMenu(selectedMenu: VOMenu) = cards.pick(selectedMenu.type)

    fun onCompanionOpened() = cards.onCompanionOpened()

    /** The answers that had no network, or whose page was left at once. */
    fun sendAnswers() {
        viewModelScope.launch(dispatchers.IO) { survey.send() }
    }
}
