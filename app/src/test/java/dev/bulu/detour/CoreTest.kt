package dev.bulu.detour

import dev.bulu.detour.core.Box
import dev.bulu.detour.core.Engine
import dev.bulu.detour.core.Escalation
import dev.bulu.detour.core.FlatNode
import dev.bulu.detour.core.INSTAGRAM
import dev.bulu.detour.core.Phrase
import dev.bulu.detour.core.Reason
import dev.bulu.detour.core.Rules
import dev.bulu.detour.core.Signals
import dev.bulu.detour.core.Unlocks
import dev.bulu.detour.core.YOUTUBE
import dev.bulu.detour.data.Config
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Builds a flat tree like the service does: parents before children. */
private class Tree {
    val nodes = mutableListOf<FlatNode>()
    fun add(parent: Int, box: Box, id: String = "", text: String = "", desc: String = "", selected: Boolean = false,
            focused: Boolean = false, editable: Boolean = false, hint: Boolean = false, clickable: Boolean = false): Int {
        nodes += FlatNode(id = id, text = text, desc = desc, box = box, parent = parent, selected = selected, focused = focused,
            editable = editable, showingHint = hint, clickable = clickable)
        return nodes.lastIndex
    }
}

private const val W = 1080
private const val H = 2400
private val ALL = Rules.all.map { it.key }.toSet()
private fun eval(pkg: String, t: Tree, on: Set<String> = ALL) = Engine.evaluate(pkg, t.nodes, W, H, on, Signals.defaults())

class EngineTest {
    private fun ytBottomBar(t: Tree, root: Int, shortsSelected: Boolean = false) {
        val bar = t.add(root, Box(0, 2250, W, 2400), id = "pivot_bar")
        listOf("Home", "Shorts", "Create", "Subscriptions", "You").forEachIndexed { i, l ->
            val b = t.add(bar, Box(i * 216, 2250, (i + 1) * 216, 2400), clickable = true, desc = l, selected = l == "Shorts" && shortsSelected)
            t.add(b, Box(i * 216 + 40, 2330, (i + 1) * 216 - 40, 2380), text = l)
        }
    }

