package n7.ad2.feature.games.xo.wiring

import android.app.Application
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.feature.games.xo.domain.DiscoverServicesInNetworkUseCase
import n7.ad2.feature.games.xo.domain.GetNetworkStateUseCase
import n7.ad2.feature.games.xo.domain.RegisterServiceInNetworkUseCase
import n7.ad2.feature.games.xo.domain.di.XoDomainComponent
import n7.ad2.feature.games.xo.domain.di.XoDomainDependencies

@dagger.Module
object XoModule {

    @dagger.Provides
    fun provideXiDomainComponent(dispatchers: DispatchersProvider, application: Application, logger: Logger): XoDomainComponent = XoDomainComponent(
        object : XoDomainDependencies {
            override val application: Application = application
            override val logger = logger
            override val dispatcher = dispatchers
        },
    )

    @dagger.Provides
    fun provideGetNetworkStateUseCase(component: XoDomainComponent): GetNetworkStateUseCase = component.getNetworkStateUseCase

    @dagger.Provides
    fun provideRegisterServiceInNetworkUseCase(component: XoDomainComponent): RegisterServiceInNetworkUseCase = component.registerServerInDNSUseCase

    @dagger.Provides
    fun provideDiscoverServicesInNetworkUseCase(component: XoDomainComponent): DiscoverServicesInNetworkUseCase = component.discoverServicesInNetworkUseCase
}
