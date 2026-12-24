package n7.ad2.news.ui.internal.screen.news

import n7.ad2.database_guides.internal.model.NewsDB
import n7.ad2.items.domain.model.News

internal fun News.toDB() = NewsDB(
    title = title,
    urlImage = urlImage,
    loadedFromPage = loadedFromPage,
    href = articleUrl,
    date = date,
    source = source,
    author = author,
    isOfficial = isOfficial,
)

internal fun NewsDB.toNews() = News(
    title = title,
    urlImage = urlImage,
    loadedFromPage = loadedFromPage,
    articleUrl = href,
    date = date,
    source = source,
    author = author,
    isOfficial = isOfficial,
)
