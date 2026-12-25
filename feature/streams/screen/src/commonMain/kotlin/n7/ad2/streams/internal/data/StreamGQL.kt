package n7.ad2.streams.internal.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class StreamGQLRequest(
    @SerialName("extensions")
    val extensions: Extensions = Extensions(),
    @SerialName("operationName")
    val operationName: String = "PlaybackAccessToken",
    @SerialName("variables")
    val variables: Variables,
)

@Serializable
internal data class Extensions(
    @SerialName("persistedQuery")
    val persistedQuery: PersistedQuery = PersistedQuery(),
)

@Serializable
internal data class Variables(
    @SerialName("isLive")
    val isLive: Boolean = true,
    @SerialName("isVod")
    val isVod: Boolean = false,
    @SerialName("login")
    val streamerName: String,
    @SerialName("playerType")
    val playerType: String = "embed",
    @SerialName("vodID")
    val vodID: String = "",
)

@Serializable
internal data class PersistedQuery(
    @SerialName("sha256Hash")
    val sha256Hash: String = "0828119ded1c13477966434e15800ff57ddacf13ba1911c129dc2200705b0712",
    @SerialName("version")
    val version: Int = 1,
)

@Serializable
internal data class StreamGQLData(
    @SerialName("data")
    val data: Data = Data(),
)

@Serializable
internal data class Data(
    @SerialName("streamPlaybackAccessToken")
    val streamPlaybackAccessToken: StreamPlaybackAccessToken = StreamPlaybackAccessToken(),
)

/** Not a data class: a key to the video must not get into a log. */
@Serializable
internal class StreamPlaybackAccessToken(
    @SerialName("signature")
    val signature: String = "",
    @SerialName("value")
    val value: String = "",
)
