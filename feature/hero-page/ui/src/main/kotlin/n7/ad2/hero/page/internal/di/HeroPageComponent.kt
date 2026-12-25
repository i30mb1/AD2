package n7.ad2.hero.page.internal.di

import n7.ad2.hero.page.api.HeroPageDependencies
import n7.ad2.hero.page.internal.responses.ResponsesFragment

@dagger.Component(
    dependencies = [
        HeroPageDependencies::class,
    ],
)
interface HeroPageComponent {

    @dagger.Component.Factory
    interface Factory {
        fun create(dependencies: HeroPageDependencies): HeroPageComponent
    }

    fun inject(fragment: ResponsesFragment)
}
