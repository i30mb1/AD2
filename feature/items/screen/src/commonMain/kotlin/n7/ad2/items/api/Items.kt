package n7.ad2.items.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineDispatcher
import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.domain.usecase.UpdateItemViewedForItemUseCase
import n7.ad2.items.internal.ItemsScreen
import n7.ad2.items.internal.ItemsViewModel
import n7.ad2.items.internal.usecase.FilterItemsUIUseCase
import n7.ad2.items.internal.usecase.GetItemsUIUseCase

/**
 * The whole section of the items.
 *
 * @param openPart how much of the screen is open from under the menu, 1 is all of it
 */
@Composable
fun Items(viewModel: ItemsViewModel, onItem: (name: String) -> Unit, openPart: () -> Float = { 1f }) {
    val items by viewModel.filteredItems.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    ItemsScreen(
        items = items,
        query = query,
        onQueryChange = viewModel::filterItems,
        onItemClick = { item ->
            onItem(item.name)
            if (!item.viewedByUser) viewModel.updateViewedByUserFieldForItem(item.name)
        },
        openPart = openPart,
    )
}

fun itemsViewModel(getItems: GetItemsUseCase, updateViewed: UpdateItemViewedForItemUseCase, io: CoroutineDispatcher, log: (text: String) -> Unit): ItemsViewModel =
    ItemsViewModel(GetItemsUIUseCase(getItems, io, log), FilterItemsUIUseCase(io), updateViewed)
