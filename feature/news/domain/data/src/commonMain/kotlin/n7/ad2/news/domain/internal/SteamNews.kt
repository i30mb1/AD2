package n7.ad2.news.domain.internal

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class SteamAnswer(val appnews: SteamNews)

@Serializable
internal data class SteamNews(val newsitems: List<SteamPost>)

/** [date] is unix seconds. */
@Serializable
internal data class SteamPost(
    val title: String = "",
    val url: String = "",
    val author: String = "",
    val contents: String = "",
    val feedlabel: String = "",
    val feedname: String = "",
    val date: Long = 0,
    @SerialName("feed_type") val feedType: Int = 0,
) {
    /** Valve's own announcements are BBCode, posts of the press are html. */
    val isOfficial get() = feedType == 1
}

internal const val STEAM_NEWS_URL = "https://api.steampowered.com/ISteamNews/GetNewsForApp/v2/?appid=570"
internal const val STEAM_CLAN_IMAGE = "https://clan.cloudflare.steamstatic.com/images"

private val json = Json {
    ignoreUnknownKeys = true
    // a number instead of a text or a null must not lose the whole page
    isLenient = true
    coerceInputValues = true
}

internal fun parseSteamPosts(answer: String): List<SteamPost> = json.decodeFromString<SteamAnswer>(answer).appnews.newsitems
