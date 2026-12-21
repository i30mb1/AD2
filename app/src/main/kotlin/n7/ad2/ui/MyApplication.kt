package n7.ad2.ui

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.map.Mapper
import coil.request.Options
import n7.ad2.AppInformation
import n7.ad2.android.DependenciesMap
import n7.ad2.android.HasDependencies
import n7.ad2.app.logger.Logger
import n7.ad2.catalog.CatalogUpdates
import n7.ad2.catalog.GameData
import n7.ad2.di.ApplicationComponent
import n7.ad2.di.DaggerComponentProvider
import n7.ad2.init.Initializer
import n7.ad2.ktx.lazyUnsafe
import java.io.File
import javax.inject.Inject

// https://medium.com/bumble-tech/how-we-achieved-a-6x-reduction-of-anrs-part-2-fixing-anrs-24fedf9a973f
// “Code never lies, comments sometimes do” — Ron Jeffries
class MyApplication(factory: ApplicationComponent.Factory? = null) :
    Application(),
    DaggerComponentProvider,
    ImageLoaderFactory,
    HasDependencies {

    @Inject override lateinit var dependenciesMap: DependenciesMap

    override val component: ApplicationComponent by lazyUnsafe {
        factory?.create(this) ?: n7.ad2.di.DaggerApplicationComponent.factory().create(this)
    }

    override fun onCreate() {
        component.inject(this)
        super.onCreate()
        CatalogUpdates.start(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(CatalogImages) }
        .build()

    // All existing file:///android_asset/ models share this lookup, including quiz and guide artwork.
    private object CatalogImages : Mapper<String, File> {
        override fun map(data: String, options: Options): File? =
            if (data.startsWith("file:///android_asset/")) GameData.image(data.removePrefix("file:///android_asset/")) else null
    }

    @Inject
    fun init(initializers: Set<@JvmSuppressWildcards Initializer>, logger: Logger, appInformation: AppInformation) {
        initializers.forEach { initializer -> initializer.init(this, logger, appInformation) }
    }
}
