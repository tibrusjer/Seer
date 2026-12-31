package com.limadd.seerr.data.model

/** How large posters are in a grid, from the smallest to the largest. A phone fits [columns] next to each other. */
enum class CardSize(val label: String, val columns: Int) {
    TINY("Extra small", 5),
    SMALL("Small", 4),
    MEDIUM("Medium", 3),
    LARGE("Large", 2);

    /** Fits the same amount more on wide screens, where [largeColumns] large posters fit. */
    fun columnsFor(largeColumns: Int): Int = (largeColumns * columns / LARGE.columns).coerceAtLeast(1)
}
