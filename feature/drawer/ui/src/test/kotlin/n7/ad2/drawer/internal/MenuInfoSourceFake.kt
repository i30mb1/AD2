package n7.ad2.drawer.internal

import n7.ad2.drawer.menu.MenuInfoSource

internal class MenuInfoSourceFake : MenuInfoSource {
    var liveMatches = 2
    var newsSeenAt: Long? = 0L
    var isCompanionOpened = false

    override suspend fun getLiveMatchesCount(): Int = liveMatches
    override suspend fun getViewersCount(): Int = 48_200
    override suspend fun getNewsSeenAt(): Long? = newsSeenAt
    override suspend fun setNewsSeenAt(seconds: Long) {
        newsSeenAt = seconds
    }

    override suspend fun isCompanionOpened(): Boolean = isCompanionOpened
    override suspend fun setCompanionOpened() {
        isCompanionOpened = true
    }
}
