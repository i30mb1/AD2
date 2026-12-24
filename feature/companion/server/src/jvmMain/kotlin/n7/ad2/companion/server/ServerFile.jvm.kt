package n7.ad2.companion.server

/** The path is from the root: R8 may move the classes to another package, the files stay. */
internal actual fun readFile(name: String): ByteArray =
    checkNotNull(GsiServer::class.java.getResourceAsStream("/companion/$name")) { "no file $name" }.use { it.readBytes() }
