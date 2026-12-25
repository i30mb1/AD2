package n7.ad2.games.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo

/** The window is wider than it is high: a phone or an iPad on its side. The parts of a game stand beside each other there. */
internal val isLying: Boolean
    @Composable get() = LocalWindowInfo.current.containerSize.run { width > height }
