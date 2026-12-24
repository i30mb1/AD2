package n7.ad2.heroes.domain.internal.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import n7.ad2.heroes.domain.HeroesData
import n7.ad2.heroes.domain.internal.data.db.HeroDatabase
import n7.ad2.heroes.domain.internal.data.db.HeroesDatabase
import n7.ad2.heroes.domain.model.Hero
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Every use case of the heroes feature gets its own repository (the wiring is not a singleton), they share one database:
 * the menu and the heroes screen asked for heroes at once and Kez, Largo, Muerta and Ringmaster were added twice.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HeroesRepositoryTest {

    private val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HeroesDatabase::class.java).build()

    private val list = """
        [{"name":"Axe","attribute":"strength","key":"npc_dota_hero_axe"},{"name":"Kez","attribute":"agility","key":"npc_dota_hero_kez"},
        {"name":"Largo","attribute":"strength","key":"npc_dota_hero_largo"}]
    """.trimIndent()

    private fun repository() = HeroesRepositoryImpl(database) { list }

    @After
    fun close() = database.close()

    @Test
    fun `heroes added twice before are left once`() = runBlocking {
        database.heroesDao.insertAll(
            listOf("Axe", "Kez", "Kez", "Largo", "Largo").map { name -> HeroDatabase(name = name, mainAttr = "strength", viewedByUser = false) },
        )

        val heroes = repository().getAllHeroes().first()

        assertEquals(listOf("Axe", "Kez", "Largo"), heroes.map { it.name })
    }

    @Test
    fun `repositories asking at once add a new hero once`() = runBlocking {
        database.heroesDao.insertAll(listOf(HeroDatabase(name = "Axe", mainAttr = "Strength", viewedByUser = false)))

        List(8) { repository() }.map { repository -> async(Dispatchers.Default) { repository.getAllHeroes().first() } }.awaitAll()

        assertEquals(listOf("Axe", "Kez", "Largo"), repository().getAllHeroes().first().map { it.name })
    }

    @Test
    fun `heroes show the art of the hero page`() {
        val hero = HeroDatabaseToHeroMapper(HeroDatabase(name = "Nature's Prophet", mainAttr = "universal", viewedByUser = false))
        assertEquals("file:///android_asset/heroes/nature's_prophet/full.webp", hero.avatarUrl)
    }

    /** The iPhone has no database, the sections must not know it. */
    @Test
    fun `right after the installation the database has the heroes of the list`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val assets = File("../../../../core/database/src/main/assets")
        val installed = Room.databaseBuilder(context, HeroesDatabase::class.java, "installed.db").createFromFile(File("src/main/assets/heroes.db")).build()
        val data = HeroesData({ path -> File(assets, path).readText() }, { error("no internet") }, { "en" }, Dispatchers.IO, {})
        fun List<Hero>.shown() = map { listOf(it.name, it.avatarUrl, it.mainAttr.lowercase(), it.viewedByUser) }.sortedBy { it.first().toString() }

        val fromDatabase = HeroesRepositoryImpl(installed, data::readHeroList).getAllHeroes().first()
        val fromList = data.getListedHeroes().first()
        installed.close()

        assertTrue("${fromList.size} heroes", fromList.size > 120)
        assertEquals(fromDatabase.shown(), fromList.shown())
    }
}
