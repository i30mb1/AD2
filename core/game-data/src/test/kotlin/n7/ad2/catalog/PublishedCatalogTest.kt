package n7.ad2.catalog

import java.io.File
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PublishedCatalogTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun installRealPublisherOutputAndReopenOffline() {
        val path = System.getProperty("catalog.fixture")
        assumeTrue("Run with -PcatalogFixture=build/catalog-test", path != null)
        val distribution = File(path!!)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(distribution.resolve("test-public.der").readBytes()))
        val store = CatalogStore(folder.root, key, 1021)
        val installed = store.update { distribution.resolve(it).inputStream() }
        val reopened = CatalogStore(folder.root, key, 1021).current()!!
        assertEquals(installed, reopened)
        assertTrue(reopened.data.resolve("heroes").listFiles()!!.count { it.isDirectory } >= 120)
        assertTrue(reopened.data.resolve("items").listFiles()!!.count { it.isDirectory } >= 180)
        assertTrue(reopened.images.resolve("heroes/kez/full.webp").length() > 0)
        GameData.start(reopened)
        try {
            assertEquals(reopened.images.resolve("heroes/kez/full.webp"), GameData.image("heroes/kez/full.webp"))
            assertNull(GameData.image("heroes/../current"))
            assertNull(GameData.image("items/names.json"))
        } finally {
            GameData.start(null)
        }
        store.update {
            assertEquals("manifest.json", it)
            distribution.resolve(it).inputStream()
        }
    }
}
