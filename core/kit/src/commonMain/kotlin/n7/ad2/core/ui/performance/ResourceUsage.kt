package n7.ad2.core.ui.performance

import androidx.compose.ui.graphics.Color

data class ResourceUsage(val cpu: Info, val ram: Info, val fps: Info) {
    data class Info(val value: Int, val status: Status)

    enum class Status {
        VERY_BAD,
        POOR,
        FAIR,
        GOOD,
        VERY_GOOD,
        EXCELLENT,
    }
}

fun ResourceUsage.Status.toComposeColor(): Color = when (this) {
    ResourceUsage.Status.VERY_BAD -> Color.Red
    ResourceUsage.Status.POOR -> Color(0xFFFF6B35)
    ResourceUsage.Status.FAIR -> Color(0xFFFFA500)
    ResourceUsage.Status.GOOD -> Color(0xFFFFD700)
    ResourceUsage.Status.VERY_GOOD -> Color(0xFF9ACD32)
    ResourceUsage.Status.EXCELLENT -> Color.Green
}
