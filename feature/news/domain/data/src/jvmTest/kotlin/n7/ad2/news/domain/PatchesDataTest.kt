package n7.ad2.news.domain

import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchMark
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.usecase.changing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val PATCHES = "https://www.dota2.com/datafeed/patchnoteslist?language=russian"
private const val PATCH = "https://www.dota2.com/datafeed/patchnotes?version=7.42a&language=russian"

/** The answers are pieces of the real ones, the files are the ones of the app. */
class PatchesDataTest {

    @get:Rule val folder = TemporaryFolder()

    private val assets = File("../../../../core/database/src/main/assets")
    private val asked = mutableListOf<String>()
    private var language = "ru"
    private var late: Pair<String, CompletableDeferred<Unit>>? = null
    private val answers = mutableMapOf(PATCHES to file("patches.json"), PATCH to file("patch_7.42a_ru.json"))

    private fun file(name: String): String = checkNotNull(javaClass.getResource("/$name")).readText()

    private fun data() = PatchesData(
        httpGet = { url ->
            asked += url
            late?.let { (slow, answered) -> if (url == slow) answered.await() }
            answers[url] ?: throw IOException("no internet")
        },
        readAsset = { File(assets, it).readText() },
        hasAsset = { File(assets, it).exists() },
        folder = "${folder.root}/patches",
        language = { language },
        io = Dispatchers.Unconfined,
    )

    private fun <T> Flow<T>.all(): List<T> = runBlocking { toList() }

    private fun patch(version: String, file: String): Patch {
        answers["https://www.dota2.com/datafeed/patchnotes?version=$version&language=${if (language == "ru") "russian" else "english"}"] = file(file)
        return runBlocking { data().getPatch(version).last() }
    }

    private fun Patch.entries(kind: PatchSectionKind): List<PatchEntry> = sections.firstOrNull { it.kind == kind }?.entries.orEmpty()
    private fun Patch.hero(title: String): PatchEntry = entries(PatchSectionKind.HEROES).single { it.title == title }
    private fun Patch.texts() = sections.flatMap { it.entries }.flatMap { it.parts }.flatMap { it.notes }.flatMap { listOfNotNull(it.text, it.info) }

    private fun age(time: Duration) = checkNotNull(File(folder.root, "patches").listFiles()).forEach { it.setLastModified(System.currentTimeMillis() - time.inWholeMilliseconds) }

    // ---- what is written in a patch

    @Test
    fun `a hero has the changes of its own, of its abilities and talents`() {
        assertEquals(
            PatchEntry(
                title = "Dazzle",
                image = "heroes/dazzle/full.webp",
                target = PatchTarget.Hero("Dazzle"),
                parts = listOf(
                    PatchPart(listOf(PatchNote("Базовый интеллект уменьшен с 25 до 23"), PatchNote("Урон на первом уровне уменьшился с 47–53 до 46–52", indent = 1))),
                    PatchPart(
                        title = "Nothl Projection",
                        image = "images/abilities/dazzle_nothl_projection.webp",
                        notes = listOf(
                            PatchNote(
                                "Бонус к дальности применения и дальности разрыва связи от Aghanim's Shard уменьшен с 250/500 до 200/450",
                                info = "Суммарная дальность применения уменьшилась с 700 до 650. Суммарная дальность разрыва связи уменьшилась с 2100 до 2050.",
                            ),
                        ),
                    ),
                    PatchPart(listOf(PatchNote("Талант 10 уровня: бонус к дальности применения Shadow Wave уменьшен со 125 до 100")), isTalents = true),
                ),
            ),
            patch("7.42a", "patch_7.42a_ru.json").hero("Dazzle"),
        )
    }

    @Test
    fun `the heroes go by name and the sections as they are read`() {
        val patch = patch("7.42a", "patch_7.42a_ru.json")
        assertEquals(PatchSectionKind.entries, patch.sections.map { it.kind })
        assertEquals(listOf("Dazzle", "Juggernaut", "Lone Druid", "Morphling", "Spirit Bear"), patch.entries(PatchSectionKind.HEROES).map { it.title })
        assertEquals(1_795_507_200, patch.date)
    }

