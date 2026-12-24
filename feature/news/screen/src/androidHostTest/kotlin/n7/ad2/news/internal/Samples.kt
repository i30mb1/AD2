package n7.ad2.news.internal

import n7.ad2.items.domain.model.News

internal fun post(number: Int, isOfficial: Boolean = false) =
    News("Post $number", urlImage = "", loadedFromPage = 1, articleUrl = "https://steam/$number", date = 0, source = "PCGamesN", author = "", isOfficial = isOfficial)
