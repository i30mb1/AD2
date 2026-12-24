package n7.ad2.companion.server

/** The page the player opens on the computer. */
internal object ComputerPage {

    class Asset(val type: String, val bytes: ByteArray)

    private val russianReaders = setOf("ru", "uk", "be", "kk")
    private val placeholder = Regex("""\{\{(\w+)\}\}""")
    private val assetTypes = mapOf(
        "/legion_commander.webp" to "image/webp",
        "/alegreya_sans_bold.woff2" to "font/woff2",
    )

    /** @param accepted the Accept-Language header */
    fun language(accepted: String?): String {
        val favourite = accepted.orEmpty().split(',')
            .map { it.trim().split(';') }
            .map { parts -> parts.first().substringBefore('-').lowercase() to weight(parts.drop(1)) }
            .filter { (language, weight) -> language.isNotEmpty() && weight > 0 }
            .maxByOrNull { (_, weight) -> weight }
            ?.first
        return if (favourite in russianReaders) "ru" else "en"
    }

    fun html(language: String): String {
        val texts = readFile("texts_$language.properties").decodeToString().lines().associate { it.substringBefore('=') to it.substringAfter('=') }
        return placeholder.replace(readFile("page.html").decodeToString()) { match ->
            checkNotNull(texts[match.groupValues[1]]) { "no text ${match.value} in $language" }
        }
    }

    fun asset(path: String): Asset? = assetTypes[path]?.let { Asset(it, readFile(path.removePrefix("/"))) }

    private fun weight(parameters: List<String>): Float {
        val weight = parameters.map { it.trim() }.firstOrNull { it.startsWith("q=") } ?: return 1f
        return weight.removePrefix("q=").toFloatOrNull() ?: 0f
    }
}
