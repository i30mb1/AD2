package n7.ad2.android

interface SplashScreen {
    var shouldKeepOnScreen: Boolean

    companion object {
        /**
         * Whether the activity keeps the splash until the menu screen loads. Only on a fresh start: a restored activity
         * may come back on a page opened over the menu, whose view is not created and never takes the splash off.
         */
        fun waitsForMenu(isRestored: Boolean): Boolean = !isRestored
    }
}
