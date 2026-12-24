package n7.ad2.items.domian.di

import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.domain.usecase.UpdateItemViewedForItemUseCase
import n7.ad2.items.domian.internal.data.ItemsRepositoryImpl
import n7.ad2.items.domian.internal.data.db.ItemsDatabase
import n7.ad2.items.domian.internal.usecase.GetItemsUseCaseImpl
import n7.ad2.items.domian.internal.usecase.UpdateItemViewedForItemUseCaseImpl

interface ItemsDomainComponent {

    val getItemsUseCase: GetItemsUseCase
    val updateItemViewedForItemUseCase: UpdateItemViewedForItemUseCase
}

fun ItemsDomainComponent(dependencies: ItemsDomainDependencies): ItemsDomainComponent = object : ItemsDomainComponent {

    private val itemDatabase = ItemsDatabase.getInstance(dependencies.application)
    private val itemsRepository = ItemsRepositoryImpl(itemDatabase) { path -> dependencies.application.assets.open(path).bufferedReader().use { it.readText() } }

    override val getItemsUseCase = GetItemsUseCaseImpl(
        itemsRepository,
    )

    override val updateItemViewedForItemUseCase = UpdateItemViewedForItemUseCaseImpl(
        itemsRepository,
        dependencies.dispatcher,
    )
}
