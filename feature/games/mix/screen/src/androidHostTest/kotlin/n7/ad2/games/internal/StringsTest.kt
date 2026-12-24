package n7.ad2.games.internal

import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import org.junit.Test

/** The common resources fill only numbered arguments and show a backslash as it is */
internal class StringsTest {

    private val languages = listOf("values", "values-ru").associateWith { File("src/commonMain/composeResources/$it/strings.xml").readText() }

    @Test
    fun `every argument has a number and no sign is escaped`() {
        languages.forEach { (language, text) ->
            assertWithMessage(language).that(Regex("%[ds]").containsMatchIn(text)).isFalse()
            assertWithMessage(language).that(text).doesNotContain("\\")
        }
    }

    @Test
    fun `both languages have the same texts with the same arguments`() {
        val (english, russian) = languages.values.map(::arguments)

        assertWithMessage("texts of one language only").that(english.keys).containsExactlyElementsIn(russian.keys)
        english.forEach { (name, arguments) -> assertWithMessage(name).that(russian[name]).isEqualTo(arguments) }
    }

    private fun arguments(text: String): Map<String, Set<String>> = Regex("""<string name="(\w+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(text)
        .associate { match -> match.groupValues[1] to Regex("""%\d\$[ds]""").findAll(match.groupValues[2]).map { it.value }.toSet() }
}
