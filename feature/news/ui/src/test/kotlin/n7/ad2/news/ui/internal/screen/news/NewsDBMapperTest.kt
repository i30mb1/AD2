package n7.ad2.news.ui.internal.screen.news

import n7.ad2.database_guides.internal.model.NewsDB
import org.junit.Assert.assertEquals
import org.junit.Test

class NewsDBMapperTest {

    @Test
    fun `a post comes out of the database as it went in`() {
        val saved = NewsDB(0, "7.42", "https://a/b.png", 2, "https://steam/1", 1_796_687_563, "Valve", "flynnch", isOfficial = true)
        assertEquals(saved, saved.toNews().toDB())
    }
}
