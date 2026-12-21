package n7.ad2.companion.internal.di

import android.app.Application
import java.io.File
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.engine.MatchTracker
import n7.ad2.companion.engine.ResourceCatalog
import n7.ad2.companion.engine.dotaMap
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.companion.internal.DotaLink
import n7.ad2.companion.internal.ServerLink
import n7.ad2.companion.internal.data.CompanionStore
import n7.ad2.companion.internal.data.MatchRecorder
import n7.ad2.companion.internal.data.MatchStore
import n7.ad2.companion.internal.data.ReplayStore
import n7.ad2.coroutines.DispatchersProvider

@dagger.Module
internal object CompanionModule {

    /** One for the whole app: it is read from a file once. */
    private val catalog: Catalog = ResourceCatalog()

    @dagger.Provides
    fun provideCatalog(): Catalog = catalog

    @dagger.Provides
    fun provideMatchTracker(catalog: Catalog, store: CompanionStore): MatchTracker =
        MatchTracker(catalog, dotaMap, store.owner, store.picked, lastSignalId = (System.currentTimeMillis() / 1000).toInt())

    @dagger.Provides
    fun provideDotaLink(store: CompanionStore, dispatchers: DispatchersProvider): DotaLink = ServerLink(dispatchers.IO, store.token)

    @dagger.Provides
    fun provideMatchStore(application: Application): MatchStore = MatchStore(File(application.filesDir, "companion/matches.json"))

    @dagger.Provides
    fun provideReplayStore(application: Application): ReplayStore = ReplayStore(File(application.filesDir, "companion/replays"))

    @dagger.Provides
    fun provideMatchRecorder(application: Application): MatchRecorder = MatchRecorder(File(application.filesDir, "companion/records"))

    @dagger.Provides
    fun provideClock(): CompanionViewModel.Clock = CompanionViewModel.Clock(System::currentTimeMillis)
}
