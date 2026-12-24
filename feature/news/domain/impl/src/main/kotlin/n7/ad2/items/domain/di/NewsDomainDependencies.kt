package n7.ad2.items.domain.di

import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider

interface NewsDomainDependencies {
    val logger: Logger
    val dispatcher: DispatchersProvider
}
