package io.github.karlagathon.signumpdf.scan

/**
 * 1.7.5 (owner 25.12.2026: the page he was looking at waited behind three others): pages are still rendered one at a
 * time, but who is waited for goes first. A page on the screen, a save or a send come before the small pictures, and
 * those before work done ahead. What is already running is finished. The same thread may take the turn again.
 */
class Turn175 {
    private class Waiting(val rank: Int, val number: Long)
    private val line = ArrayList<Waiting>()
    private var owner: Thread? = null
    private var depth = 0
    private var numbers = 0L
    /** the rank of this thread's work; nothing set = somebody is waiting for it */
    private val rank = ThreadLocal<Int>()

    /** everything [block] renders waits with this rank */
    fun <T> at(value: Int, block: () -> T): T {
        val before = rank.get(); rank.set(value)
        try { return block() } finally { rank.set(before) }
    }

    fun <T> take(block: () -> T): T {
        enter()
        try { return block() } finally { leave() }
    }

    @Synchronized fun waiting(): Int = line.size

    private fun enter() {
        val me = Thread.currentThread()
        synchronized(this) {
            if (owner === me) { depth++; return }
            val mine = Waiting(rank.get() ?: NOW, numbers++)
            line.add(mine)
            var interrupted = false
            while (owner != null || line.any { it.rank < mine.rank || (it.rank == mine.rank && it.number < mine.number) })
                try { (this as Object).wait() } catch (e: InterruptedException) { interrupted = true }
            line.remove(mine); owner = me; depth = 1
            if (interrupted) me.interrupt()
        }
    }

    private fun leave() {
        synchronized(this) { if (--depth == 0) { owner = null; (this as Object).notifyAll() } }
    }

    companion object {
        const val NOW = 0
        const val SMALL = 1
        const val AHEAD = 2
        val pages = Turn175()
    }
}
