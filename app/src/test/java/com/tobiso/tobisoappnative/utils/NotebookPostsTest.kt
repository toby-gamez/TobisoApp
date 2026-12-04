package com.tobiso.tobisoappnative.utils

import com.tobiso.tobisoappnative.model.Category
import com.tobiso.tobisoappnative.model.PostSummaryResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class NotebookPostsTest {

    private val categories = listOf(
        Category(1, "Matematika"),
        Category(2, "Zlomky", parentId = 1),
        Category(3, "Sčítání zlomků", parentId = 2),
        Category(4, "More", parentId = 1),
        Category(5, "Fyzika")
    )

    private fun post(id: Int, cat: Int?, edit: String?, fix: String? = null) =
        PostSummaryResponse(id, "P$id", cat, "p$id", lastEdit = edit, lastFix = fix)

    @Test
    fun `whole subtree except More, newest first`() {
        val posts = listOf(
            post(1, 1, "2026-10-01T10:00:00"),
            post(2, 3, "2026-11-01T10:00:00"),
            post(3, 4, "2026-12-01T10:00:00"),     // in "More": left out
            post(4, 5, "2026-12-02T10:00:00"),     // another subject
            post(5, 2, "2026-09-01T10:00:00", fix = "2026-11-15T10:00:00"),
            post(6, 2, null)
        )
        val result = notebookPosts(1, categories, posts, { it.categoryId }, { listOfNotNull(it.lastEdit, it.lastFix).maxOrNull() })
        assertEquals(listOf(5, 2, 1, 6), result.map { it.id })
    }

    @Test
    fun `category path shows the parent`() {
        assertEquals("Zlomky · Sčítání zlomků", categoryPath(3, categories))
        assertEquals("Matematika", categoryPath(1, categories))
        assertEquals("", categoryPath(99, categories))
    }
}