    /** Valve gives him a number that no list of the heroes has. */
    @Test
    fun `the changes of the bear lead to his master`() = assertEquals(PatchTarget.Hero("Lone Druid"), patch("7.42a", "patch_7.42a_ru.json").hero("Spirit Bear").target)

    @Test
    fun `an item is found by its number`() {
        val items = patch("7.42a", "patch_7.42a_ru.json").entries(PatchSectionKind.ITEMS)
        assertEquals(PatchEntry("Eye of Skadi", "items/eye_of_skadi/full.webp", PatchTarget.Item("eye_of_skadi"), parts = listOf(PatchPart(listOf(PatchNote("Бонус ко всем атрибутам уменьшен с 35 до 32"))))), items[1])
    }

    @Test
    fun `a new item is marked, a heading is not an item`() {
        val items = patch("7.42", "patch_7.42_ru.json").entries(PatchSectionKind.ITEMS)
        assertEquals(PatchEntry("Основные предметы", isHeading = true), items[0])
        assertEquals("Greater Horn of Battle", items[1].title)
        assertEquals(PatchMark("Новый предмет", isNew = true), items[1].mark)
        assertEquals("the lines of a new item are all deeper for no reason", 0, items[1].parts.single().notes.first().indent)
        assertNull(items[2].mark)
        assertEquals(PatchMark("Значительные изменения", isNew = false), patch("7.41", "patch_7.41_ru.json").entries(PatchSectionKind.ITEMS).single().mark)
    }

    /** The app has neither a picture nor a page of an enchantment. */
    @Test
    fun `what has no files in the app is only a name`() {
        val greedy = patch("7.42", "patch_7.42_ru.json").entries(PatchSectionKind.NEUTRAL_ITEMS).last()
        assertEquals("Greedy", greedy.title)
        assertNull(greedy.image)
        assertNull(greedy.target)
    }

    @Test
    fun `titles, empty lines and tables of Valve are read as text`() {
        val general = patch("7.42", "patch_7.42_ru.json").entries(PatchSectionKind.GENERAL).single()
        assertEquals("Глобальные механики", general.title)
        val notes = general.parts.single().notes
        assertEquals(PatchNote("Показатели героев", isTitle = true), notes[0])
        assertEquals(PatchNote("Золото и опыт", isTitle = true), notes[4])
        assertEquals("РАНЬШЕ: 125 + (8 * Уровень жертвы) + Фактор серии убийств\nТЕПЕРЬ: 100 + (10 * Уровень жертвы) + Фактор серии убийств", notes[6].info)
    }

    @Test
    fun `no tag, no token and no key of Valve is ever shown`() {
        val patches = listOf(patch("7.42", "patch_7.42_ru.json"), patch("7.42a", "patch_7.42a_ru.json"), patch("7.41", "patch_7.41_ru.json"), patch("7.40b", "patch_7.40b_ru.json"))
        assertTrue("Уменьшение урона от атак изменено с 35/70 на 70" in patches.first().texts())
        assertEquals(emptyList<String>(), patches.flatMap { it.texts() }.filter { it.isBlank() || Regex("<|&\\w+;|%\\w+%|#DOTA").containsMatchIn(it) })
        // the line with the token is gone, the ones around it are not
        assertEquals(3, patches[2].hero("Faceless Void").parts.first { it.title == "Distortion Field" }.notes.size)
    }

    /** Under another line they would tell about a wrong thing. */
    @Test
    fun `a line without its number takes the ones that tell about it along`() {
        fun note(indent: Int, text: String) = """{"indent_level":$indent,"note":"$text"}"""
        val notes = listOf(note(1, "Damage increased"), note(1, "Radius is %radius%"), note(2, "It was smaller"), note(1, "<br>"), note(2, "Costs less"), note(1, "Is faster"))
        answers[PATCH] = """{"patch_number":"7.42a","patch_timestamp":1,"heroes":[{"hero_id":2,"hero_notes":$notes}]}"""
        assertEquals(listOf("Damage increased", "Costs less", "Is faster"), data().getPatch("7.42a").all().single().texts())
    }

