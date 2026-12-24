package n7.ad2.items.domian.internal.data

import androidx.room.withTransaction
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domian.internal.ItemsRepository
import n7.ad2.items.domian.internal.data.db.ItemDatabase
import n7.ad2.items.domian.internal.data.db.ItemsDatabase
import n7.ad2.items.domian.internal.data.db.dao.NameAndType
import org.json.JSONArray
import org.json.JSONObject

/** [readAsset] gives the text of a file of the assets. */
internal class ItemsRepositoryImpl(private val database: ItemsDatabase, private val readAsset: (path: String) -> String) : ItemsRepository {

    private val itemsDao = database.itemsDao

    // 0 is "no price": the list is mapped again on every change of the table, the files are read once
    private val costs = ConcurrentHashMap<String, Int>()
    private val mapper by lazy { ItemDatabaseToItemMapper(loadTitles(), ::cost) }

    override fun getAllItems(): Flow<List<Item>> = flow {
        syncWithAssets()
        emitAll(itemsDao.getAllItems().map { localHeroList -> localHeroList.map(mapper) })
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
        val removed = readArray("items/removed.json").let { array -> (0 until array.length()).map(array::getString) }
        val list = readArray("items/list.json").let { array -> (0 until array.length()).map(array::getJSONObject) }
            .map { entry -> NameAndType(entry.getString("name"), entry.getString("type")) }
        database.withTransaction {
            if (removed.isNotEmpty()) itemsDao.deleteByNames(removed)
            itemsDao.deleteDuplicates()

            val known = itemsDao.getAllTypes().associate { it.name to it.type }
            val new = list.filter { it.name !in known }
            if (new.isNotEmpty()) itemsDao.insertAll(new.map { ItemDatabase(name = it.name, type = it.type, viewedByUser = false) })
            list.filter { it.name in known && known[it.name] != it.type }.forEach { itemsDao.updateType(it.name, it.type) }
        }
    }

    private fun readArray(path: String): JSONArray = runCatching { JSONArray(readAsset(path)) }.getOrDefault(JSONArray())

    private fun loadTitles(): Map<String, String> = runCatching {
        val json = JSONObject(readAsset("items/names.json"))
        json.keys().asSequence().associateWith { key -> json.getString(key) }
    }.getOrDefault(emptyMap())

    /** The price is the same in every language, the English file is the one every item has. */
    private fun cost(key: String): Int? = costs.getOrPut(key) {
        runCatching { parseItemCost(readAsset("items/$key/en/description.json")) }.getOrNull() ?: 0
    }.takeIf { it > 0 }
}
