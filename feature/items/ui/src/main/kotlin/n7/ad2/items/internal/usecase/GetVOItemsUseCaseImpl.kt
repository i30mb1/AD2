package n7.ad2.items.internal.usecase

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import n7.ad2.app.logger.Logger
import n7.ad2.core.ui.adapter.HeaderViewHolder
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.internal.model.ItemUI

internal class GetItemsUIUseCase @Inject constructor(private val getItemsUseCase: GetItemsUseCase, private val logger: Logger, private val dispatchers: DispatchersProvider) {

    operator fun invoke(): Flow<List<ItemUI>> = getItemsUseCase()
        .onStart { logger.log("items loaded") }
        .flatMapLatest { list: List<Item> ->
            val result = mutableListOf<ItemUI>()
            flow {
                list.groupBy { item -> item.type }
                    .forEach { (type, items): Map.Entry<String, List<Item>> ->
                        result.add(ItemUI.Header(HeaderViewHolder.Data(type)))
                        result.addAll(
                            items.map { item ->
                                ItemUI.Body(item.name, item.title, item.imageUrl, item.viewedByUser, item.cost)
                            },
                        )
                    }
                emit(result.toList())
            }
        }
        .flowOn(dispatchers.IO)
}
