package com.tobiso.tobisoappnative.utils

/**
 * Applies the web's manual post order: only when the category is [sorted] (it has a sort label) are items ordered by
 * their position, with unplaced ones last; otherwise the server order is kept.
 */
fun <T> List<T>.orderedByManualOrder(sorted: Boolean, position: (T) -> Int?): List<T> =
    if (sorted) sortedBy { position(it) ?: Int.MAX_VALUE } else this

/**
 * The web's "Sešit" (notebook) view of a root category: every post of [rootId] and its nested categories
 * (except "More" ones), newest change first. [lastUpdated] is an ISO date-time string the posts sort by.
 */
fun <T> notebookPosts(
    rootId: Int,
    categories: List<com.tobiso.tobisoappnative.model.Category>,
    posts: List<T>,
    categoryOf: (T) -> Int?,
    lastUpdated: (T) -> String?
): List<T> {
    val more = categories.filter { it.name.trim().equals("More", ignoreCase = true) }.map { it.id }.toSet()
    val scope = mutableSetOf(rootId)
    val queue = ArrayDeque(listOf(rootId))
    while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        categories.filter { it.parentId == id && it.id !in more }.forEach { if (scope.add(it.id)) queue.addLast(it.id) }
    }
    // ISO strings of one format sort like dates; null (never changed) last.
    return posts.filter { categoryOf(it)?.let { c -> c in scope } == true }
        .sortedByDescending { lastUpdated(it)?.take(19).orEmpty() }
}

/** "Matematika · Zlomky": the category and its parent, as the web notebook row shows it. */
fun categoryPath(id: Int?, categories: List<com.tobiso.tobisoappnative.model.Category>): String {
    val c = categories.firstOrNull { it.id == id } ?: return ""
    val parent = c.parentId?.let { pid -> categories.firstOrNull { it.id == pid } }
    return if (parent != null) "${parent.name} · ${c.name}" else c.name
}
