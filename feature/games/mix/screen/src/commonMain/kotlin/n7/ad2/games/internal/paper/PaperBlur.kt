package n7.ad2.games.internal.paper

import androidx.compose.ui.graphics.Paint

/** Softens the edges of what is drawn with this paint, [radius] is in the units of the canvas */
internal expect fun Paint.blur(radius: Float)
