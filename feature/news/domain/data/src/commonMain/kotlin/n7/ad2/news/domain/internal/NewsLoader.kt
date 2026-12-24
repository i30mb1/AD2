package n7.ad2.news.domain.internal

import n7.ad2.items.domain.model.News

/**
 * Article images aren't a first-class field, so we pull the first image URL out of the post body (expanding Steam's
 * {STEAM_CLAN_IMAGE} token) and fall back to the Dota 2 header capsule when a post has none.
 */
internal class NewsLoader(private val httpGet: suspend (url: String) -> String) {

    // the api has no pages, only how many of the newest posts to give
    suspend fun posts(page: Int): List<SteamPost> = parseSteamPosts(httpGet("$STEAM_NEWS_URL&count=${page * PAGE_SIZE}"))

    fun page(posts: List<SteamPost>, page: Int): List<News> = posts
        .drop((page - 1) * PAGE_SIZE)
        .take(PAGE_SIZE)
        .map { post ->
            News(
                title = post.title,
                urlImage = imageFrom(post.contents),
                loadedFromPage = page,
                articleUrl = post.url,
                date = post.date,
                source = if (post.isOfficial) OFFICIAL_SOURCE else sourceFrom(post.feedlabel, post.feedname),
                author = post.author,
                isOfficial = post.isOfficial,
            )
        }

    // press feeds are labeled like "PlayGround.ru - Компьютерные игры", the site name is enough
    private fun sourceFrom(feedLabel: String, feedName: String): String =
        feedLabel.substringBefore(" - ").trim().ifBlank { feedName }

    private fun imageFrom(contents: String): String {
        val expanded = contents.replace("{STEAM_CLAN_IMAGE}", STEAM_CLAN_IMAGE)
        return IMAGE_REGEX.find(expanded)?.value ?: DOTA_HEADER_IMAGE
    }

    private companion object {
        const val PAGE_SIZE = 15
        const val OFFICIAL_SOURCE = "Valve"
        const val DOTA_HEADER_IMAGE = "https://cdn.cloudflare.steamstatic.com/steam/apps/570/header.jpg"
        val IMAGE_REGEX = Regex("""https?://[^\s\]"']+\.(?:jpg|jpeg|png|gif)""", RegexOption.IGNORE_CASE)
    }
}
