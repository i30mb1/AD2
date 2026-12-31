package n7.ad2.items.domain.di

import android.app.Application
import n7.ad2.AppInformation
import n7.ad2.coroutines.DispatchersProvider

interface NewsDomainDependencies {
    val application: Application
    val appInformation: AppInformation
    val dispatcher: DispatchersProvider
}
