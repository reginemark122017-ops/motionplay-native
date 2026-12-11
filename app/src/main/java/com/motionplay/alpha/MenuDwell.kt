package com.motionplay.alpha

internal class MenuDwell {
    var target: String? = null
        private set
    private var side: Int? = null
    private var started = 0L
    private var blocked = emptySet<String>()

    fun reset() {
        target = null
        side = null
        blocked = emptySet()
    }

    fun requireExit(hits: Map<Int, String>) {
        reset()
        blocked = hits.values.toSet()
    }

    fun tap(id: String) {
        target = null
        side = null
        blocked = blocked + id
    }

    fun update(hits: Map<Int, String>, now: Long, dwellMs: Int): String? {
        blocked = blocked.filterTo(mutableSetOf()) { it in hits.values }
        val next = hits.entries.firstOrNull { it.key == side && it.value == target }
            ?: hits.entries.firstOrNull { it.value !in blocked }
        if (next?.key != side || next?.value != target) {
            side = next?.key
            target = next?.value
            started = now
        }
        if (next == null || now - started < dwellMs) return null
        val selected = next.value
        blocked = blocked + selected
        target = null
        side = null
        return selected
    }

    fun progress(id: String, now: Long, dwellMs: Int): Float =
        if (id == target) ((now - started).toFloat() / dwellMs).coerceIn(0f, 1f) else 0f
}
