package n7.ad2.ios

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import n7.ad2.companion.api.BadAnswer
import n7.ad2.core.ui.SoundPlayer
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.api.gamesFactory
import n7.ad2.hero.page.api.responseFiles as documents
import n7.ad2.hero.page.api.responsesPhone as replies
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.sections.api.SectionsPhone
import n7.ad2.streams.api.streamPlayer as newPlayer
import n7.ad2.streams.api.streamsPhone
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSLog
import platform.Foundation.NSURL
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURLRequestUseProtocolCachePolicy
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setValue
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/** @param window the screen of the app, a sheet of the system is shown over it */
internal class Phone(private val window: () -> UIViewController?) : SectionsPhone {

    private val settings = NSUserDefaults.standardUserDefaults
    private val scope: CoroutineScope = MainScope()
    private val sound = SoundPlayer()
    private var soundJob: Job? = null

    override val io: CoroutineDispatcher = Dispatchers.IO

    override val language: String
        get() = if ((NSBundle.mainBundle.preferredLocalizations.firstOrNull() as? String)?.startsWith("ru") == true) "ru" else "en"

    override val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""

    override var section: String?
        get() = settings.stringForKey(SECTION)
        set(value) = settings.setObject(value, SECTION)

    override var newsSeenAt: Long?
        get() = (settings.objectForKey(NEWS_SEEN_AT) as? NSNumber)?.longLongValue
        set(value) = settings.setObject(value?.let { NSNumber(longLong = it) }, NEWS_SEEN_AT)

    override var isMatchOpened: Boolean
        get() = settings.boolForKey(MATCH_OPENED)
        set(value) = settings.setBool(value, MATCH_OPENED)

    override val usage = deviceUsage()

    // ---- files and the internet

    /** iosApp/copy-files.sh puts them there. */
    private fun file(path: String): Path = "${NSBundle.mainBundle.resourcePath}/assets/$path".toPath()

    override fun read(path: String): String = FileSystem.SYSTEM.read(file(path)) { readUtf8() }

    override fun has(path: String): Boolean = FileSystem.SYSTEM.exists(file(path))

    // the address changes with an update of the app
    override val cacheFolder get() = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String

    override suspend fun load(url: String, userAgent: String?): String = load(url, userAgent, NSURLSession.sharedSession)

    /** The address tells about the player: the system must not keep it in its cache with the answer. */
    suspend fun loadUnkept(url: String): String = load(url, userAgent = null, unkept)

    private val unkept by lazy { NSURLSession.sessionWithConfiguration(NSURLSessionConfiguration.ephemeralSessionConfiguration) }

    private suspend fun load(url: String, userAgent: String?, session: NSURLSession): String = suspendCancellableCoroutine { answer ->
        val address = NSURL.URLWithString(url) ?: throw IOException("a broken address $url")
        val request = NSMutableURLRequest(address, NSURLRequestUseProtocolCachePolicy, TIMEOUT)
        userAgent?.let { request.setValue(it, forHTTPHeaderField = "User-Agent") }
        val task = session.dataTaskWithRequest(request) { data, response, error ->
            val code = (response as? NSHTTPURLResponse)?.statusCode?.toInt()
            when {
                error != null -> answer.resumeWithException(IOException(error.localizedDescription))
                data == null || code != OK -> answer.resumeWithException(BadAnswer(code ?: 0, address.host))
                else -> answer.resume(data.toByteString().utf8())
            }
        }
        answer.invokeOnCancellation { task.cancel() }
        task.resume()
    }

    // ---- the sound of an ability

    override fun play(url: String, onEnd: () -> Unit) {
        soundJob?.cancel()
        soundJob = scope.launch { if (sound.prepare(url)) sound.play(onEnd) else onEnd() }
    }

    override fun stop() {
        soundJob?.cancel()
        sound.release()
    }

    // ---- the replies and the streams

    override val responseFiles = documents()
    override val responsesPhone = replies(window)
    override val streams = streamsPhone()
    override fun streamPlayer() = newPlayer()

    // ---- the rest

    override fun share(text: String) {
        val window = window() ?: return
        val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        // on a wide screen it is a bubble and must know where it comes from
        sheet.popoverPresentationController?.sourceView = window.view
        window.presentViewController(sheet, animated = true, completion = null)
    }

    /** The text is the format itself: Kotlin gives a text after it as a C string, "%@" waits for an object and the app falls. */
    override fun log(text: String) = NSLog(text.replace("%", "%%"))

    override fun games(getHeroes: GetHeroesUseCase, getHeroByName: GetHeroByNameUseCase, getHeroDescription: GetHeroDescriptionUseCase): GamesFactory =
        gamesFactory(getHeroes, getHeroByName, getHeroDescription) { language }

    private companion object {
        const val SECTION = "section"
        const val NEWS_SEEN_AT = "news_seen_at"
        const val MATCH_OPENED = "companion_opened"
        const val TIMEOUT = 20.0
        const val OK = 200
    }
}
