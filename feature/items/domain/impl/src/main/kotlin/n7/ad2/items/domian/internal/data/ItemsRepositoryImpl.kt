package n7.ad2.items.domian.internal.data

import androidx.room.withTransaction
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import n7.ad2.items.domain.ItemFiles
import n7.ad2.items.domain.ListedItem
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domian.internal.ItemsRepository
import n7.ad2.items.domian.internal.data.db.ItemDatabase
import n7.ad2.items.domian.internal.data.db.ItemsDatabase

/** [readAsset] gives the text of a file of the assets. */
internal class ItemsRepositoryImpl(private val database: ItemsDatabase, readAsset: (path: String) -> String) : ItemsRepository {

    private val itemsDao = database.itemsDao
    private val files = ItemFiles(readAsset)

    // 0 is "no price": the list is mapped again on every change of the table, the files are read once
    private val costs = ConcurrentHashMap<String, Int>()

    override fun getAllItems(): Flow<List<Item>> = flow {
        syncWithAssets()
        emitAll(itemsDao.getAllItems().map { rows -> rows.map { row -> files.toItem(ListedItem(row.name, row.type), row.viewedByUser, ::cost) } })
    }

    override fun updateItemViewedForUser(name: String) {
        itemsDao.updateItemViewedByUserField(name)
    }

    /**
     * The prepackaged items.db is from 2023. `items/removed.json` (core/parser) lists items that left the game,
     * `items/list.json` gives the section of items added since then and of items that moved (e.g. into the neutral pool).
     * Existing rows keep their `viewedByUser` flag.
     * Every use case gets its own repository and the menu, the items screen and the item page ask for items at once:
     * the sync is one transaction, Room runs the transactions of the database one after another, so a new item is added
     * once. Items added twice before (up to 1.0.23) are left once: the list crashes on two rows with one key.
     */
    private suspend fun syncWithAssets() {
        val removed = files.readRemoved()
        val list = files.readList()
        database.withTransaction {
            if (removed.isNotEmpty()) itemsDao.deleteByNames(removed)
            itemsDao.deleteDuplicates()

            val known = itemsDao.getAllTypes().associate { it.name to it.type }
            val new = list.filter { it.name !in known }
            if (new.isNotEmpty()) itemsDao.insertAll(new.map { ItemDatabase(name = it.name, type = it.type, viewedByUser = false) })
            list.filter { it.name in known && known[it.name] != it.type }.forEach { itemsDao.updateType(it.name, it.type) }
        }
    }

    private fun cost(key: String): Int? = costs.getOrPut(key) { files.readCost(key) ?: 0 }.takeIf { it > 0 }
}
