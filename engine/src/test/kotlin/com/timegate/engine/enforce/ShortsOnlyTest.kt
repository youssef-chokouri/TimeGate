package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.local
import com.timegate.engine.session
import kotlin.test.Test
import kotlin.test.assertEquals

class ShortsOnlyTest {
    private val youtube = session(local(DAY, 10), local(DAY, 11), YOUTUBE)
    private val shorts = session(local(DAY, 10, 20), local(DAY, 10, 30), SHORTS)
    private val other = session(local(DAY, 10), local(DAY, 10, 5), OTHER_PKG)

    @Test
    fun `switched off, YouTube counts all its time and the Shorts rows are left out`() {
        assertEquals(listOf(youtube, other), shortsView(listOf(youtube, shorts, other), shortsOnly = false))
    }

    @Test
    fun `switched on, only the Shorts time counts as YouTube`() {
        assertEquals(
            listOf(other, session(local(DAY, 10, 20), local(DAY, 10, 30), YOUTUBE)),
            shortsView(listOf(youtube, shorts, other), shortsOnly = true)
        )
    }

    @Test
    fun `Shorts time counts only while YouTube is on screen`() {
        // A Shorts row left open after a crash must not count the time YouTube was closed.
        val open = session(local(DAY, 10, 50), null, SHORTS)
        val later = session(local(DAY, 14), local(DAY, 14, 10), YOUTUBE)
        assertEquals(
            listOf(
                session(local(DAY, 10, 50), local(DAY, 11), YOUTUBE),
                session(local(DAY, 14), local(DAY, 14, 10), YOUTUBE)
            ),
            shortsView(listOf(youtube, later, open), shortsOnly = true)
        )
    }

    @Test
    fun `a Short that is still playing in a running YouTube session is still running`() {
        val running = session(local(DAY, 10), null, YOUTUBE)
        val playing = session(local(DAY, 10, 20), null, SHORTS)
        assertEquals(
            listOf(session(local(DAY, 10, 20), null, YOUTUBE)),
            shortsView(listOf(running, playing), shortsOnly = true)
        )
    }
}
