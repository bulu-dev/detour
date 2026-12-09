package dev.bulu.detour.core

/**
 * Decides, from one flattened screen of YouTube or Instagram, what to block or cover.
 * Pure function: no Android types, so every heuristic is unit tested.
 */
object Engine {

    fun evaluate(
        pkg: String,
        nodes: List<FlatNode>,
        w: Int,
        h: Int,
        enabled: Set<String>,
        sig: Map<String, List<String>>,
    ): Detection {
        fun s(key: String) = (sig[key] ?: Signals.byKey[key]?.defaults ?: emptyList()).map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return when (pkg) {
            YOUTUBE -> youtube(nodes, w, h, enabled, ::s)
            INSTAGRAM -> instagram(nodes, w, h, enabled, ::s)
            else -> Detection()
        }
    }

    private fun idHas(n: FlatNode, words: List<String>) = n.id.isNotEmpty() && words.any { n.id.lowercase().contains(it) }
    private fun labelIs(n: FlatNode, words: List<String>) =
        words.any { n.text.trim().equals(it, true) || n.desc.trim().equals(it, true) }

    // ---------------------------------------------------------------- YouTube

    private fun youtube(nodes: List<FlatNode>, w: Int, h: Int, on: Set<String>, s: (String) -> List<String>): Detection {
        val screen = Box(0, 0, w, h)
        val playerIds = s("yt_player_ids")
        val labels = s("yt_labels")
        val itemWords = s("yt_item_words")

        if ("yt_player" in on && nodes.any { idHas(it, playerIds) && it.box.h > h * 0.4 }) {
            return Detection(block = "yt_player")
        }
        val barTop = bottomBarTop(nodes, h) { labelIs(it, labels) || it.id.contains("pivot_bar") }
        val covers = mutableListOf<Cover>()

        if ("yt_tab" in on) {
            nodes.forEachIndexed { i, n ->
                if (labelIs(n, labels) && n.box.t >= h * 0.8) addOnce(covers, Cover("yt_tab", tabBox(nodes, i, h)))
            }
        }
        if ("yt_shelf" in on) {
            val area = Box(0, 0, w, barTop)
            val regions = mutableListOf<Box>()
            nodes.forEachIndexed { i, n ->
                if (labelIs(n, labels) && n.box.t < h * 0.8 && n.box.h in 1..(h / 8)) {
                    regions += shelfFromHeader(nodes, i, w, h, itemWords)
                }
            }
            // Single Shorts anywhere (search results, channel pages, watch-next).
            nodes.forEach { n ->
                val d = n.desc.lowercase()
                if (n.box.h > 0 && n.box.h < h * 0.75 && itemWords.any { d.contains(it) } && regions.none { it.contains(n.box) }) {
                    regions += n.box
                }
            }
            merge(regions).map { it.clip(area).clip(screen) }.filterNot { it.empty || it.h < 8 }
                .forEach { covers += Cover("yt_shelf", it) }
        }
        return Detection(covers = covers)
    }

    /** The Shorts row: the header's ancestor that is clearly bigger than the header but not the whole feed. */
    private fun shelfFromHeader(nodes: List<FlatNode>, i: Int, w: Int, h: Int, itemWords: List<String>): Box {
        val head = nodes[i].box
        var p = nodes[i].parent
        var steps = 0
        while (p >= 0 && steps < 6) {
            val b = nodes[p].box
            if (b.h >= head.h * 2.5 && b.w >= w * 0.7 && b.h <= h * 0.7) return Box(b.l, maxOf(b.t, head.t - head.h / 2), b.r, b.b)
            if (b.h > h * 0.7) break
            p = nodes[p].parent; steps++
        }
        // Fallback: header plus Short thumbnails right below it.
        var out = Box(0, head.t, w, head.b)
        nodes.forEach { n ->
            val d = n.desc.lowercase()
            if (itemWords.any { d.contains(it) } && n.box.t >= head.t && n.box.t < head.b + h * 0.6) out = out.union(n.box)
        }
        return out
    }

    // -------------------------------------------------------------- Instagram

