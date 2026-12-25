package n7.ad2.hero.page.internal.responses

import android.app.Application
import android.app.DownloadManager
import android.database.ContentObserver
import android.os.Environment
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.api.ResponseFiles

/** The saved lines are in the own folder of the app: Ringtones/<hero>. The system loads them, a closed page does not stop it. */
internal class SavedResponses(private val application: Application, private val io: CoroutineDispatcher) : ResponseFiles {

    private val downloads: DownloadManager = application.getSystemService()!!

    override fun saved(heroName: String): List<String> =
        application.getExternalFilesDir(Environment.DIRECTORY_RINGTONES + File.separator + heroName)?.listFiles().orEmpty().map { it.invariantSeparatorsPath }

    override suspend fun save(response: HeroResponse): String? = withContext(io) {
        val path = response.heroName + File.separator + response.fileName
        val request = DownloadManager.Request(response.address.toUri())
            .setAllowedOverMetered(true)
            .setTitle(response.title)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(application, Environment.DIRECTORY_RINGTONES, path)
        request.allowScanningByMediaScanner()
        if (isLoaded(downloads.enqueue(request))) File(application.getExternalFilesDir(Environment.DIRECTORY_RINGTONES), path).path else null
    }

    /** Waits for the end of the download. False: it is gone, the player has cancelled it in the notification. */
    private suspend fun isLoaded(id: Long): Boolean {
        val changes = Channel<Unit>(Channel.CONFLATED)
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                changes.trySend(Unit)
            }
        }
        application.contentResolver.registerContentObserver("content://downloads/all_downloads/$id".toUri(), false, observer)
        try {
            while (true) {
                downloads.query(DownloadManager.Query().setFilterById(id)).use { row ->
                    if (!row.moveToFirst()) return false
                    when (row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                        DownloadManager.STATUS_SUCCESSFUL -> return true
                        DownloadManager.STATUS_FAILED -> throw Throwable("Download Error Code = ${row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))}")
                    }
                }
                // not every phone tells about every change
                withTimeoutOrNull(CHECK) { changes.receive() }
            }
        } finally {
            application.contentResolver.unregisterContentObserver(observer)
        }
    }

    private companion object {
        val CHECK = 3.seconds
    }
}
