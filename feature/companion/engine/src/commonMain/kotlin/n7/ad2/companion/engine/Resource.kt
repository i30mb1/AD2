package n7.ad2.companion.engine

/** The text of a file from resources/companion, [name] is without ".json". */
internal expect fun readResource(name: String): String
