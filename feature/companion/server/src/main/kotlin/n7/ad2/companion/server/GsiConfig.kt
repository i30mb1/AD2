package n7.ad2.companion.server

private val sections = listOf("provider", "map", "player", "hero", "abilities", "items", "buildings", "events", "minimap", "roshan", "neutralitems")

/** The file that tells Dota to send the match to [uri] and to sign every packet with [token]. */
internal fun gsiConfig(uri: String, token: String): String = """
"About Dota"
{
    "uri" "$uri"
    "timeout" "5.0"
    "buffer" "0.1"
    "throttle" "0.5"
    "heartbeat" "5.0"
    "auth"
    {
        "token" "$token"
    }
    "data"
    {
${sections.joinToString("\n") { "        \"$it\" \"1\"" }}
    }
}
""".trimStart().replace("\n", "\r\n")
