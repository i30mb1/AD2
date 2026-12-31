package n7.ad2.hero.page.api

import android.app.Application
import n7.ad2.AppInformation
import n7.ad2.Resources
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.dagger.Dependencies
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.navigator.Navigator

interface HeroPageDependencies : Dependencies {
    val application: Application
    val logger: Logger
    val dispatchersProvider: DispatchersProvider
    val appInformation: AppInformation
    val resources: Resources
    val getGuideForHeroUseCase: GetGuideForHeroUseCase
    val getHeroDescriptionUseCase: GetHeroDescriptionUseCase
    val getMatchupsUseCase: GetMatchupsUseCase
    val getLatestPatchUseCase: GetLatestPatchUseCase
    val navigator: Navigator
}
