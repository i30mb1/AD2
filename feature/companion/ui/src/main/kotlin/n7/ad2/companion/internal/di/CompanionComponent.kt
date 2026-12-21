package n7.ad2.companion.internal.di

import n7.ad2.companion.api.CompanionDependencies
import n7.ad2.companion.internal.CompanionFragment

@dagger.Component(dependencies = [CompanionDependencies::class], modules = [CompanionModule::class])
internal interface CompanionComponent {

    @dagger.Component.Factory
    interface Factory {
        fun create(dependencies: CompanionDependencies): CompanionComponent
    }

    fun inject(fragment: CompanionFragment)
}
