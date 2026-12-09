package dev.bulu.detour.core

/** Screen rectangle in pixels (same as Android's Rect, but testable on the JVM). */
data class Box(val l: Int, val t: Int, val r: Int, val b: Int) {
    val w get() = r - l
    val h get() = b - t
    val empty get() = w <= 0 || h <= 0
    fun intersects(o: Box) = l < o.r && o.l < r && t < o.b && o.t < b
    fun union(o: Box) = Box(minOf(l, o.l), minOf(t, o.t), maxOf(r, o.r), maxOf(b, o.b))
    fun contains(o: Box) = o.l >= l && o.r <= r && o.t >= t && o.b <= b
    fun clip(o: Box) = Box(maxOf(l, o.l), maxOf(t, o.t), minOf(r, o.r), minOf(b, o.b))
}

/** One visible view of another app, flattened from the accessibility tree. */
data class FlatNode(
    val id: String = "",          // short view id ("clips_tab"), "" when none
    val text: String = "",
    val desc: String = "",
    val cls: String = "",
    val box: Box,
    val parent: Int = -1,
    val selected: Boolean = false,
    val focused: Boolean = false,
    val editable: Boolean = false,
    val showingHint: Boolean = false,
    val clickable: Boolean = false,
    val scrollable: Boolean = false,
) {
    val label get() = (text.ifBlank { desc }).trim()
}

const val YOUTUBE = "com.google.android.youtube"
const val INSTAGRAM = "com.instagram.android"

enum class Act { BLOCK, COVER }

data class RuleDef(
    val key: String,
    val pkg: String,
    val title: String,
    val summary: String,
    val act: Act,
    val defaultOn: Boolean = true,
    val experimental: Boolean = false,
    /** Text shown on the cover. */
    val coverLabel: String = "",
)

object Rules {
    val all = listOf(
        RuleDef("yt_player", YOUTUBE, "Block the Shorts player",
            "Opening a Short (from the tab, the feed, search or a shared link) bounces you straight back.", Act.BLOCK),
        RuleDef("yt_shelf", YOUTUBE, "Hide Shorts in feeds",
            "Covers the Shorts rows in Home, Subscriptions and search results.", Act.COVER, coverLabel = "Shorts hidden"),
        RuleDef("yt_tab", YOUTUBE, "Hide the Shorts tab",
            "Covers the Shorts button in the bottom bar.", Act.COVER, coverLabel = ""),
        RuleDef("ig_viewer", INSTAGRAM, "Block the Reels viewer",
            "Opening the Reels tab or a full-screen reel bounces you back.", Act.BLOCK),
        RuleDef("ig_tab", INSTAGRAM, "Hide the Reels tab",
            "Covers the Reels button in the bottom bar.", Act.COVER, coverLabel = ""),
        RuleDef("ig_explore", INSTAGRAM, "Hide the Explore grid",
            "The search tab shows only the search box. Typing a name still works.", Act.COVER,
            coverLabel = "Explore hidden — search for someone instead"),
        RuleDef("ig_feed_reels", INSTAGRAM, "Hide reels inside the home feed",
            "Covers reel posts and suggested-reels rows in the feed.", Act.COVER,
            defaultOn = false, experimental = true, coverLabel = "Reel hidden"),
    )
    val byKey = all.associateBy { it.key }
}

/** Editable detection signals. All matching is case-insensitive. */
data class SignalDef(val key: String, val pkg: String, val label: String, val help: String, val defaults: List<String>)

object Signals {
    val all = listOf(
        SignalDef("yt_player_ids", YOUTUBE, "Shorts player view ids", "View id contains one of these",
            listOf("reel_progress_bar", "reel_recycler", "reel_player_page_container", "reel_watch_player",
                "reel_player_overlay", "shorts_player", "reel_time_bar")),
        SignalDef("yt_labels", YOUTUBE, "Shorts labels", "Exact text or description of the Shorts tab / row header",
            listOf("Shorts")),
        SignalDef("yt_item_words", YOUTUBE, "Short thumbnail words", "Description of a Short thumbnail contains one of these",
            listOf("play short", "short abspielen", "shorts abspielen", "play shorts", "- short", "– short", "#shorts")),
        SignalDef("ig_reels_tab_ids", INSTAGRAM, "Reels tab view ids", "View id contains one of these",
            listOf("clips_tab", "tab_clips", "reels_tab")),
        SignalDef("ig_labels", INSTAGRAM, "Reels labels", "Exact text or description of the Reels tab",
            listOf("Reels")),
        SignalDef("ig_viewer_ids", INSTAGRAM, "Reels viewer view ids", "View id contains one of these",
            listOf("clips_viewer", "clips_swipe_refresh", "reel_viewer")),
        SignalDef("ig_search_tab_ids", INSTAGRAM, "Search tab view ids", "View id contains one of these",
            listOf("search_tab", "explore_tab")),
        SignalDef("ig_search_labels", INSTAGRAM, "Search tab labels", "Description of the search tab or search box starts with",
            listOf("Search", "Suche", "Suchen")),
        SignalDef("ig_search_field_ids", INSTAGRAM, "Search box view ids", "View id contains one of these",
            listOf("action_bar_search_edit_text", "search_edit_text", "action_bar_search_hints", "search_bar")),
        SignalDef("ig_nav_ids", INSTAGRAM, "Bottom bar view ids", "Used to find where the bottom bar starts",
            listOf("feed_tab", "search_tab", "clips_tab", "profile_tab", "creation_tab", "direct_tab", "tab_bar")),
        SignalDef("ig_feed_tab_ids", INSTAGRAM, "Home tab view ids", "View id contains one of these",
            listOf("feed_tab")),
        SignalDef("ig_feed_reel_ids", INSTAGRAM, "Feed reel view ids", "View id starts with one of these (experimental rule)",
            listOf("clips_", "reel_", "netego_clips")),
        SignalDef("ig_dm_ids", INSTAGRAM, "Chat screen view ids", "Seen in a chat thread (for \"allow reels from chats\")",
            listOf("row_thread_composer", "direct_thread", "thread_composer", "direct_text_message")),
    )
    val byKey = all.associateBy { it.key }
    fun defaults(): Map<String, List<String>> = all.associate { it.key to it.defaults }
}

data class Cover(val rule: String, val box: Box)

data class Detection(
    val block: String? = null,
    val covers: List<Cover> = emptyList(),
    val inChat: Boolean = false,
)
