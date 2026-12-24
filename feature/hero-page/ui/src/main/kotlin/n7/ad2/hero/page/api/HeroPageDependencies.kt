package n7.ad2.hero.page.api

import android.app.Application
import n7.ad2.AppInformation
import n7.ad2.Resources
import n7.ad2.app.logger.Logger
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.dagger.Dependencies
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import n7.ad2.navigator.Navigator
import n7.ad2.spanparser.SpanParser

interface HeroPageDependencies : Dependencies {
    val application: Application
    val navigator: Navigator
    val logger: Logger
    val dispatchersProvider: DispatchersProvider
    val appInformation: AppInformation
    val resources: Resources
    val spanParser: SpanParser
    val getHeroByNameUseCase: GetHeroByNameUseCase
    val getGuideForHeroUseCase: GetGuideForHeroUseCase
    val getHeroDescriptionUseCase: GetHeroDescriptionUseCase
    val getMatchupsUseCase: GetMatchupsUseCase
}
