package n7.ad2.games.internal.data

/** How Android calls the files that come with the app: the data of the heroes has such addresses, the pictures take them on the iPhone too. */
internal const val ASSETS = "file:///android_asset/"

/** The files that come with the app, by their paths inside of core/database/src/main/assets. Blocks. */
internal interface Assets {
    /** null when there is no such file */
    fun read(path: String): String?

    /** The names in [folder], empty when there is no such one */
    fun list(folder: String): List<String>
}
