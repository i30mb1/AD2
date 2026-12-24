package n7.ad2.items.domain

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domain.usecase.GetItemsUseCase

/** @param readAsset the text of a file that comes with the app, by its path in the assets */
class ItemsData(readAsset: (path: String) -> String, private val io: CoroutineDispatcher) {

    private val files = ItemFiles(readAsset)

    // the list and every item page ask for the shop, its 240 prices are read once
    private val shop by lazy { files.readShop().map { listed -> files.toItem(listed, viewedByUser = false) } }

    /** The items right from the files of the app. Android keeps them in a database that remembers the opened ones. */
    val getListedItems: GetItemsUseCase = object : GetItemsUseCase {
        override fun invoke(): Flow<List<Item>> = flow { emit(shop) }.flowOn(io)
    }
}
