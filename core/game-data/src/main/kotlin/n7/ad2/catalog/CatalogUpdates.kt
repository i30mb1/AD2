package n7.ad2.catalog

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.IOException
import java.net.URL
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import n7.ad2.core.game.data.R

private const val JOB = "ad2-catalog-v1"
private const val BASE = "https://github.com/i30mb1/AD2/releases/download/catalog-v1/"

data class CatalogStatus(
    val available: Boolean = false,
    val patch: String? = null,
    val bytes: Long = 0,
    val pending: Boolean = false,
    val lastCheck: Long = 0,
    val automatic: Boolean = true,
    val wifiOnly: Boolean = false,
    val checking: Boolean = false,
    val failed: Boolean = false,
)

object CatalogUpdates {
    private val state = MutableStateFlow(CatalogStatus())
    val status = state.asStateFlow()
    private val lock = Mutex()
    private var store: CatalogStore? = null
    private fun prefs(context: Context) = context.getSharedPreferences(JOB, Context.MODE_PRIVATE)

    fun start(context: Context) {
        val encoded = context.getString(R.string.catalog_public_key)
        if (encoded.isBlank()) return
        val key = runCatching {
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(encoded)))
        }.getOrElse {
            android.util.Log.e("Catalog", "Invalid publisher key", it)
            return
        }
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        val storage = CatalogStore(context.noBackupFilesDir.resolve(JOB), key, version)
        store = storage
        val snapshot = storage.current()
        GameData.start(snapshot)
        val prefs = prefs(context)
        state.value = CatalogStatus(
            available = true,
            automatic = prefs.getBoolean("auto", true),
            wifiOnly = prefs.getBoolean("wifi", false),
            lastCheck = prefs.getLong("checked", 0),
        ).show(snapshot)
        schedule(context)
    }

    private fun CatalogStatus.show(snapshot: Snapshot?) = copy(
        patch = snapshot?.manifest?.patch,
        bytes = snapshot?.manifest?.let { it.data.bytes + it.images.bytes } ?: 0,
        pending = snapshot != GameData.active,
    )

    fun configure(context: Context, automatic: Boolean, wifiOnly: Boolean) {
        prefs(context).edit().putBoolean("auto", automatic).putBoolean("wifi", wifiOnly).apply()
        state.update { it.copy(automatic = automatic, wifiOnly = wifiOnly) }
        schedule(context)
    }

    private fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        if (!state.value.automatic) {
            manager.cancelUniqueWork(JOB)
            return
        }
        val network = if (state.value.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val job = PeriodicWorkRequestBuilder<CatalogWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).setRequiresStorageNotLow(true).build())
            .build()
        manager.enqueueUniquePeriodicWork(JOB, ExistingPeriodicWorkPolicy.UPDATE, job)
    }

    suspend fun restore(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            configure(context, false, state.value.wifiOnly)
            try {
                store?.restore()
                store?.prune(GameData.active)
                state.update { it.show(null).copy(failed = false) }
            } catch (e: IOException) {
                android.util.Log.w("Catalog", "Restore failed", e)
                state.update { it.copy(failed = true) }
            }
        }
    }

    suspend fun check(context: Context, automatic: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val storage = store ?: return@withLock true
            if (automatic && !state.value.automatic) return@withLock true
            if (state.value.wifiOnly) {
                val network = context.getSystemService(ConnectivityManager::class.java)
                if (network.getNetworkCapabilities(network.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) {
                    if (!automatic) state.update { it.copy(failed = true) }
                    return@withLock false
                }
            }
            state.update { it.copy(checking = true, failed = false) }
            try {
                storage.prune(GameData.active)
                val latest = storage.update { file ->
                    val connection = URL(BASE + file).openConnection() as HttpsURLConnection
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 30_000
                    connection.useCaches = false
                    if (connection.responseCode != 200) {
                        connection.disconnect()
                        throw IOException("Failed to fetch catalog")
                    }
                    connection.inputStream
                }
                val now = System.currentTimeMillis()
                prefs(context).edit().putLong("checked", now).apply()
                state.update { it.show(latest).copy(lastCheck = now) }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Catalog", "Update rejected", e)
                state.update { it.copy(failed = true) }
                false
            } finally {
                state.update { it.copy(checking = false) }
            }
        }
    }
}

class CatalogWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result =
        when {
            CatalogUpdates.check(applicationContext, automatic = true) -> Result.success()
            runAttemptCount < 2 -> Result.retry()
            else -> Result.failure()
        }
}
