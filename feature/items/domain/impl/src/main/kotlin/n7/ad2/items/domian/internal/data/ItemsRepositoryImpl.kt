package n7.ad2.items.domian.internal.data

import android.app.Application
import androidx.room.withTransaction
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import n7.ad2.catalog.GameData
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domian.internal.ItemsRepository
import n7.ad2.items.domian.internal.data.db.ItemDatabase
import n7.ad2.items.domian.internal.data.db.ItemsDatabase
import org.json.JSONArray
import org.json.JSONObject

internal class ItemsRepositoryImpl(private val database: ItemsDatabase, private val application: Application) : ItemsRepository {
    private val itemsDao = database.itemsDao

    // 0 is "no price": the list is mapped again on every change of the table, the files are read once
    private val costs = ConcurrentHashMap<String, Int>()

    override fun getAllItems(): Flow<List<Item>> = flow {
        val names = JSONObject(readAsset("items/names.json"))
        val titles = names.keys().asSequence().associateWith { key -> names.getString(key) }
        val mapper = ItemDatabaseToItemMapper(titles, ::cost)
        // The APK lists only overrides to the original DB. Downloads give every item's section.
        val list = JSONArray(readAsset("items/list.json"))
        val sections = (0 until list.length()).map(list::getJSONObject).associate { it.getString("name") to it.getString("type") }
        database.withTransaction {
            val known = itemsDao.getAllNames().toSet()
            val added = sections.filterKeys { it !in known && it in titles }
                .map { (name, type) -> ItemDatabase(name = name, type = type, viewedByUser = false) }
            if (added.isNotEmpty()) itemsDao.insertAll(added)
        }
        // Keep user flags even when an item rotates out. Never use an old row to resurrect it.
        emitAll(itemsDao.getAllItems().map { rows ->
            rows.filter { it.name in titles }.distinctBy { it.name }.map { row ->
                mapper(row.copy(type = sections[row.name] ?: row.type))
            }
        })
    }

    override fun updateItemViewedForUser(name: String) {
        itemsDao.updateItemViewedByUserField(name)
    }

    /** The price is the same in every language, the English file is the one every item has. */
    private fun cost(key: String): Int? = costs.getOrPut(key) {
        runCatching { parseItemCost(readAsset("items/$key/en/description.json")) }.getOrNull() ?: 0
    }.takeIf { it > 0 }

    private fun readAsset(path: String): String = GameData.open(application, path).bufferedReader().use { it.readText() }
}
