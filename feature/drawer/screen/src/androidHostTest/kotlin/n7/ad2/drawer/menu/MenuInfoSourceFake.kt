package n7.ad2.drawer.menu

internal class MenuInfoSourceFake : MenuInfoSource {
    var liveMatches = 2
    var isStreamsError = false
    var newsSeenAt: Long? = 0L
    var isCompanionOpened = false

    override suspend fun getLiveMatchesCount(): Int = liveMatches
    override suspend fun getViewersCount(): Int = if (isStreamsError) error("twitch is down") else 48_200
    override suspend fun getNewsSeenAt(): Long? = newsSeenAt
    override suspend fun setNewsSeenAt(seconds: Long) {
        newsSeenAt = seconds
    }

    override suspend fun isCompanionOpened(): Boolean = isCompanionOpened
    override suspend fun setCompanionOpened() {
        isCompanionOpened = true
    }
}
