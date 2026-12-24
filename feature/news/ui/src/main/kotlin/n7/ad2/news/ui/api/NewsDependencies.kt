package n7.ad2.news.ui.api

import n7.ad2.app.logger.Logger
import n7.ad2.apppreference.Preference
import n7.ad2.dagger.Dependencies
import n7.ad2.database_guides.api.AppDatabase
import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase

interface NewsDependencies : Dependencies {
    val logger: Logger
    val preference: Preference
    val appDatabase: AppDatabase
    val getNewsUseCase: GetNewsUseCase
    val getArticleUseCase: GetArticleUseCase
}
