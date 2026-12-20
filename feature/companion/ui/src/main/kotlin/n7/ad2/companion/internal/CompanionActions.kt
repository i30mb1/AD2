package n7.ad2.companion.internal

/** What the screens ask for. */
internal interface CompanionActions {
    fun onBack()
    fun onConnect()
    fun onAllow()
    fun onOpenNetworkSettings()
    fun onReadySeen()
    fun onGoalPicked(valve: String)
    fun onUltimateSeen(valve: String)
    fun onRemindersChanged(reminders: Reminders)
}
