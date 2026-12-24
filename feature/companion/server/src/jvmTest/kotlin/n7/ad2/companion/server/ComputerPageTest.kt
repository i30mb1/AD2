package n7.ad2.companion.server

import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class ComputerPageTest {

    @Test
    fun `Russian for those who read it, English for the rest`() {
        val languages = mapOf(
            "ru-RU,ru;q=0.9,en-US;q=0.8" to "ru",
            "uk" to "ru",
            "be-BY" to "ru",
            "kk-KZ,en;q=0.5" to "ru",
            "en-US,en;q=0.9,ru;q=0.8" to "en",
            "de-DE,ru;q=0.5" to "en",
            "en;q=0.3, ru;q=0.9" to "ru",
            "ru;q=0, en" to "en",
            "RU" to "ru",
            "*" to "en",
            ";;q=x,," to "en",
            "" to "en",
            null to "en",
        )

        assertThat(languages.keys.associateWith(ComputerPage::language)).isEqualTo(languages)
    }

    @Test
    fun `both pages have all their texts`() {
        for (language in listOf("ru", "en")) {
            val page = ComputerPage.html(language)

            assertThat(page).contains("<html lang=\"$language\">")
            assertThat(page).doesNotContain("{{")
            assertThat(page.replace(Regex("<[^>]*>"), "")).contains("""steamapps\common\dota 2 beta\game\dota\cfg\gamestate_integration""")
        }
        assertThat(ComputerPage.html("ru")).contains("Подключим Dota")
        assertThat(ComputerPage.html("en")).contains("Connect Dota")
    }

    @Test
    fun `the page asks nothing from other sites`() {
        val links = Regex("""(?:src|href|url)\s*[=(]\s*["']?([^"')\s>]+)""").findAll(ComputerPage.html("en")).map { it.groupValues[1] }.toList()

        assertThat(links).isNotEmpty()
        assertThat(links.filter { link -> ComputerPage.asset(link) == null && link != GsiServer.CONFIG_PATH }).isEmpty()
    }

    @Test
    fun `the picture is light`() {
        assertThat(ComputerPage.asset("/legion_commander.webp")!!.bytes.size).isLessThan(150 * 1024)
    }
}
