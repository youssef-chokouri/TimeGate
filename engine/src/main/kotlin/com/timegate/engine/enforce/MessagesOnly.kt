package com.timegate.engine.enforce

const val INSTAGRAM = "com.instagram.android"

enum class ScreenAction { NONE, TO_MESSAGES, BACK }

// Instagram's view ids of the bottom tabs that show a feed.
private val FEED_TABS = setOf("feed_tab", "clips_tab", "search_tab")

/**
 * "Messages only": what to do with the Instagram page on screen. [selectedTab] is null where there is no tab bar
 * (a chat, a reel opened from it). [locked] means the limit is used up or a gate is closed.
 */
fun messagesOnlyAction(selectedTab: String?, locked: Boolean, reelSwiped: Boolean): ScreenAction = when {
    selectedTab in FEED_TABS || locked && selectedTab == "profile_tab" -> ScreenAction.TO_MESSAGES
    reelSwiped -> ScreenAction.BACK
    else -> ScreenAction.NONE
}

/** Tells a reel that was opened from a chat apart from swiping on to the next one. */
class ReelWatch {
    private var first: Int? = null

    fun swiped(index: Int): Boolean {
        if (index < 0) return false
        val start = first ?: index.also { first = it }
        return index != start
    }

    fun reset() {
        first = null
    }
}
