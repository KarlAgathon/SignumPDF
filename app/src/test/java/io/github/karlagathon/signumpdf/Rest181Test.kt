package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Patient163
import io.github.karlagathon.signumpdf.scan.Rest181
import io.github.karlagathon.signumpdf.scan.Speed178
import io.github.karlagathon.signumpdf.scan.SteadyGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

/** Leo 27.12.2026: papers on a patterned table cloth; with the real gate, the real patience and the four speeds */
class Rest181Test {
    private val paper = floatArrayOf(.15f, .15f, .85f, .15f, .85f, .85f, .15f, .85f)
    private class Out(val wrong: Int, val late: Int, val focus: Double, val seconds: Double, val longest: Long)

    private fun scan(speed: Speed178, odd: Double, oddWhileFocusing: Double, answers: Boolean = true, n: Int = 1_500): Out {
        val r = Random(7); var wrong = 0; var late = 0; var asks = 0; var time = 0L; var worst = 0L; val view = IntArray(64) { 100 }
        repeat(n) {
            val gate = SteadyGate(.022f, 650L, 4); val patient = Patient163 { _, _, _, _ -> false }; val rest = Rest181()
            var now = 100_000L; var until = 0L; var open = -1; var stable = false; var done = false
            while (!done) {
                now += 130 + r.nextInt(60); assertTrue("never", now < 120_000L)
                if (open >= 0 && now >= until) { if (answers) rest.focus(open, true); open = -1 }
                val q = FloatArray(8) { paper[it] + (r.nextGaussian() * .003).toFloat() }
                if (r.nextDouble() < if (now < until) oddWhileFocusing else odd) { val c = r.nextInt(4); val d = .05f + r.nextFloat() * .08f; for (k in 0..1) q[c * 2 + k] += if (q[c * 2 + k] < .5f) -d else d }
                patient.feed(view, 8, false, true, now, stable); gate.feed(q, now); rest.see(q); stable = gate.ready; val smooth = gate.outline
                if (rest.may(stable || patient.ready, stable, smooth, false, speed.calm, speed.longest(false), now) { open = it; until = now + 600; asks++ }) {
                    done = true; val used = (if (stable) smooth else rest.outline)!!
                    if ((0..7).any { abs(used[it] - paper[it]) > .025f }) wrong++
                    if (rest.gaveUp) late++; time += now - 100_000L; worst = maxOf(worst, now - 100_000L)
                }
            }
        }
        return Out(wrong, late, asks.toDouble() / n, time / 1000.0 / n, worst)
    }

    @Test fun aJumpNeverTakesThePicture() {
        for (v in Speed178.entries) for ((odd, busy) in listOf(.01 to .05, .08 to .08, .08 to .40)) {
            val o = scan(v, odd, busy); println("$v $odd/$busy wrong ${o.wrong} late ${o.late} focus ${o.focus} s ${o.seconds} longest ${o.longest}")
            assertTrue("$v $odd wrong ${o.wrong}", o.wrong <= 15); assertTrue("$v focus ${o.focus}", o.focus < 1.2); assertTrue("$v ${o.longest}", o.longest < 11_000)
        }
    }

    @Test fun aCameraThatNeverAnswersStillTakesIt() { for (v in Speed178.entries) assertTrue(scan(v, .01, .01, answers = false, n = 200).longest < 9_000) }

    @Test fun aVeryRestlessOutlineIsTakenInTheEnd() { for (v in Speed178.entries) { val o = scan(v, .30, .50, n = 600); println("$v restless wrong ${o.wrong} s ${o.seconds}"); assertTrue("${o.wrong}", o.wrong < 60) } }

    @Test fun aQuietPaperKeepsTheChosenSpeed() {
        var before = 0.0
        for (v in Speed178.entries) { val o = scan(v, .0, .0, n = 200); assertEquals(0, o.wrong); assertEquals(0, o.late); assertTrue("$v ${o.seconds}", o.seconds > before && o.seconds < v.rest / 10.0 + 1.3); before = o.seconds }
    }

    @Test fun theMiddleOfTheOutlinesIgnoresOneJump() {
        val r = Rest181(); repeat(5) { r.see(paper) }; r.see(FloatArray(8) { paper[it] + .2f }); assertTrue(r.outline!!.contentEquals(paper)); r.see(null); assertEquals(null, r.outline)
    }
}
