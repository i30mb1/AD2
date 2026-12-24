package n7.ad2.itempage.internal.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import n7.ad2.itempage.internal.domain.usecase.GetItemInfoUseCase
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domain.usecase.GetItemsUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

/** The page is put together from the files of several items. */
class GetItemInfoUseCaseTest {

    private val assets = mapOf(
        "items/arcane_blink/ru/description.json" to """
            {"name":"Arcane Blink","cost":"6800","consistFrom":["blink_dagger","mystic_staff"],"recommendedFor":["Магам: Lion, Sand King","Всем: и каждому"]}
        """,
        "items/blink_dagger/ru/description.json" to """{"name":"Кинжал","cost":"2250"}""",
        "items/mystic_staff/en/description.json" to """{"name":"Mystic Staff","cost":"2800"}""",
    )
    private val read = mutableListOf<String>()

    private val getItems = object : GetItemsUseCase {
        override fun invoke(): Flow<List<Item>> = flowOf(listOf("arcane_blink", "blink_dagger").map { Item(it, it, "", "Accessories", viewedByUser = false, cost = null) })
    }

    private fun page(name: String) = runBlocking {
        val heroes = setOf("heroes/lion/full.webp", "heroes/sand_king/full.webp")
        GetItemInfoUseCase({ path -> read += path; assets.getValue(path) }, heroes::contains, getItems, Dispatchers.IO)(name, "ru").first()
    }

    @Test
    fun `an item without a file in the language of the app is taken in English`() {
        val recipe = checkNotNull(page("arcane_blink").recipe)

        assertEquals(listOf("Кинжал", "Mystic Staff"), recipe.parts.map { it.name })
        assertEquals(1750, recipe.recipeCost)
    }

    @Test
    fun `the heroes are recognised without reading their pictures`() {
        val recommendations = page("arcane_blink").recommendations

        assertEquals(listOf(listOf("Lion", "Sand King"), emptyList<String>()), recommendations.map { line -> line.heroes.map { it.name } })
        assertEquals("file:///android_asset/heroes/sand_king/full.webp", recommendations[0].heroes[1].imageUrl)
        assertEquals(emptyList<String>(), read.filter { "heroes/" in it })
    }

    @Test
    fun `the neighbours have the names of the language of the app`() {
        assertEquals(listOf("Кинжал"), page("arcane_blink").related.map { it.name })
    }
}
