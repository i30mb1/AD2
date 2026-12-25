package n7.ad2.drawer.internal.data.remote.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import n7.ad2.drawer.internal.data.remote.adapter.StringVOMenuTypeAdapter
import n7.ad2.drawer.menu.VOMenuType

@Serializable
internal data class Settings(
    @SerialName("menu")
    val menu: List<Menu>? = emptyList(),
    @SerialName("version")
    val version: Int? = 0,
)

@Serializable
internal data class Menu(
    @SerialName("type")
    @Serializable(with = StringVOMenuTypeAdapter::class)
    val type: VOMenuType,
    @SerialName("isEnable")
    val isEnable: Boolean = true,
)
