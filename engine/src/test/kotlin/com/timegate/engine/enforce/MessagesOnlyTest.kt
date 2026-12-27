package com.timegate.engine.enforce

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessagesOnlyTest {
    private data class Row(
        val selectedTab: String?,
        val locked: Boolean,
        val reelSwiped: Boolean,
        val expected: ScreenAction
    )

    private fun check(rows: List<Row>) {
        for (row in rows) {
            assertEquals(
                row.expected,
                messagesOnlyAction(row.selectedTab, row.locked, row.reelSwiped),
                "tab=${row.selectedTab} locked=${row.locked} swiped=${row.reelSwiped}"
            )
        }
    }

    @Test
    fun `Instagram package name is the official package`() {
        assertEquals("com.instagram.android", INSTAGRAM)
    }

    @Test
    fun `feed, clips and search tabs always go to messages, locked or not, swiped or not`() {
        check(
            listOf(
                Row("feed_tab", locked = false, reelSwiped = false, expected = ScreenAction.TO_MESSAGES),
                Row("feed_tab", locked = true, reelSwiped = false, expected = ScreenAction.TO_MESSAGES),
                Row("feed_tab", locked = false, reelSwiped = true, expected = ScreenAction.TO_MESSAGES),
                Row("feed_tab", locked = true, reelSwiped = true, expected = ScreenAction.TO_MESSAGES),
                Row("clips_tab", locked = false, reelSwiped = false, expected = ScreenAction.TO_MESSAGES),
                Row("clips_tab", locked = true, reelSwiped = true, expected = ScreenAction.TO_MESSAGES),
                Row("search_tab", locked = false, reelSwiped = false, expected = ScreenAction.TO_MESSAGES),
                Row("search_tab", locked = true, reelSwiped = true, expected = ScreenAction.TO_MESSAGES)
            )
        )
    }

    @Test
    fun `profile tab goes to messages only when locked`() {
        check(
            listOf(
                Row("profile_tab", locked = true, reelSwiped = false, expected = ScreenAction.TO_MESSAGES),
                Row("profile_tab", locked = true, reelSwiped = true, expected = ScreenAction.TO_MESSAGES),
                Row("profile_tab", locked = false, reelSwiped = false, expected = ScreenAction.NONE),
                Row("profile_tab", locked = false, reelSwiped = true, expected = ScreenAction.BACK)
            )
        )
    }

    @Test
    fun `direct tab and other tabs only react to a reel swipe`() {
        check(
            listOf(
                Row("direct_tab", locked = true, reelSwiped = false, expected = ScreenAction.NONE),
                Row("direct_tab", locked = false, reelSwiped = false, expected = ScreenAction.NONE),
                Row("direct_tab", locked = false, reelSwiped = true, expected = ScreenAction.BACK),
                Row("direct_tab", locked = true, reelSwiped = true, expected = ScreenAction.BACK)
            )
        )
    }

    @Test
    fun `no tab bar (chat screen) only reacts to a reel swipe and ignores the lock`() {
        check(
            listOf(
                Row(null, locked = false, reelSwiped = false, expected = ScreenAction.NONE),
                Row(null, locked = true, reelSwiped = false, expected = ScreenAction.NONE),
                Row(null, locked = false, reelSwiped = true, expected = ScreenAction.BACK),
                Row(null, locked = true, reelSwiped = true, expected = ScreenAction.BACK)
            )
        )
    }

    @Test
    fun `with the tab bar showing but no tab selected, feed posts count as the feed tab`() {
        // Seen on the S25 in December 2026: the home feed open and no tab marked selected.
        assertEquals("feed_tab", shownTab(selected = null, tabBar = true, feedPosts = true))
        assertEquals(
            ScreenAction.TO_MESSAGES,
            messagesOnlyAction(shownTab(null, tabBar = true, feedPosts = true), false, false)
        )
    }

    @Test
    fun `a selected tab wins, and feed posts without the tab bar are a post opened from a chat`() {
        assertEquals("direct_tab", shownTab(selected = "direct_tab", tabBar = true, feedPosts = true))
        assertEquals(null, shownTab(selected = null, tabBar = false, feedPosts = true))
        assertEquals(null, shownTab(selected = null, tabBar = true, feedPosts = false))
    }

    @Test
    fun `ReelWatch remembers the first index and reports false for it`() {
        val watch = ReelWatch()
        assertFalse(watch.swiped(5))
        assertFalse(watch.swiped(5))
    }

    @Test
    fun `ReelWatch reports true when the index differs from the remembered one`() {
        val watch = ReelWatch()
        assertFalse(watch.swiped(5))
        assertTrue(watch.swiped(6))
    }

    @Test
    fun `ReelWatch ignores negative indexes and does not treat them as a first index`() {
        val watch = ReelWatch()
        assertFalse(watch.swiped(-1))
        assertFalse(watch.swiped(3))
        assertFalse(watch.swiped(-1))
        assertFalse(watch.swiped(-7))
        assertFalse(watch.swiped(3))
    }

    @Test
    fun `ReelWatch negative index after a remembered index does not count as a swipe`() {
        val watch = ReelWatch()
        assertFalse(watch.swiped(5))
        assertFalse(watch.swiped(-1))
        assertFalse(watch.swiped(5))
    }

    @Test
    fun `ReelWatch reset forgets the remembered index`() {
        val watch = ReelWatch()
        assertFalse(watch.swiped(5))
        assertTrue(watch.swiped(6))
        watch.reset()
        assertFalse(watch.swiped(6))
        assertFalse(watch.swiped(6))
    }
}
