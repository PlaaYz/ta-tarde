package dev.tatarde.bateria.domain

enum class EvType { FG_START, FG_STOP, BG_START, BG_STOP, SCREEN_ON, SCREEN_OFF }

/** One usage event. [key] tells apart parallel sessions of one app (activity or service class). */
data class Ev(val ts: Long, val pkg: String, val type: EvType, val key: String = "")

data class AppUse(val fgMs: Long, val bgMs: Long, val bgScreenOffMs: Long) {
    val total: Long get() = fgMs + bgMs
    operator fun plus(o: AppUse) = AppUse(fgMs + o.fgMs, bgMs + o.bgMs, bgScreenOffMs + o.bgScreenOffMs)
}

data class WindowUse(val screenOnMs: Long, val apps: Map<String, AppUse>)

object Usage {
    private data class Span(val a: Long, val b: Long)

    /**
     * Folds events inside [from, to) into time per app. A stop with no start in the window is
     * taken as running since [from]; a start with no stop runs until [to]. Parallel sessions of
     * one app (two activities, two services) are counted once.
     */
    fun aggregate(events: List<Ev>, from: Long, to: Long, screenOnAtStart: Boolean): WindowUse {
        val sorted = events.filter { it.ts in from until to }.sortedBy { it.ts }

        val screenOn = screenSpans(sorted, from, to, screenOnAtStart)
        val fg = spans(sorted, from, to, EvType.FG_START, EvType.FG_STOP)
        val bg = spans(sorted, from, to, EvType.BG_START, EvType.BG_STOP)

        val screenOff = complement(screenOn, from, to)
        val apps = (fg.keys + bg.keys).associateWith { p ->
            val fgs = fg[p].orEmpty()
            val bgs = bg[p].orEmpty()
            AppUse(fgs.sumOf { it.b - it.a }, bgs.sumOf { it.b - it.a }, overlap(bgs, screenOff))
        }.filterValues { it.total > 0 }

        return WindowUse(screenOn.sumOf { it.b - it.a }, apps)
    }

    private fun screenSpans(ev: List<Ev>, from: Long, to: Long, onAtStart: Boolean): List<Span> {
        val out = ArrayList<Span>()
        val screen = ev.filter { it.type == EvType.SCREEN_ON || it.type == EvType.SCREEN_OFF }
        // the first event tells the state before it better than the stored flag
        var on = screen.firstOrNull()?.let { it.type == EvType.SCREEN_OFF } ?: onAtStart
        var since = from
        for (e in screen) {
            if (e.type == EvType.SCREEN_ON && !on) { on = true; since = e.ts }
            if (e.type == EvType.SCREEN_OFF && on) { on = false; out += Span(since, e.ts) }
        }
        if (on) out += Span(since, to)
        return out
    }

    private fun spans(ev: List<Ev>, from: Long, to: Long, start: EvType, stop: EvType): Map<String, List<Span>> {
        val open = HashMap<String, MutableSet<String>>()
        val since = HashMap<String, Long>()
        val seen = HashSet<String>()
        val out = HashMap<String, MutableList<Span>>()

        for (e in ev) {
            if (e.type != start && e.type != stop) continue
            val keys = open.getOrPut(e.pkg) { HashSet() }
            if (e.type == start) {
                if (keys.isEmpty()) since[e.pkg] = e.ts
                keys += e.key
            } else {
                if (e.key in keys) {
                    keys -= e.key
                } else if (keys.isEmpty() && e.pkg !in seen) {
                    // was already running when the window opened
                    out.getOrPut(e.pkg) { ArrayList() } += Span(from, e.ts)
                    seen += e.pkg
                    continue
                } else {
                    continue
                }
                if (keys.isEmpty()) out.getOrPut(e.pkg) { ArrayList() } += Span(since.getValue(e.pkg), e.ts)
            }
            seen += e.pkg
        }
        for ((p, keys) in open) if (keys.isNotEmpty()) out.getOrPut(p) { ArrayList() } += Span(since.getValue(p), to)
        return out
    }

    private fun complement(on: List<Span>, from: Long, to: Long): List<Span> {
        val out = ArrayList<Span>()
        var cur = from
        for (s in on.sortedBy { it.a }) {
            if (s.a > cur) out += Span(cur, s.a)
            cur = maxOf(cur, s.b)
        }
        if (cur < to) out += Span(cur, to)
        return out
    }

    private fun overlap(a: List<Span>, b: List<Span>): Long =
        a.sumOf { x -> b.sumOf { y -> (minOf(x.b, y.b) - maxOf(x.a, y.a)).coerceAtLeast(0) } }
}
