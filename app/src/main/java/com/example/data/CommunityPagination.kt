package com.example.data

import com.google.firebase.Timestamp

/**
 * Reconcile the refreshed prefix with the retained suffix. Fetch through the
 * first retained sort key so a burst of new publications cannot leave a gap.
 */
internal suspend fun <T> refreshCommunityPage(
    retained: CommunityPage<T>,
    id: (T) -> String,
    time: (T) -> Timestamp,
    order: Comparator<T>,
    fetch: suspend (CommunityCursor?) -> CommunityPage<T>
): CommunityPage<T> {
    val firstRetained = retained.items.firstOrNull() ?: return fetch(null)
    val refreshed = mutableListOf<T>()
    var cursor: CommunityCursor? = null
    while (true) {
        val page = fetch(cursor)
        refreshed += page.items
        if (!page.hasMore) return page.copy(items = refreshed.distinctBy(id).sortedWith(order))
        val end = checkNotNull(page.cursor)
        check(end != cursor) { "A paginação não avançou." }
        val endId = end.path.substringAfterLast('/')
        val crossed = end.time < time(firstRetained) ||
            (end.time == time(firstRetained) && endId <= id(firstRetained))
        if (crossed) {
            val older = retained.items.filter {
                time(it) < end.time || (time(it) == end.time && id(it) < endId)
            }
            return if (older.isEmpty()) page.copy(items = refreshed.distinctBy(id).sortedWith(order))
            else retained.copy(items = (refreshed + older).distinctBy(id).sortedWith(order))
        }
        cursor = end
    }
}
