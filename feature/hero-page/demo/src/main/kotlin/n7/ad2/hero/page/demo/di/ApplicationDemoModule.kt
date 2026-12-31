package n7.ad2.hero.page.demo.di

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import n7.ad2.AppInformation
import n7.ad2.AppLocale
import n7.ad2.app.logger.Logger
import n7.ad2.common.application.BaseApplicationModule
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.navigator.Navigator

@dagger.Module(
    includes = [
        BaseApplicationModule::class,
    ],
)
internal interface ApplicationDemoModule {

    companion object {

        @dagger.Provides
        fun navigator(): Navigator = Navigator.empty()

        @dagger.Provides
        fun provideLogger(): Logger = Logger()

        // the page of a patch is not in this demo, so no hero leads to it
        @dagger.Provides
        fun provideGetLatestPatchUseCase(): GetLatestPatchUseCase = object : GetLatestPatchUseCase {
            override fun invoke(): Flow<Patch> = emptyFlow()
        }

        @dagger.Provides
        fun provideAppInformation(): AppInformation = object : AppInformation {
            override val isDebug: Boolean = true
            // the phone's language, like the app does: descriptions come in it, the rest of the screen already does
            override val appLocale: AppLocale = if (java.util.Locale.getDefault().language == "ru") AppLocale.Russian else AppLocale.English
            override val appVersion: String = "1"
            override val isNightMode: Boolean = false
        }
    }
}
