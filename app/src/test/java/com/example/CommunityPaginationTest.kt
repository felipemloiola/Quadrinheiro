package com.example

import com.example.data.CommunityCursor
import com.example.data.CommunityPage
import com.example.data.refreshCommunityPage
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CommunityPaginationTest {
    private data class Post(val id: String, val time: Timestamp)

    private val order = compareByDescending<Post> { it.time }.thenByDescending { it.id }

    private fun post(number: Int, nanos: Int = 0) =
        Post(number.toString().padStart(3, '0'), Timestamp(1_700_000_000, nanos))

    private fun page(posts: List<Post>, cursor: CommunityCursor?): CommunityPage<Post> {
        val available = posts.sortedWith(order).filter { post ->
            cursor == null || post.time < cursor.time ||
                (post.time == cursor.time && post.id < cursor.path.substringAfterLast('/'))
        }
        val items = available.take(20)
        return CommunityPage(items, items.lastOrNull()?.let { CommunityCursor(it.time, "posts/${it.id}") }, available.size > 20)
    }

    @Test fun refreshKeepsADeepWindowWhenNewPostsExceedOnePageAndItsFirstItemWasDeleted() = runBlocking {
        val initial = (1..125).map { post(it) }
        val tail = page(initial, CommunityCursor(post(6).time, "posts/006"))
        val loaded = tail.copy(items = initial.sortedWith(order))
        val removed = post(125)
        val incoming = initial - removed + (126..152).map { post(it) } + post(1, nanos = 1)
        val merged = refreshCommunityPage(loaded, Post::id, Post::time, order) { page(incoming, it) }

        assertEquals(incoming.sortedWith(order).distinctBy { it.id }, merged.items)
        assertEquals(152 - 1, merged.items.size)
        assertEquals(tail.cursor, merged.cursor)
        assertFalse(merged.hasMore)
    }

    @Test fun refreshAdvancesBySortValuesWhenThePageBoundaryDocumentDisappears() = runBlocking {
        val initial = (1..145).map { post(it) }
        val recent = (146..170).map { post(it) }
        var visible = initial + recent
        val retained = page(initial, null)
        val requests = mutableListOf<CommunityCursor?>()
        val refreshed = refreshCommunityPage(retained, Post::id, Post::time, order) { cursor ->
            requests += cursor
            val result = page(visible, cursor)
            if (cursor == null) visible = visible.filterNot { it.id == result.cursor!!.path.substringAfterLast('/') }
            result
        }
        assertEquals(listOf(null, CommunityCursor(post(151).time, "posts/151")), requests)
        assertEquals((170 downTo 126).map { post(it).id }, refreshed.items.map { it.id })
        assertEquals(retained.cursor, refreshed.cursor)
    }
}