    /** Valve wrote so until 7.37. */
    @Test
    fun `the changes of the game are read without a title over them`() {
        answers[PATCH] = """{"patch_number":"7.42a","patch_timestamp":1,"general_notes":[{"generic":[{"indent_level":1,"note":"The map is larger"}]}]}"""
        assertEquals(listOf("The map is larger"), data().getPatch("7.42a").all().single().texts())
    }

    @Test
    fun `the patches of the time of the facets are read too`() {
        val pudge = patch("7.40b", "patch_7.40b_ru.json").hero("Pudge")
        assertEquals(listOf("Meat Hook", "Fresh Meat", "Dismember"), pudge.parts.map { it.title })
        assertEquals(emptyList<PatchNote>(), pudge.parts[1].notes)
    }

    @Test
    fun `a hero newer than the app is left out, a new item is told by what Valve says about it`() {
        answers[PATCH] = """{"patch_number":"7.42a","patch_timestamp":1,"heroes":[{"hero_id":999,"hero_notes":[{"indent_level":1,"note":"a"}]},
            {"hero_id":2,"abilities":[{"ability_id":99999,"ability_notes":[{"indent_level":1,"note":"b"}]}]}],
            "items":[{"ability_id":99999,"title":"<span class=\"New\">New item</span>","ability_notes":[{"indent_level":1,"note":"c"}]},{"ability_id":99998,"ability_notes":[{"indent_level":1,"note":"d"}]}]}"""
        val patch = runBlocking { data().getPatch("7.42a").last() }
        assertEquals(listOf(PatchEntry("New item", parts = listOf(PatchPart(listOf(PatchNote("c")))))), patch.sections.flatMap { it.entries })
    }

    @Test
    fun `the English patch is asked for in English`() {
        language = "en"
        assertEquals("Max Stacks increased from 10 to 12", patch("7.42a", "patch_7.42a_en.json").hero("Juggernaut").parts.first().notes.single().text)
    }

    // ---- the list

    @Test
    fun `the list begins with the newest patch and is not the whole history`() {
        val patches = data().getPatches().all().single()
        assertEquals("7.42a", patches.first().version)
        assertEquals("7.42", patches[1].version)
        assertEquals(12, patches.size)
    }

    // ---- what is kept on the phone

    @Test
    fun `a patch is there without the internet after the first time`() {
        val data = data()
        val first = data.getPatch("7.42a").all()
        answers.clear()
        assertEquals(first, data().getPatch("7.42a").all())
        assertThrows(IOException::class.java) { data().getPatch("7.42").all() }
    }

    /** A large patch is thousands of lines, and every page of a hero asks for the newest one. */
    @Test
    fun `a patch is read from the disk once`() {
        val data = data()
        val first = data.getPatch("7.42a").all().single()
        assertSame(first, data.getPatch("7.42a").all().single())
    }

    @Test
    fun `an old patch is never asked for again, a fresh one is looked at once a day`() {
        data().getPatch("7.42a").all()
        asked.clear()
        // it is 2026-12: the patch is older than the time Valve corrects it in
        age(1.minutes)
        assertEquals(1, data().getPatch("7.42a").all().size)
        assertEquals(emptyList<String>(), asked)

        val today = System.currentTimeMillis() / 1000
        answers[PATCH] = """{"patch_number":"7.42a","patch_timestamp":$today,"general_notes":[{"title":"A","generic":[{"indent_level":1,"note":"with a mistake"}]}]}"""
        File(folder.root, "patches").deleteRecursively()
        data().getPatch("7.42a").all()
        answers[PATCH] = answers.getValue(PATCH).replace("with a mistake", "corrected")
        assertEquals(listOf("with a mistake"), data().getPatch("7.42a").all().flatMap { it.texts() })
        age(2.days)
        assertEquals(listOf("with a mistake", "corrected"), data().getPatch("7.42a").all().flatMap { it.texts() })
    }

