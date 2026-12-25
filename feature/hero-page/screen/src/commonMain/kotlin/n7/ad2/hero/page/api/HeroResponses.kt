package n7.ad2.hero.page.api

import androidx.compose.runtime.Composable

/** One line a hero says. [address] is in the internet, of a saved one it is the path of its file. */
data class HeroResponse(
    val heroName: String,
    val title: String,
    /** Pictures of the heroes and the items the line is about, they come with the app. */
    val icons: List<String>,
    val fileName: String,
    val isSaved: Boolean,
    val address: String,
    val isArcane: Boolean = false,
)

/** The mp3 files of the lines the player keeps on the phone. */
interface ResponseFiles {

    /** The whole paths of the files of a hero. Blocks. */
    fun saved(heroName: String): List<String>

    /** @return the path of the file, null when the player has stopped it. Fails when the line can not be loaded */
    suspend fun save(response: HeroResponse): String?
}

/** What the open tab asks of the phone, on the main thread. */
interface ResponsesPhone {

    /** One line at a time. [onEnd] is called when it is over, with an error when it can not be played. */
    fun play(address: String, onEnd: (error: Throwable?) -> Unit)
    fun stop()

    /** The played part of the line, from 0 to 1. */
    fun progress(): Float
    fun showError(error: Throwable)

    /** Sends the file to somebody, null where the app does not do it. */
    val share: ((path: String) -> Unit)? get() = null
}

/**
 * The tab with the voice of a hero.
 *
 * @param moreActions what else this phone can do with a line, under the common actions
 */
class HeroResponses(
    val viewModel: ResponsesViewModel,
    val phone: ResponsesPhone,
    val moreActions: @Composable (response: HeroResponse) -> Unit = {},
)
