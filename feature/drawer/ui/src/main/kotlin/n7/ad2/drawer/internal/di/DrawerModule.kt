package n7.ad2.drawer.internal.di

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import dagger.Lazy
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.drawer.internal.data.MenuInfoSourceImpl
import n7.ad2.drawer.internal.data.remote.SettingsApi
import n7.ad2.drawer.internal.survey.GoogleForm
import n7.ad2.drawer.internal.survey.SurveyForm
import n7.ad2.drawer.internal.survey.SurveyPhone
import n7.ad2.drawer.internal.survey.SurveyStore
import n7.ad2.drawer.internal.survey.SurveyStoreImpl
import n7.ad2.drawer.menu.GetMenuInfoUseCase
import n7.ad2.drawer.menu.MenuInfoSource
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.items.domain.usecase.GetItemsUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import okhttp3.OkHttpClient

@dagger.Module
internal object DrawerModule {

    @dagger.Provides
    fun provideSettingsApi(client: Lazy<OkHttpClient>): SettingsApi = SettingsApi.get(client)

    @dagger.Provides
    fun provideMenuInfoSource(impl: MenuInfoSourceImpl): MenuInfoSource = impl

    @dagger.Provides
    fun provideGetMenuInfo(getHeroes: GetHeroesUseCase, getItems: GetItemsUseCase, getNews: GetNewsUseCase, source: MenuInfoSource, logger: Logger, dispatchers: DispatchersProvider) =
        GetMenuInfoUseCase(getHeroes, getItems, getNews, source, dispatchers.IO, log = { logger.log(it) })

    @dagger.Provides
    fun provideSurveyStore(impl: SurveyStoreImpl): SurveyStore = impl

    @dagger.Provides
    fun provideSurveyForm(impl: GoogleForm): SurveyForm = impl

    @dagger.Provides
    fun provideSurveyPhone(application: Application): SurveyPhone {
        val app = application.packageManager.getPackageInfo(application.packageName, 0)
        val isRobot = Settings.System.getString(application.contentResolver, "firebase.test.lab") == "true" ||
            ActivityManager.isUserAMonkey() || ActivityManager.isRunningInUserTestHarness()
        return SurveyPhone("${app.versionName} (${PackageInfoCompat.getLongVersionCode(app)}) · Android ${Build.VERSION.RELEASE}", isRobot)
    }
}
