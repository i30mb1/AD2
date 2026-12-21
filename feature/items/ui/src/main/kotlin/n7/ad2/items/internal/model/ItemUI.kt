package n7.ad2.items.internal.model

import n7.ad2.core.ui.adapter.HeaderViewHolder

internal sealed class ItemUI {
    data class Body(val name: String, val title: String, val imageUrl: String, val viewedByUser: Boolean, val cost: Int?) : ItemUI()
    data class Header(val data: HeaderViewHolder.Data) : ItemUI()
}
