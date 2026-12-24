package io.github.karlagathon.signumpdf.scan

/**
 * 1.6.3 (a tester, 24.12.2026: a paper takes much longer than before): what was added for difficult papers must not hold up a slower
 * phone. The heavy corner finder gets at most a third of the time, and a paper is taken a second time only when the first picture is
 * really soft, the camera is quick, and it helped before. Pure (tested).
 */
class Pace163 {
    @Volatile private var last = 0L
    private var useless = 0

    /** the heavy finder took [ms] */
    fun took(ms: Long) { last = ms }

    /** counted from the start of the last time, never sooner than [least] */
    fun wait(least: Long): Long = maxOf(least, last * 3)

    /** may a soft paper be taken once more? [ms] = what the first picture needed */
    fun again(ms: Long): Boolean = ms <= QUICK && useless < 2

    fun second(better: Boolean) { useless = if (better) 0 else useless + 1 }

    companion object { const val QUICK = 900L }
}
