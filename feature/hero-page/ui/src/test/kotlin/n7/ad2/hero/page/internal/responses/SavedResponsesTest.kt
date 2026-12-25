package n7.ad2.hero.page.internal.responses

import android.app.Application
import android.app.DownloadManager
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import n7.ad2.hero.page.api.HeroResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDownloadManager

/** The players have files there already: the folder may not change. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SavedResponsesTest {

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val downloads = shadowOf(application.getSystemService<DownloadManager>()!!)
    private val folder = File(application.getExternalFilesDir("Ringtones"), "Anti-Mage")
    private val files = SavedResponses(application, Dispatchers.Unconfined)
    private val response = HeroResponse("Anti-Mage", "I am here", emptyList(), "am_01.mp3", isSaved = false, address = "https://wiki/am_01.mp3/revision/latest?cb=1")

    private fun request(): ShadowDownloadManager.ShadowRequest = shadowOf(downloads.getRequest(FIRST))

    /** The system tells about every change, the clock of the test stands still. */
    private fun changed() = application.contentResolver.notifyChange("content://downloads/all_downloads/$FIRST".toUri(), null)

    private fun end(status: Int) {
        request().setStatus(status)
        changed()
    }

    @Test
    fun `the lines saved before are found by the name of the hero`() {
        folder.mkdirs()
        File(folder, "am_02.mp3").writeText("sound")

        assertEquals(listOf(File(folder, "am_02.mp3")), files.saved("Anti-Mage").map(::File))
        assertEquals(emptyList<String>(), files.saved("Axe"))
    }

    @Test
    fun `the system loads a line into the folder of the hero`() = runBlocking {
        val path = async(Dispatchers.Unconfined) { files.save(response) }
        assertEquals(File(folder, "am_01.mp3"), File(request().destination.path!!))
        assertEquals("I am here", request().title)
        assertTrue(path.isActive)

        end(DownloadManager.STATUS_SUCCESSFUL)

        assertTrue(path.isCompleted)
        assertEquals(File(folder, "am_01.mp3").path, path.await())
    }

    @Test
    fun `a line that is not loaded is an error with the code of the system`() = runBlocking {
        val error = async(Dispatchers.Unconfined) { runCatching { files.save(response) }.exceptionOrNull() }

        end(DownloadManager.STATUS_FAILED)

        assertTrue(error.isCompleted)
        assertTrue(error.await()?.message.orEmpty().startsWith("Download Error Code = "))
    }

    @Test
    fun `a download the player has cancelled ends without a file`() = runBlocking {
        val path = async(Dispatchers.Unconfined) { files.save(response) }

        application.getSystemService<DownloadManager>()!!.remove(FIRST)
        changed()

        assertTrue(path.isCompleted)
        assertNull(path.await())
    }

    private companion object {
        /** The number the system of the test gives to the first download. */
        const val FIRST = 0L
    }
}
