package n7.ad2.news.domain.internal

import org.junit.Assert.assertEquals
import org.junit.Test

/** Posts as Steam gave them. What they turn into was written down with jsoup, which the app had before. */
class SteamPostsTest {

    private fun file(name: String): String = checkNotNull(javaClass.getResource("/$name")).readText()

    @Test
    fun `real posts are cut into the same blocks as before`() {
        val actual = parseSteamPosts(file("steam_posts.json")).flatMap { post ->
            listOf("# ${post.title}") + ArticleHtmlParser.parse(post.html()).map { it.toString().replace("\n", "\\n") }
        }
        assertEquals(file("steam_posts_blocks.txt").trim().lines().joinToString("\n"), actual.joinToString("\n"))
    }

    @Test
    fun `a post without some of the fields is still a post`() {
        val post = parseSteamPosts("""{"appnews":{"newsitems":[{"title":"Patch","author":null,"unknown":[1]}],"count":1}}""").single()
        assertEquals(SteamPost(title = "Patch"), post)
    }

    @Test
    fun `numbers written as texts and texts written as numbers are read`() {
        val post = parseSteamPosts("""{"appnews":{"newsitems":[{"title":742,"date":"1796687563","feed_type":"1"}]}}""").single()
        assertEquals(SteamPost(title = "742", date = 1_796_687_563, feedType = 1), post)
    }
}
