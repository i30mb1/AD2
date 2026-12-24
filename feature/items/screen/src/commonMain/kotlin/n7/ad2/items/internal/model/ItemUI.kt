package n7.ad2.items.internal.model

internal sealed class ItemUI {
    data class Body(val name: String, val title: String, val imageUrl: String, val viewedByUser: Boolean, val cost: Int?) : ItemUI()
    data class Header(val type: String) : ItemUI()
}
