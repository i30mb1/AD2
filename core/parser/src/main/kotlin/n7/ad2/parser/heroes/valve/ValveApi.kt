package n7.ad2.parser.heroes.valve

import java.io.File
import n7.ad2.parser.LocaleHeroes
import n7.ad2.parser.assetsDatabase
import org.json.simple.JSONArray
import org.json.simple.JSONObject

/** Official Dota 2 datafeed, the same data dota2.com/heroes is built from. */
internal object ValveApi {

    private const val ABILITY_IMAGE_URL = "https://cdn.cloudflare.steamstatic.com/apps/dota2/images/dota_react/abilities/%s.png"
    private const val INNATE_IMAGE_URL = "https://cdn.cloudflare.steamstatic.com/apps/dota2/images/dota_react/icons/innate_icon.png"
    private const val HERO_IMAGE_URL = "https://cdn.cloudflare.steamstatic.com/apps/dota2/images/dota_react/heroes/%s.png"
    private const val HERO_ICON_URL = "https://cdn.cloudflare.steamstatic.com/apps/dota2/images/dota_react/heroes/icons/%s.png"
    private const val HERO_KEY_PREFIX = "npc_dota_hero_"
    const val INNATE_IMAGE_NAME = "innate_icon"

    /** [key] is the game's name, e.g. npc_dota_hero_kez, [attribute] is the primary attribute, 0 strength … 3 universal. */
    internal class HeroListItem(val id: Long, val name: String, val key: String, val attribute: Int) {
        val folderName: String = name.replace(" ", "_").lowercase()
    }

    fun heroArtUrl(hero: HeroListItem): String = HERO_IMAGE_URL.format(hero.key.removePrefix(HERO_KEY_PREFIX))

    fun heroIconUrl(hero: HeroListItem): String = HERO_ICON_URL.format(hero.key.removePrefix(HERO_KEY_PREFIX))

    /** A hero new to the app gets the pictures every hero folder has: `full.webp` for lists and pages, `minimap.webp` for small icons. */
    fun saveHeroImages(hero: HeroListItem) {
        val folder = File(assetsDatabase, "heroes/${hero.folderName}")
        saveImage(heroArtUrl(hero), File(folder, "full.webp"))
        saveImage(heroIconUrl(hero), File(folder, "minimap.webp"))
    }

    private val LocaleHeroes.language: String
        get() = when (this) {
            LocaleHeroes.RU -> "russian"
            LocaleHeroes.EN -> "english"
        }

    fun heroList(): List<HeroListItem> {
        val heroes = ValveHttp.json("${ValveHttp.DATAFEED}/herolist?language=english").path("result", "data", "heroes") as JSONArray
        return heroes.filterIsInstance<JSONObject>()
            .map { HeroListItem((it["id"] as Number).toLong(), it["name_english_loc"] as String, it["name"] as String, (it["primary_attr"] as Number).toInt()) }
            .sortedBy { it.name }
    }

    class Name(val id: Long, val key: String, val name: String)

    /** What the game calls the things of [list] (herolist, itemlist, abilitylist), they lie in its [field]. */
    fun names(list: String, field: String, locale: LocaleHeroes): List<Name> {
        val names = ValveHttp.json("${ValveHttp.DATAFEED}/$list?language=${locale.language}").path("result", "data", field) as JSONArray
        return names.filterIsInstance<JSONObject>().map { Name((it["id"] as Number).toLong(), it["name"] as String, it["name_loc"] as String) }
    }

    fun heroData(id: Long, locale: LocaleHeroes): JSONObject {
        val heroes = ValveHttp.json("${ValveHttp.DATAFEED}/herodata?language=${locale.language}&hero_id=$id").path("result", "data", "heroes") as JSONArray
        return heroes.firstOrNull() as? JSONObject ?: error("no data for hero $id")
    }

    fun saveAbilityImage(abilityKey: String) = saveImage(ABILITY_IMAGE_URL.format(abilityKey), abilityImage(abilityKey))

    /** Innate abilities without an own icon use this one, as the game does. */
    fun saveInnateImage() = saveImage(INNATE_IMAGE_URL, abilityImage(INNATE_IMAGE_NAME))

    private fun abilityImage(name: String) = File(assetsDatabase, "images/abilities/$name.webp")

    class Patch(val name: String, val timestamp: Long)

    /** Newest first. */
    val patches: List<Patch> by lazy {
        val list = ValveHttp.json("${ValveHttp.DATAFEED}/patchnoteslist?language=english")["patches"] as JSONArray
        list.filterIsInstance<JSONObject>()
            .map { Patch(it["patch_number"] as String, (it["patch_timestamp"] as Number).toLong()) }
            .sortedByDescending { it.timestamp }
    }

    private val patchNotesCache = mutableMapOf<Pair<String, LocaleHeroes>, JSONObject>()

    fun patchNotes(patch: String, locale: LocaleHeroes): JSONObject = patchNotesCache.getOrPut(patch to locale) {
        ValveHttp.json("${ValveHttp.DATAFEED}/patchnotes?version=$patch&language=${locale.language}")
    }

    /** Downloads the picture once and stores it as [webp] (ffmpeg) to keep the assets small, png data otherwise. */
    private fun saveImage(url: String, webp: File) {
        if (webp.exists() && webp.length() > 0) return
        webp.parentFile.mkdirs()

        val png = File(webp.parentFile, webp.nameWithoutExtension + ".png").apply { writeBytes(ValveHttp.bytes(url)) }
        if (toWebp(png, webp)) {
            png.delete()
        } else {
            webp.delete()
            png.renameTo(webp) // Android decodes by content, not by extension
            println("  [image] ffmpeg is not available, ${webp.name} stored as png data")
        }
    }
}
