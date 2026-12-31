package n7.ad2.domain.wiring

import android.app.Application
import n7.ad2.AppInformation
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.dagger.ApplicationScope
import n7.ad2.items.domain.di.NewsDomainComponent
import n7.ad2.items.domain.di.NewsDomainDependencies
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase

@dagger.Module
object NewsModule {

    /** One for all: the news and the page of a hero must not load the same patch twice. */
    @ApplicationScope
    @dagger.Provides
    fun provideNewsDomainComponent(application: Application, appInformation: AppInformation, dispatcher: DispatchersProvider): NewsDomainComponent = NewsDomainComponent(
        object : NewsDomainDependencies {
            override val application: Application = application
            override val appInformation: AppInformation = appInformation
            override val dispatcher: DispatchersProvider = dispatcher
        },
    )

    @dagger.Provides
    fun provideGetArticleUseCase(component: NewsDomainComponent): GetArticleUseCase = component.getArticleUseCase

    @dagger.Provides
    fun provideGetNewsUseCase(component: NewsDomainComponent): GetNewsUseCase = component.getNewsUseCase

    @dagger.Provides
    fun provideGetPatchesUseCase(component: NewsDomainComponent): GetPatchesUseCase = component.getPatchesUseCase

    @dagger.Provides
    fun provideGetPatchUseCase(component: NewsDomainComponent): GetPatchUseCase = component.getPatchUseCase

    @dagger.Provides
    fun provideGetLatestPatchUseCase(component: NewsDomainComponent): GetLatestPatchUseCase = component.getLatestPatchUseCase
}
