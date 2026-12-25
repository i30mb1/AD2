package n7.ad2.companion.internal

/** What the screens ask for. */
internal interface CompanionActions {
    val hasNetworkSettings: Boolean
    fun onBack()
    fun onConnect()
    fun onAllow()
    fun onOpenNetworkSettings()
    fun onReadySeen()
    fun onGoalPicked(valve: String)
    fun onUltimateSeen(valve: String)

    /** The page of the match that has just ended is open. */
    fun onJustPlayedShown()

    /** The page of this match is open. */
    fun onMatchOpened(matchId: String)
    fun onRemindersChanged(reminders: Reminders)
}
