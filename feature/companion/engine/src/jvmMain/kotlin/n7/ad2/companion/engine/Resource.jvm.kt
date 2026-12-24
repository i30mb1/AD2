package n7.ad2.companion.engine

/** The path is from the root: R8 may move the classes to another package, the files stay. */
internal actual fun readResource(name: String): String =
    requireNotNull(ResourceCatalog::class.java.getResourceAsStream("/companion/$name.json")).bufferedReader().use { it.readText() }
