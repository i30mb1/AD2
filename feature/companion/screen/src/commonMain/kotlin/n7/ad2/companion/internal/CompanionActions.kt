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

    /** The heroes are being picked: whom to take against the enemies. */
    fun onDraft()

    /** The page of the match that has just ended is open. */
    fun onJustPlayedShown()

    /** The page of this match is open. */
    fun onMatchOpened(matchId: String)
    fun onRemindersChanged(reminders: Reminders)

    /** The number of this account may be sent to OpenDota. */
    fun onProfileAgreed(number: String)

    /** It may not any more. */
    fun onProfileForgotten()

    /** The statistics are on the screen. */
    fun onProfileShown()
}
