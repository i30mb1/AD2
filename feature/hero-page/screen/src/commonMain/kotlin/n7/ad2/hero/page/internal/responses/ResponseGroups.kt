package n7.ad2.hero.page.internal.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.hero.page.api.HeroResponse

/** One category of the list: a sticky header and its lines. */
internal class ResponseGroup(val title: String, val items: List<HeroResponse>)

/**
 * The same audio file is reused in several categories, so a row is told apart by its text too.
 * The file name is used instead of [HeroResponse.address], the url turns into a local path after a download.
 */
internal val HeroResponse.key: String get() = "$title|$fileName"

/** List position of the header of group [group], when every group is drawn as a header plus [sizes] lines. */
internal fun headerIndex(sizes: List<Int>, group: Int): Int = sizes.take(group).sumOf { it + 1 }

/** The group that list position [itemIndex] belongs to, the chip of that group is the highlighted one. */
internal fun groupAt(sizes: List<Int>, itemIndex: Int): Int {
    var end = 0
    sizes.forEachIndexed { group, size ->
        end += size + 1
        if (itemIndex < end) return group
    }
    return sizes.lastIndex.coerceAtLeast(0)
}

@Serializable
private class CategoryJson(val category: String = "", val responses: List<ResponseJson> = emptyList())

@Serializable
private class ResponseJson(
    @SerialName("audio_url") val audioUrl: String = "",
    val title: String = "",
    // heroes/sven/minimap.webp or items/blink_dagger/full.webp, core/parser keeps only the ones the app has
    val icons: List<String> = emptyList(),
    val isArcane: Boolean = false,
)

private val lenientJson = Json { ignoreUnknownKeys = true }

/** Reads a responses.json, [savedFiles] are the paths of the lines that are already on the phone. */
internal fun String.toResponseGroups(heroName: String, savedFiles: List<String>): List<ResponseGroup> {
    val saved = savedFiles.associateBy { it.substringAfterLast('/') }
    return lenientJson.decodeFromString<List<CategoryJson>>(this).filter { it.responses.isNotEmpty() }.map { category ->
        ResponseGroup(
            title = category.category,
            items = category.responses.map { response ->
                val fileName = response.audioUrl.substringBeforeLast(".mp3").substringAfterLast("/") + ".mp3"
                val path = saved[fileName]
                HeroResponse(heroName, response.title, response.icons, fileName, isSaved = path != null, address = path ?: response.audioUrl, isArcane = response.isArcane)
            },
        )
    }
}
