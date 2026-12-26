package io.github.karlagathon.signumpdf.scan

/**
 * 1.7.8 (owner's report 26.12.2026: every page was worked out twice in full size): a page is shown with the outline of the
 * camera while its final outline is still being looked for. The small picture comes at once, the full one waits for this.
 * It never waits longer than [LIMIT] ms, so a page is shown in full size even if the search should hang.
 */
object Settled178 {
    const val LIMIT = 4000L
    private val open = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun open(path: String) { open.add(path) }
    fun done(path: String) { open.remove(path) }
    fun waiting(path: String) = path in open

    suspend fun await(path: String, limit: Long = LIMIT) {
        var left = limit
        while (left > 0 && path in open) { kotlinx.coroutines.delay(25); left -= 25 }
    }
}
