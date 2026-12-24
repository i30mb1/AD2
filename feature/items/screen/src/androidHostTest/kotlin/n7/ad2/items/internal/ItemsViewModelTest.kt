package n7.ad2.items.internal

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import n7.ad2.items.api.itemsViewModel
import n7.ad2.items.domain.model.Item
import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.domain.usecase.UpdateItemViewedForItemUseCase
import n7.ad2.items.internal.model.ItemUI
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ItemsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val shop = listOf(item("tango", "Consumables"), item("blink_dagger", "Secret"), item("clarity", "Consumables"))
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun item(name: String, type: String) = Item(name, name.replace('_', ' '), "", type, viewedByUser = false, cost = 100)

    private fun viewModel() = itemsViewModel(
        getItems = object : GetItemsUseCase {
            override fun invoke(): Flow<List<Item>> = flowOf(shop)
        },
        updateViewed = object : UpdateItemViewedForItemUseCase {
            override suspend fun invoke(name: String) {
                opened += name
            }
        },
        io = dispatcher,
        log = {},
    )

    private fun ItemsViewModel.shown() = filteredItems.value.map { item ->
        when (item) {
            is ItemUI.Header -> "# ${item.type}"
            is ItemUI.Body -> item.name
        }
    }

    @Test
    fun `the items lie under the sections of the shop`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.awaitItems()

        assertEquals(listOf("# Consumables", "tango", "clarity", "# Secret", "blink_dagger"), viewModel.shown())
    }

    @Test
    fun `a search leaves the sections where something is found`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.filterItems(" blink ")
        advanceUntilIdle()

        assertEquals(listOf("# Secret", "blink_dagger"), viewModel.shown())
        assertEquals(" blink ", viewModel.query.value)
    }

    @Test
    fun `an opened item is remembered`() = runTest(dispatcher) {
        viewModel().updateViewedByUserFieldForItem("tango")
        advanceUntilIdle()

        assertEquals(listOf("tango"), opened)
    }
}
