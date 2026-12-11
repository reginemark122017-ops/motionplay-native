package com.motionplay.alpha

internal class MenuDwell {
    var target: String? = null
        private set
    private var side: Int? = null
    private var started = 0L
    private val blocked = mutableMapOf<String, Long>()

    fun reset() {
        target = null
        side = null
        blocked.clear()
    }

    fun requireExit(hits: Map<Int, String>, now: Long) {
        reset()
        for (id in hits.values) blocked[id] = now
    }

    fun tap(id: String, now: Long) {
        target = null
        side = null
        // Touch temporarily suspends dwell, so start the release grace after that interval.
        blocked[id] = now + 500
    }

    fun update(hits: Map<Int, String>, now: Long, dwellMs: Int): String? {
        val occupied = hits.values
        blocked.entries.removeAll { (id, lastSeen) -> id !in occupied && now - lastSeen >= 180 }
        for (id in occupied) if (id in blocked) blocked[id] = now
        val next = hits.entries.firstOrNull { it.key == side && it.value == target }
            ?: hits.entries.firstOrNull { it.value !in blocked }
        if (next?.key != side || next?.value != target) {
            side = next?.key
            target = next?.value
            started = now
        }
        if (next == null || now - started < dwellMs) return null
        val selected = next.value
        blocked[selected] = now
        target = null
        side = null
        return selected
    }

    fun progress(id: String, now: Long, dwellMs: Int): Float =
        if (id == target) ((now - started).toFloat() / dwellMs).coerceIn(0f, 1f) else 0f
}