    @Test
    fun `the list is looked at again in an hour, the kept one comes first`() {
        data().getPatches().all()
        answers[PATCHES] = """{"patches":[{"patch_number":"7.43","patch_timestamp":1799000000}]}"""
        age(5.minutes)
        assertEquals(listOf("7.42a"), data().getPatches().all().map { it.first().version })
        age(2.hours)
        assertEquals(listOf("7.42a", "7.43"), data().getPatches().all().map { it.first().version })
    }

    /** The clock of the phone was ahead and is right again. */
    @Test
    fun `a list from the future is looked at again`() {
        data().getPatches().all()
        asked.clear()
        age(-365.days)
        data().getPatches().all()
        assertEquals(listOf(PATCHES), asked)
    }

    /** The player taps through the patches, and on Android a request that has begun is not stopped. */
    @Test
    fun `a patch that is late does not hold the one picked after it`() = runBlocking {
        val answered = CompletableDeferred<Unit>()
        late = PATCH to answered
        answers[PATCH.replace("7.42a", "7.42")] = file("patch_7.42_ru.json")
        val data = data()
        val slow = data.getPatch("7.42a").launchIn(this)
        yield()
        assertEquals("7.42", withTimeout(5_000) { data.getPatch("7.42").last() }.version)
        answered.complete(Unit)
        slow.join()
    }

    @Test
    fun `the same patch asked for twice at once is loaded once`() = runBlocking {
        val answered = CompletableDeferred<Unit>()
        late = PATCH to answered
        val data = data()
        val both = List(2) { data.getPatch("7.42a").launchIn(this) }
        yield()
        answered.complete(Unit)
        both.forEach { it.join() }
        assertEquals(listOf(PATCH), asked)
    }

    @Test
    fun `an answer that is not a patch is not kept`() {
        answers[PATCH] = "<html>The site is under maintenance</html>"
        assertThrows(Exception::class.java) { data().getPatch("7.42a").all() }
        answers[PATCH] = """{"success":false}"""
        assertThrows(Exception::class.java) { data().getPatch("7.42a").all() }
        answers[PATCH] = file("patch_7.42a_ru.json")
        assertEquals("7.42a", data().getPatch("7.42a").all().single().version)
    }

    /** The number may be in the list before its changes are written. */
    @Test
    fun `a patch without a word is asked for again`() {
        answers[PATCH] = """{"patch_number":"7.42a","patch_timestamp":1795507200,"heroes":[]}"""
        assertThrows(Exception::class.java) { data().getPatch("7.42a").all() }
        answers[PATCH] = file("patch_7.42a_ru.json")
        assertEquals(5, data().getPatch("7.42a").all().single().sections.size)
    }

    // ---- the newest one

    @Test
    fun `the newest patch tells what it has touched`() {
        val patch = data().getLatestPatch().all().single()
        assertEquals("7.42a", patch.version)
        assertTrue(patch.touches(PatchTarget.Hero("Dazzle")))
        assertTrue(patch.touches(PatchTarget.Item("eye_of_skadi")))
        assertFalse(patch.touches(PatchTarget.Hero("Axe")))
    }

    @Test
    fun `a patch that is not the newest any more says nothing about its heroes`() {
        val dazzle = PatchTarget.Hero("Dazzle")
        assertEquals(listOf("7.42a"), data().getLatestPatch.changing(dazzle).all())

        answers[PATCHES] = """{"patches":[{"patch_number":"7.43","patch_timestamp":1799000000}]}"""
        answers[PATCH.replace("7.42a", "7.43")] = """{"patch_number":"7.43","patch_timestamp":1799000000}"""
        age(2.hours)
        assertEquals(listOf("7.42a", null), data().getLatestPatch.changing(dazzle).all())
    }

    @Test
    fun `without the internet the newest patch is silent`() {
        answers.clear()
        assertEquals(emptyList<Patch>(), data().getLatestPatch().all())
    }

    @Test
    fun `a newest patch that did not load is known by its date`() {
        answers.remove(PATCH)
        assertEquals(listOf(Patch("7.42a", 1_795_507_200, emptyList())), data().getLatestPatch().all())
    }
}
