package pl.stadiumscoreboard.common.application

/** Jedna strona wyników. Strony numerujemy od 0. */
data class ResultPage<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
) {
    val totalPages: Long
        get() = (totalItems + size - 1) / size

    fun <R> map(transform: (T) -> R): ResultPage<R> = ResultPage(items.map(transform), page, size, totalItems)
}
