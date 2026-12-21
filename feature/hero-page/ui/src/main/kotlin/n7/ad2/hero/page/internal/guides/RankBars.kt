package n7.ad2.hero.page.internal.guides

import kotlin.math.abs

private const val EVEN = 50.0

/** [fraction] of the tallest bar, 0..1; [isAbove] is the side of the 50% line the bar is on. */
internal data class RankBar(val fraction: Float, val isAbove: Boolean)

/**
 * Winrates as bars around the 50% line: the farthest one is the tallest, the others are measured against it. Growing
 * the bars from the lowest winrate made 49.7% look like a loss of everything and hid which ranks are above even.
 */
internal fun rankBars(winrates: List<Double>): List<RankBar> {
    val farthest = winrates.maxOfOrNull { abs(it - EVEN) } ?: 0.0
    return winrates.map { winrate ->
        RankBar(fraction = if (farthest > 0.0) (abs(winrate - EVEN) / farthest).toFloat() else 0f, isAbove = winrate >= EVEN)
    }
}

/** Whether a winrate as the page writes it ("47.9%") is on the winning side of the 50% line. */
internal fun isAboveEven(winrate: String): Boolean = (winrate.trim().removeSuffix("%").toDoubleOrNull() ?: 0.0) >= EVEN
