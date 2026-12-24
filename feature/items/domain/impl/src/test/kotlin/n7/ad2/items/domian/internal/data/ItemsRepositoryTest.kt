package n7.ad2.items.domian.internal.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import n7.ad2.items.domain.ItemsData
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domian.internal.data.db.ItemDatabase
import n7.ad2.items.domian.internal.data.db.ItemsDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Every use case of the items feature gets its own repository (the wiring is not a singleton), they share one database:
 * the menu counted the items while the items screen opened, the new ones were added twice, and the list crashed on two
 * rows with one key (Play, 1.0.22).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ItemsRepositoryTest {

    private val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ItemsDatabase::class.java).build()

    private val assets = mapOf(
        "items/removed.json" to """["poor_mans_shield"]""",
        "items/list.json" to """[{"name":"bloodstone","type":"Magical"},{"name":"tango","type":"Consumables"},{"name":"balmhook","type":"Neutral Items Tier 3"}]""",
    )

    private fun repository() = ItemsRepositoryImpl(database) { path -> assets.getValue(path) }

    private fun insert(vararg items: Pair<String, String>) =
        database.itemsDao.insertAll(items.map { (name, type) -> ItemDatabase(name = name, type = type, viewedByUser = false) })

    @After
    fun close() = database.close()

    @Test
    fun `items added twice before are left once`() = runBlocking(Dispatchers.IO) {
        insert("tango" to "Consumables", "bloodstone" to "Magical", "balmhook" to "Neutral Items Tier 3", "bloodstone" to "Magical", "balmhook" to "Neutral Items Tier 3")

        val items = repository().getAllItems().first()

        assertEquals(listOf("tango", "bloodstone", "balmhook"), items.map { it.name })
    }

    @Test
    fun `repositories asking at once add a new item once`() = runBlocking(Dispatchers.IO) {
        insert("tango" to "Consumables")

        List(8) { repository() }.map { repository -> async(Dispatchers.IO) { repository.getAllItems().first() } }.awaitAll()

        assertEquals(listOf("tango", "bloodstone", "balmhook"), repository().getAllItems().first().map { it.name })
    }

    @Test
    fun `removed items leave and moved ones change the section`() = runBlocking(Dispatchers.IO) {
        insert("poor_mans_shield" to "Armor", "bloodstone" to "Armor", "tango" to "Consumables")

        val items = repository().getAllItems().first()

        assertEquals(listOf("bloodstone" to "Magical", "tango" to "Consumables", "balmhook" to "Neutral Items Tier 3"), items.map { it.name to it.type })
    }

    /** The iPhone has no database, it takes the list made by feature/items/tools/build_shop.py: run it when this fails. */
    @Test
    fun `right after the installation the database has the items of the shop of the iPhone in the same order`() = runBlocking(Dispatchers.IO) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val assets = File("../../../../core/database/src/main/assets")
        val installed = Room.databaseBuilder(context, ItemsDatabase::class.java, "installed.db").createFromFile(File("src/main/assets/items.db")).build()
        val iPhone = ItemsData({ path -> (if (path == "items/shop.json") File("../data/src/iosMain/resources", path) else File(assets, path)).readText() }, Dispatchers.IO)
        fun List<Item>.shown() = map { listOf(it.name, it.title, it.imageUrl, it.type, it.viewedByUser, it.cost) }

        val fromDatabase = ItemsRepositoryImpl(installed) { path -> File(assets, path).readText() }.getAllItems().first()
        val fromFiles = iPhone.getListedItems().first()
        installed.close()

        assertTrue("${fromFiles.size} items", fromFiles.size > 200)
        assertEquals(fromDatabase.shown(), fromFiles.shown())
    }
}
