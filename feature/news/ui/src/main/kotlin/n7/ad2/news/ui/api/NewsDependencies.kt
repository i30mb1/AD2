package n7.ad2.news.ui.api

import n7.ad2.app.logger.Logger
import n7.ad2.apppreference.Preference
import n7.ad2.dagger.Dependencies
import n7.ad2.database_guides.api.AppDatabase
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase
import n7.ad2.navigator.Navigator

interface NewsDependencies : Dependencies {
    val logger: Logger
    val preference: Preference
    val appDatabase: AppDatabase
    val getNewsUseCase: GetNewsUseCase
    val getArticleUseCase: GetArticleUseCase
    val getPatchesUseCase: GetPatchesUseCase
    val getPatchUseCase: GetPatchUseCase
    val getLatestPatchUseCase: GetLatestPatchUseCase
    val navigator: Navigator
}
