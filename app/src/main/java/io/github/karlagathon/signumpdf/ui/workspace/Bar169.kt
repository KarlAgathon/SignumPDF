package io.github.karlagathon.signumpdf.ui.workspace

/**
 * 1.6.9 — what stands on the bar of a chosen object and what waits under "More": plain list work, no screen.
 * An entry is (key, stands on the bar). The ones on the bar come first, in their order; [LOCKED] is always there.
 */
internal object Bar169 {
    const val LOCKED = "delete"
    /** besides Delete: four places on an upright phone */
    const val MAX = 3

    fun merge(saved: List<Pair<String, Boolean>>?, default: List<Pair<String, Boolean>>): List<Pair<String, Boolean>> {
        if (saved == null) return tidy(default)
        val keys = default.map { it.first }.toSet()
        val kept = saved.filter { it.first in keys }.distinctBy { it.first }
        // something new (or not there last time) waits under More; Delete never does
        val added = default.filter { d -> kept.none { it.first == d.first } }.map { it.first to (it.first == LOCKED) }
        return tidy(kept + added)
    }

    private fun tidy(list: List<Pair<String, Boolean>>): List<Pair<String, Boolean>> {
        var room = MAX
        val all = list.map { (k, on) ->
            when {
                k == LOCKED -> k to true
                on && room > 0 -> { room--; k to true }
                else -> k to false
            }
        }
        return all.filter { it.second } + all.filter { !it.second }
    }

    /** off the bar, or onto it; a full bar makes room by sending its last one to More */
    fun toggle(order: List<Pair<String, Boolean>>, key: String): List<Pair<String, Boolean>> {
        if (key == LOCKED || order.none { it.first == key }) return order
        val wasOn = order.first { it.first == key }.second
        val bar = order.filter { it.second && it.first != key }.map { it.first }.toMutableList()
        val rest = order.filter { !it.second && it.first != key }.map { it.first }.toMutableList()
        if (wasOn) rest.add(0, key)
        else {
            if (bar.count { it != LOCKED } >= MAX) bar.last { it != LOCKED }.let { out -> bar.remove(out); rest.add(0, out) }
            bar.add(key)
        }
        return bar.map { it to true } + rest.map { it to false }
    }

    /** a drag inside one of the two parts */
    fun move(order: List<Pair<String, Boolean>>, onBar: Boolean, from: Int, to: Int): List<Pair<String, Boolean>> {
        val part = order.filter { it.second == onBar }.toMutableList()
        if (from !in part.indices || to !in part.indices || from == to) return order
        part.add(to, part.removeAt(from))
        val other = order.filter { it.second != onBar }
        return if (onBar) part + other else other + part
    }
}
