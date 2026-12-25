package n7.ad2.drawer.menu

/** The names are what the server sends. */
enum class VOMenuType { COMPANION, HEROES, ITEMS, NEWS, TOURNAMENTS, STREAMS, GAMES, UNKNOWN }

/** [isNew] puts the "new" mark next to the title until the section is opened for the first time. */
data class VOMenu(
    val type: VOMenuType,
    val isEnable: Boolean = true,
    val isSelected: Boolean = false,
    val isNew: Boolean = false,
    val info: VOMenuInfo? = null,
)
