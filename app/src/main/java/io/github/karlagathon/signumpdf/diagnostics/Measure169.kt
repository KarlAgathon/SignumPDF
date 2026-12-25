package io.github.karlagathon.signumpdf.diagnostics

/** 1.6.9: the arithmetic of the resource measurements — no Android in here, so it can be tested */
internal object Measure169 {
    /** one finished scan, in milliseconds; only scans where every step was seen are kept */
    data class Scan(val opening: Long, val framing: Long, val processing: Long, val saving: Long, val taps: Int, val retakes: Int) {
        val total: Long get() = opening + framing + processing + saving
    }

    /** follows one visit of the scanner; a step that was not seen leaves the whole scan uncounted */
    class Clock {
        private var entered = -1L
        private var ready = -1L
        private var shot = -1L
        private var shown = -1L
        private var taps = 0
        private var retakes = 0

        fun enter(now: Long) { leave(); entered = now }
        fun leave() { entered = -1; ready = -1; shot = -1; shown = -1; taps = 0; retakes = 0 }
        fun ready(now: Long) { if (entered >= 0 && ready < 0) ready = now }
        fun shot(now: Long) { if (ready >= 0 && shot < 0) shot = now }
        fun shown(now: Long) { if (shot >= 0 && shown < 0) shown = now }
        fun tap() { if (entered >= 0) taps++ }
        fun retake() { if (entered >= 0) retakes++ }
        fun done(now: Long): Scan? {
            val scan = if (shown >= 0) Scan(ready - entered, shot - ready, shown - shot, now - shown, taps, retakes) else null
            leave()
            return scan
        }
    }

    fun average(scans: List<Scan>): Scan? {
        if (scans.isEmpty()) return null
        val n = scans.size
        return Scan(scans.sumOf { it.opening } / n, scans.sumOf { it.framing } / n, scans.sumOf { it.processing } / n, scans.sumOf { it.saving } / n,
            Math.round(scans.sumOf { it.taps }.toFloat() / n), Math.round(scans.sumOf { it.retakes }.toFloat() / n))
    }

    /** percent of the whole phone (all cores together = 100) */
    fun cpu(cpuMs: Long, wallMs: Long, cores: Int): Int? =
        if (wallMs <= 0 || cores <= 0 || cpuMs < 0) null else (cpuMs * 100 / (wallMs * cores)).toInt().coerceIn(0, 100)

    /** battery percent used per ten minutes; null until there is enough to say something */
    fun perTenMinutes(dropPercent: Int, ms: Long): Float? = if (ms < 3 * 60_000L) null else dropPercent * 600_000f / ms

    /** "came back" = at most a tenth above what it was before the scanner */
    fun cameBack(beforeKib: Long, afterKib: Long): Boolean = afterKib <= beforeKib + beforeKib / 10
}