    @Test fun youtubeShortsPlayerIsBlocked() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(0, 0, W, 2250), id = "reel_recycler")
        ytBottomBar(t, root, shortsSelected = true)
        assertEquals("yt_player", eval(YOUTUBE, t).block)
        assertNull(eval(YOUTUBE, t, ALL - "yt_player").block)
    }

    @Test fun youtubeShelfAndTabAreCovered() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        val feed = t.add(root, Box(0, 200, W, 2250), id = "results")
        t.add(feed, Box(0, 200, W, 590), desc = "Normal video, 3 minutes - go to channel")
        val shelf = t.add(feed, Box(0, 600, W, 1500))
        t.add(shelf, Box(40, 620, 300, 700), text = "Shorts")
        t.add(shelf, Box(0, 720, 540, 1480), desc = "Cat does a backflip, 1.2M views - play Short")
        t.add(shelf, Box(540, 720, W, 1480), desc = "Katze, 900K Aufrufe – Short abspielen")
        t.add(feed, Box(0, 1510, W, 2200), desc = "Another normal video")
        ytBottomBar(t, root)
        val d = eval(YOUTUBE, t)
        assertNull(d.block)
        val shelfCovers = d.covers.filter { it.rule == "yt_shelf" }
        assertEquals(1, shelfCovers.size)
        assertEquals(Box(0, 600, W, 1500), shelfCovers[0].box)
        val tab = d.covers.single { it.rule == "yt_tab" }
        assertEquals(Box(216, 2250, 432, 2400), tab.box)
    }

    @Test fun youtubeShelfFallbackWithoutContainer() {
        // Header and thumbnails are siblings directly in the feed (no row container).
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        val feed = t.add(root, Box(0, 200, W, 2250))
        t.add(feed, Box(40, 620, 300, 700), text = "Shorts")
        t.add(feed, Box(0, 720, 540, 1480), desc = "Something - play Short")
        t.add(feed, Box(540, 720, W, 1480), desc = "Else - play Short")
        val d = eval(YOUTUBE, t, setOf("yt_shelf"))
        assertEquals(listOf(Box(0, 620, W, 1480)), d.covers.map { it.box })
    }

    @Test fun normalVideoPageIsLeftAlone() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(0, 0, W, 610), id = "watch_player")
        t.add(root, Box(0, 620, W, 900), text = "How to bake bread")
        t.add(root, Box(0, 920, W, 1400), desc = "Related video, 10 minutes")
        val d = eval(YOUTUBE, t)
        assertNull(d.block); assertTrue(d.covers.isEmpty())
    }

    private fun igBar(t: Tree, root: Int, selected: String) {
        val bar = t.add(root, Box(0, 2260, W, 2400), id = "tab_bar")
        listOf("feed_tab" to "Home", "search_tab" to "Search and explore", "creation_tab" to "Create",
            "clips_tab" to "Reels", "profile_tab" to "Profile").forEachIndexed { i, (id, l) ->
            t.add(bar, Box(i * 216, 2260, (i + 1) * 216, 2400), id = id, desc = l, selected = id == selected, clickable = true)
        }
    }

    @Test fun instagramReelsTabIsBlocked() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(0, 0, W, 2260), id = "clips_viewer_view_pager")
        igBar(t, root, "clips_tab")
        assertEquals("ig_viewer", eval(INSTAGRAM, t).block)
    }

    @Test fun instagramFullscreenReelWithoutTabBarIsBlocked() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(0, 0, W, H), id = "clips_viewer_container")
        assertEquals("ig_viewer", eval(INSTAGRAM, t).block)
    }

    @Test fun instagramFeedOnlyCoversReelsButton() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(0, 200, W, 2260), id = "list")
        igBar(t, root, "feed_tab")
        val d = eval(INSTAGRAM, t, ALL - "ig_feed_reels")
        assertNull(d.block)
        assertEquals(listOf(Box(648, 2260, 864, 2400)), d.covers.map { it.box })
    }

    @Test fun instagramExploreGridIsCoveredUntilTyping() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(40, 120, 1040, 230), id = "action_bar_search_edit_text", text = "Search", hint = true, editable = true)
        t.add(root, Box(0, 240, W, 2260), id = "recycler_view")
        igBar(t, root, "search_tab")
        val d = eval(INSTAGRAM, t)
        assertEquals(Box(0, 236, W, 2260), d.covers.single { it.rule == "ig_explore" }.box)

        val typing = Tree()
        val r2 = typing.add(-1, Box(0, 0, W, H))
        typing.add(r2, Box(40, 120, 1040, 230), id = "action_bar_search_edit_text", text = "anna", editable = true, focused = true)
        typing.add(r2, Box(0, 240, W, 2260), id = "row_search_user_container")
        igBar(typing, r2, "search_tab")
        assertTrue(eval(INSTAGRAM, typing).covers.none { it.rule == "ig_explore" })

        // Results shown after the keyboard closed: query text stays, nothing focused.
        val results = Tree()
        val r3 = results.add(-1, Box(0, 0, W, H))
        results.add(r3, Box(40, 120, 1040, 230), id = "action_bar_search_edit_text", text = "anna", editable = true)
        igBar(results, r3, "search_tab")
        assertTrue(eval(INSTAGRAM, results).covers.none { it.rule == "ig_explore" })
    }

    @Test fun instagramChatIsRecognised() {
        val t = Tree()
        val root = t.add(-1, Box(0, 0, W, H))
        t.add(root, Box(0, 2200, W, 2350), id = "row_thread_composer_edittext", editable = true)
        val d = eval(INSTAGRAM, t)
        assertTrue(d.inChat); assertNull(d.block)
    }

    @Test fun mergeJoinsTouchingBoxes() {
        val m = Engine.merge(listOf(Box(0, 0, 10, 10), Box(12, 0, 20, 10), Box(100, 100, 110, 110)))
        assertEquals(2, m.size)
        assertTrue(Box(0, 0, 20, 10) in m)
    }
}

class GateTest {
    @Test fun phraseIgnoresCaseAndPunctuation() {
        val p = Phrase.build("Instagram", Reason.MESSAGE, "", false)
        assertTrue(Phrase.matches(p.lowercase().replace(",", ""), p))
        assertTrue(Phrase.matches("  " + p.uppercase() + ". ", p))
        assertFalse(Phrase.matches(p.dropLast(3), p))
        assertFalse(Phrase.matches("", p))
    }