    private fun instagram(nodes: List<FlatNode>, w: Int, h: Int, on: Set<String>, s: (String) -> List<String>): Detection {
        val tabIds = s("ig_reels_tab_ids")
        val labels = s("ig_labels")
        val viewerIds = s("ig_viewer_ids")
        val navIds = s("ig_nav_ids")
        val inChat = nodes.any { idHas(it, s("ig_dm_ids")) }

        fun isReelsTab(n: FlatNode) = idHas(n, tabIds) || (labelIs(n, labels) && n.box.t >= h * 0.8)

        if ("ig_viewer" in on) {
            val tabSelected = nodes.any { isReelsTab(it) && it.selected }
            val viewer = nodes.any { idHas(it, viewerIds) && it.box.h > h * 0.4 }
            if (tabSelected || viewer) return Detection(block = "ig_viewer", inChat = inChat)
        }
        val barTop = bottomBarTop(nodes, h) { idHas(it, navIds) }
        val covers = mutableListOf<Cover>()

        if ("ig_tab" in on) {
            nodes.forEachIndexed { i, n ->
                if (isReelsTab(n) && n.box.t >= h * 0.75) addOnce(covers, Cover("ig_tab", tabBox(nodes, i, h)))
            }
        }
        if ("ig_explore" in on) {
            val searchIds = s("ig_search_tab_ids")
            val searchLabels = s("ig_search_labels")
            val onSearch = nodes.any {
                it.selected && it.box.t >= h * 0.75 &&
                    (idHas(it, searchIds) || searchLabels.any { l -> it.desc.lowercase().startsWith(l) })
            }
            if (onSearch) {
                val fields = nodes.filter {
                    it.box.t < h * 0.3 && (idHas(it, s("ig_search_field_ids")) || (it.editable) ||
                        searchLabels.any { l -> it.label.lowercase().startsWith(l) && it.box.w > w * 0.4 })
                }
                val typing = nodes.any { it.editable && it.focused } ||
                    fields.any { it.editable && !it.showingHint && it.text.isNotBlank() && searchLabels.none { l -> it.text.lowercase().startsWith(l) } }
                if (!typing) {
                    val top = (fields.maxOfOrNull { it.box.b } ?: (h * 0.14).toInt()) + 6
                    val b = Box(0, top, w, barTop)
                    if (b.h > h * 0.2) covers += Cover("ig_explore", b)
                }
            }
        }
        if ("ig_feed_reels" in on) {
            val feedSelected = nodes.any { idHas(it, s("ig_feed_tab_ids")) && it.selected }
            if (feedSelected) {
                val prefixes = s("ig_feed_reel_ids")
                val regions = nodes.filter { n ->
                    n.id.isNotEmpty() && prefixes.any { n.id.lowercase().startsWith(it) } && n.box.h > h * 0.08 &&
                        !isReelsTab(n) && n.box.t < barTop
                }.map { it.box }
                merge(regions).map { it.clip(Box(0, 0, w, barTop)) }.filterNot { it.empty }
                    .forEach { covers += Cover("ig_feed_reels", it) }
            }
        }
        return Detection(covers = covers, inChat = inChat)
    }

    // ---------------------------------------------------------------- helpers

    /** Top edge of the bottom navigation bar, or the screen height if none is found. */
    private fun bottomBarTop(nodes: List<FlatNode>, h: Int, isTab: (FlatNode) -> Boolean): Int =
        nodes.filter { isTab(it) && it.box.t >= h * 0.75 && it.box.h in 1..(h / 6) }.minOfOrNull { it.box.t } ?: h

    /** A bottom-bar button: the clickable ancestor of a label if it stays button-sized. */
    private fun tabBox(nodes: List<FlatNode>, i: Int, h: Int): Box {
        var best = nodes[i].box
        var p = nodes[i].parent
        var steps = 0
        while (p >= 0 && steps < 3) {
            val b = nodes[p].box
            if (b.h > h * 0.15) break
            if (nodes[p].clickable) { best = b; break }
            p = nodes[p].parent; steps++
        }
        return best
    }

    /** Adds a cover unless one already contains it (a tab's icon and label both match). */
    private fun addOnce(list: MutableList<Cover>, c: Cover) {
        val i = list.indexOfFirst { it.box.contains(c.box) || c.box.contains(it.box) }
        if (i < 0) list += c else if (c.box.contains(list[i].box)) list[i] = c
    }

    /** Joins overlapping or touching boxes so a row is one cover, not a dozen. */
    fun merge(boxes: List<Box>): List<Box> {
        val out = boxes.filterNot { it.empty }.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            loop@ for (a in out.indices) for (b in a + 1 until out.size) {
                val x = out[a]; val y = out[b]
                if (Box(x.l - 4, x.t - 4, x.r + 4, x.b + 4).intersects(y)) {
                    out[a] = x.union(y); out.removeAt(b); changed = true; break@loop
                }
            }
        }
        return out
    }
}
