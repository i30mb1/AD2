package n7.ad2.news.api

import n7.ad2.items.domain.model.News
import n7.ad2.news.internal.formatShortNewsDate

/**
 * A post in the list. [id] is for the one who opens it: the row of the database on Android, the address on the iPhone.
 * [date] is already formatted for the list, empty for news saved before dates were stored.
 */
data class NewsVO(val id: String, val title: String, val imageUrl: String, val source: String, val date: String, val isOfficial: Boolean)

enum class NewsFilter { ALL, OFFICIAL, PRESS }

fun News.toVO(id: String) = NewsVO(id, title, urlImage, source, formatShortNewsDate(date), isOfficial)
