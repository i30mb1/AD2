package n7.ad2.items.domain.di

import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import n7.ad2.news.domain.NewsData
import n7.ad2.news.domain.httpGet

interface NewsDomainComponent {

    val getNewsUseCase: GetNewsUseCase
    val getArticleUseCase: GetArticleUseCase
}

fun NewsDomainComponent(dependencies: NewsDomainDependencies): NewsDomainComponent = object : NewsDomainComponent {

    private val data = NewsData(
        httpGet = ::httpGet,
        io = dependencies.dispatcher.IO,
        log = { text -> dependencies.logger.log(text) },
    )

    override val getNewsUseCase = data.getNews

    override val getArticleUseCase = data.getArticle
}
