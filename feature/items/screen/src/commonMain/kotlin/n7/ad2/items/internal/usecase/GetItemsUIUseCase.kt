package n7.ad2.items.internal.usecase

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.internal.model.ItemUI

internal class GetItemsUIUseCase(private val getItemsUseCase: GetItemsUseCase, private val io: CoroutineDispatcher, private val log: (text: String) -> Unit) {

    operator fun invoke(): Flow<List<ItemUI>> = getItemsUseCase()
        .onStart { log("items loaded") }
        .map { list ->
            buildList<ItemUI> {
                list.groupBy { item -> item.type }.forEach { (type, items) ->
                    add(ItemUI.Header(type))
                    items.forEach { item -> add(ItemUI.Body(item.name, item.title, item.imageUrl, item.viewedByUser, item.cost)) }
                }
            }
        }
        .flowOn(io)
}
