package n7.ad2.items.internal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import n7.ad2.items.domain.usecase.UpdateItemViewedForItemUseCase
import n7.ad2.items.internal.model.ItemUI
import n7.ad2.items.internal.usecase.FilterItemsUIUseCase
import n7.ad2.items.internal.usecase.GetItemsUIUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class ItemsViewModel internal constructor(
    getItemsUIUseCase: GetItemsUIUseCase,
    private val filterItemsUIUseCase: FilterItemsUIUseCase,
    private val updateItemViewedByUserFieldUseCase: UpdateItemViewedForItemUseCase,
) : ViewModel() {

    private val filterQuery = MutableStateFlow("")
    internal val query: StateFlow<String> = filterQuery.asStateFlow()

    internal val filteredItems: StateFlow<List<ItemUI>> = getItemsUIUseCase()
        .combine(filterQuery) { items, query -> Pair(items, query) }
        .mapLatest { (items, query) -> filterItemsUIUseCase(items, query) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Until there is something to show. */
    suspend fun awaitItems() {
        filteredItems.first { it.isNotEmpty() }
    }

    internal fun filterItems(filter: String) {
        filterQuery.value = filter
    }

    internal fun updateViewedByUserFieldForItem(name: String) {
        viewModelScope.launch {
            updateItemViewedByUserFieldUseCase(name)
        }
    }
}
