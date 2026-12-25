package n7.ad2.streams.internal.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class Streams(
    @SerialName("data")
    val list: List<Stream> = listOf(),
    @SerialName("pagination")
    val pagination: Pagination = Pagination(),
)

@Serializable
internal data class Stream(
    @SerialName("language")
    val language: String = "",
    @SerialName("started_at")
    val startedAt: String = "",
    @SerialName("thumbnail_url")
    val thumbnailUrl: String = "",
    @SerialName("title")
    val title: String = "",
    @SerialName("user_login")
    val userLogin: String = "",
    @SerialName("user_name")
    val userName: String = "",
    @SerialName("viewer_count")
    val viewerCount: Int = 0,
)

/** [cursor] is empty on the last page. */
@Serializable
internal data class Pagination(
    @SerialName("cursor")
    val cursor: String = "",
)
