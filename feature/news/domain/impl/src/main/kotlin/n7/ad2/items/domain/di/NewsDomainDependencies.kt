package n7.ad2.items.domain.di

import n7.ad2.coroutines.DispatchersProvider

interface NewsDomainDependencies {
    val dispatcher: DispatchersProvider
}