    @Test fun pasteIsRejected() {
        assertTrue(Phrase.acceptEdit("I am", "I am "))
        assertTrue(Phrase.acceptEdit("I am", "I"))
        assertFalse(Phrase.acceptEdit("I", "I am opening Instagram"))
        // Swipe typing commits one word at a time.
        assertTrue(Phrase.acceptEdit("I am ", "I am opening "))
        assertFalse(Phrase.acceptEdit("", "I am opening Instagram on purpose"))
    }

    @Test fun customPhraseAndEscalation() {
        assertEquals("Open TikTok? Really", Phrase.build("TikTok", Reason.BORED, "Open {app}? Really", false))
        assertTrue(Phrase.build("X", Reason.SEARCH, "", true).length > Phrase.build("X", Reason.SEARCH, "", false).length)
        assertEquals(10, Escalation.waitSeconds(10, 0, true))
        assertEquals(25, Escalation.waitSeconds(10, 3, true))
        assertEquals(60, Escalation.waitSeconds(10, 30, true))
        assertEquals(10, Escalation.waitSeconds(10, 30, false))
    }

    @Test fun unlockExpiresAndRelocksAfterLeaving() {
        var now = 0L
        val u = Unlocks({ now }, grace = 45_000)
        u.onForeground("ig", true)
        assertFalse(u.isUnlocked("ig"))
        u.unlock("ig", 5)
        assertTrue(u.isUnlocked("ig"))
        // Short trip to the camera: still unlocked.
        now = 10_000; u.onForeground("camera", true)
        now = 30_000; u.onForeground("ig", true)
        assertTrue(u.isUnlocked("ig"))
        // Long trip away: locked again.
        now = 40_000; u.onForeground("launcher", true)
        now = 120_000; u.onForeground("ig", true)
        assertFalse(u.isUnlocked("ig"))
        // Saved unlocks from an impossible future (clock changed) are dropped.
        val r = Unlocks({ now })
        r.restore(mapOf("a" to now + 5 * 60_000, "b" to now + 3 * 3600_000, "c" to now - 1))
        assertEquals(setOf("a"), r.until.keys)
        // Time runs out.
        u.unlock("ig", 1)
        now += 61_000
        assertFalse(u.isUnlocked("ig"))
    }

    @Test fun appSettingsWinOverGlobal() {
        val g = Config(waitSeconds = 10, minutes = 5, pinHash = "x:y")
        val c = g.withOverride("ig") { it.copy(waitSeconds = 30, askPin = false) }
        assertEquals(30, c.effective("ig").waitSeconds)
        assertEquals(5, c.effective("ig").minutes)
        assertFalse(c.effective("ig").askPin)
        assertEquals(10, c.effective("yt").waitSeconds)
        assertTrue(c.effective("yt").askPin)
        // Resetting every value removes the entry.
        assertTrue(c.withOverride("ig") { dev.bulu.detour.data.AppOverride() }.overrides.isEmpty())
        // Strict mode: shorter wait or dropping the PIN loosens, longer wait does not.
        val e = c.effective("ig")
        assertTrue(e.loosenedBy(e.copy(waitSeconds = 20)))
        assertFalse(e.loosenedBy(e.copy(waitSeconds = 40, minutes = 2)))
        assertTrue(g.effective("yt").loosenedBy(g.effective("yt").copy(askPin = false)))
        // Survives saving.
        assertEquals(c, Config.fromJson(c.toJson()))
    }

    @Test fun dayKeepsPerAppCounts() {
        val d = dev.bulu.detour.data.Day(opens = 2).withApp("ig") { it.copy(opens = 2, turnedBack = 3) }
        val back = dev.bulu.detour.data.Day.from(org.json.JSONObject(d.toJson().toString()))
        assertEquals(d, back)
        assertEquals(3, back.app("ig").turnedBack)
        assertEquals(0, back.app("yt").opens)
    }

    @Test fun configRoundTrip() {
        val c = Config(guarded = setOf("a", "b"), waitSeconds = 20, strict = true, ownMotivations = listOf("Go outside"),
            rules = Config().rules + ("ig_feed_reels" to true), signals = Config().signals + ("yt_labels" to listOf("Shorts", "Kurz")))
        val back = Config.fromJson(c.toJson())
        assertEquals(c, back)
        assertEquals(Config(), Config.fromJson("garbage"))
    }
}
