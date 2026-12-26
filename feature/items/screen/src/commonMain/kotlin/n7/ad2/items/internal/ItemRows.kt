package n7.ad2.items.internal

/**
 * Sizes of the rows of a section of [count] items, [perRow] in a row. When the tiles of a wider row are
 * large enough ([canWiden]), leftover items do not make a short last row: each of them widens one of the last rows by one
 * item. A section too small for that keeps its short row.
 */
internal fun rowSizes(count: Int, perRow: Int, canWiden: Boolean): List<Int> {
    val leftover = count % perRow
    val isShared = canWiden && leftover > 0 && count >= leftover * (perRow + 1)
    if (!isShared) return List(count / perRow) { perRow } + listOfNotNull(leftover.takeIf { it > 0 })
    val plainRows = (count - leftover * (perRow + 1)) / perRow
    return List(plainRows) { perRow } + List(leftover) { perRow + 1 }
}
