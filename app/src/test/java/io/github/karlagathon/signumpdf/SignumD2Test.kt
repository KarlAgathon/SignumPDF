package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.SignumD2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.7: an invented yellow form under dim light: the paper turns white, what is printed on it stays. */
class SignumD2Test {
    private val w = 600
    private val h = 800
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private val page: IntArray = IntArray(w * h) { rgb(180, 165, 100) }.also { px ->
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) { for (y in y0 until y1) for (x in x0 until x1) px[y * w + x] = c }
        fill(20, 40, 50, 760, rgb(75, 30, 80))                                    // a purple stripe
        for (line in 0 until 8) for (k in 0 until 30) fill(100 + k * 14, 120 + line * 30, 104 + k * 14, 134 + line * 30, rgb(30, 28, 18))
        fill(200, 500, 360, 600, rgb(135, 124, 75))                               // a grey printed mark
        fill(400, 500, 520, 600, rgb(170, 156, 94))                               // a very faint one behind the text
        SignumD2.clean(px, w, h)
    }
    private fun at(x: Int, y: Int) = page[y * w + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }

    @Test fun theYellowPaperTurnsWhite() {
        for ((x, y) in listOf(70 to 70, 560 to 60, 300 to 700, 560 to 400)) assertEquals("$x,$y", Triple(255, 255, 255), at(x, y))
    }

    @Test fun theStripeKeepsItsColour() {
        val (r, g, b) = at(35, 400)
        assertTrue("$r $g $b", g < r - 30 && g < b - 30 && b < 230)
    }

    @Test fun textIsDarkAGreyMarkStaysAndAFaintOneGoes() {
        assertTrue(at(101, 126).first < 60)
        val mark = at(280, 550).second
        assertTrue("$mark", mark in 130..235)
        assertEquals(255, at(460, 550).second)
    }

    /** an invented green card with light lettering, darker towards one side: it stays green and the lettering light */
    @Test fun aCardInOneColourKeepsIt() {
        val card = IntArray(w * h) { i ->
            val x = i % w; val y = i / w; val k = 1f - .45f * x / w
            if (y in 350..420 && x in 80..520 && (x / 14) % 2 == 0) rgb((205 * k).toInt(), (212 * k).toInt(), (235 * k).toInt()) else rgb((70 * k).toInt(), (140 * k).toInt(), (108 * k).toInt())
        }
        SignumD2.clean(card, w, h)
        fun of(x: Int, y: Int) = card[y * w + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        for (x in listOf(40, 300, 560)) { val (r, g, b) = of(x, 650); assertTrue("$x: $r $g $b", g > r + 45 && g > b + 15 && g in 78..200) }
        // 1.7.8 (owner prefers it close to the photo): half of the light is taken out, not all of it
        assertTrue("more even light", kotlin.math.abs(of(40, 650).second - of(560, 650).second) < 48)
        val fresh = of(300, 650); assertTrue("fresher, not neon: $fresh", (fresh.second - fresh.first) / fresh.second.toFloat() in .51f..(.75f))
        val (r, g, b) = of(88, 385); assertTrue("lettering $r $g $b", minOf(r, g, b) > of(40, 650).second + 25)
    }

    /** thin pens on white paper in dim light: each keeps its colour, black stays black */
    @Test fun pensKeepTheirColour() {
        val inks = listOf(rgb(85, 38, 50), rgb(40, 84, 52), rgb(42, 50, 98), rgb(34, 33, 32))
        val sheet = IntArray(w * h) { rgb(160, 160, 158) }
        for ((n, ink) in inks.withIndex()) for (k in 0 until 12) for (y in 100 + n * 150 + k * 9..101 + n * 150 + k * 9) for (x in 80 until 500) sheet[y * w + x] = ink
        SignumD2.clean(sheet, w, h)
        fun of(n: Int) = sheet[(145 + n * 150) * w + 300].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        of(0).let { (r, g, b) -> assertTrue("red $r $g $b", r > 125 && r > g + 60 && r > b + 45) }
        of(1).let { (r, g, b) -> assertTrue("green $r $g $b", g > r + 45 && g > b + 30) }
        of(2).let { (r, g, b) -> assertTrue("blue $r $g $b", b > r + 60 && b > g + 50) }
        of(3).let { (r, g, b) -> assertTrue("black $r $g $b", maxOf(r, g, b) < 50) }
    }

    /** 1.7.8: thin blue ballpoint on a ruled line; the camera saw every second piece of it nearly black. The whole stroke is blue, calm and not black; the rule and black print stay black */
    @Test fun aBlueSignatureIsBlueAlongTheWholeStroke() {
        val sheet = IntArray(w * h) { rgb(176, 172, 166) }
        for (k in 0 until 14) for (x in 100 until 330) { val y = 200 + k * 9 + (x - 100) % 18 / 6; for (d in 0..1) sheet[(y + d) * w + x] = if ((x / 9 + k) % 2 == 0) rgb(38, 44, 84) else rgb(33, 33, 38) }
        for (x in 60 until 560) for (d in 0..1) sheet[(260 + d) * w + x] = rgb(30, 29, 28)
        for (k in 0 until 10) for (x in 100 until 400) if ((x / 5) % 3 != 0) for (d in 0..2) sheet[(500 + k * 14 + d) * w + x] = rgb(31, 30, 29)
        SignumD2.clean(sheet, w, h)
        fun of(x: Int, y: Int) = sheet[y * w + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        var ink = 0; var blue = 0
        for (k in 1 until 13) for (x in 110 until 320 step 3) { val y = 200 + k * 9 + (x - 100) % 18 / 6; if (y in 256..264) continue; val (r, g, b) = of(x, y); ink++; if (b > r + 35 && b > g + 35 && b < 190) blue++ }
        assertTrue("$blue of $ink", blue > ink * .97)
        for (x in listOf(450, 520)) { val (r, g, b) = of(x, 260); assertTrue("rule $r $g $b", maxOf(r, g, b) < 60 && b - r < 12) }
        for (x in listOf(111, 201, 306)) { val (r, g, b) = of(x, 543); assertTrue("print $r $g $b", maxOf(r, g, b) < 60 && b - r < 12) }
    }

    /** 1.7.8: the same invented letter once clear and once through a haze: black is black and the violet band as deep in both; without black print nothing is taken off */
    @Test fun aHazeIsTakenOffTheColours() {
        fun letter(haze: Float, print: Boolean) = IntArray(w * h) { i -> val x = i % w; val y = i / w
            val c = if (x in 40..80 && y in 40..760) intArrayOf(112, 62, 122) else if (print && y > 100 && (y / 6) % 3 == 0 && x in 120..520 && (x / 4) % 3 != 0) intArrayOf(8, 8, 8) else intArrayOf(205, 200, 190)
            val t = intArrayOf(205, 200, 190).mapIndexed { k, full -> (c[k] * (1 - haze) + full * haze).toInt() }; rgb(t[0], t[1], t[2]) }.also { SignumD2.clean(it, w, h) }
        fun band(p: IntArray) = p[400 * w + 60].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        val clear = band(letter(0f, true)); val hazy = band(letter(.22f, true)); val alone = band(letter(.22f, false))
        assertTrue("$clear $hazy", kotlin.math.abs(clear.first - hazy.first) < 14 && kotlin.math.abs(clear.second - hazy.second) < 14 && kotlin.math.abs(clear.third - hazy.third) < 14)
        assertTrue("$clear $alone", alone.second > clear.second + 25)
    }

    /** 1.7.8: glare on yellowish paper is white, not blue */
    @Test fun glareStaysWhite() {
        val sheet = IntArray(w * h) { i -> if (i % w < 40 && i / w < 60) rgb(255, 255, 255) else rgb(226, 218, 190) }
        SignumD2.clean(sheet, w, h)
        assertEquals(rgb(255, 255, 255), sheet[20 * w + 15])
    }

    /** 1.7.8: a red letterhead that is lit more strongly than the paper below it stays red and does not turn pink */
    @Test fun aBrightLetterheadKeepsItsRed() {
        val letter = IntArray(w * h) { i -> val x = i % w; val y = i / w
            if (y in 14..100 && x in 12..587) rgb(225, 72, 90) else if (y > 130 && (y / 12) % 3 == 0 && x in 80..500 && (x / 4) % 3 != 0) rgb(40, 40, 40) else rgb(170, 168, 160) }
        SignumD2.clean(letter, w, h)
        val c = letter[60 * w + 300]; val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255
        assertTrue("$r $g $b", r in 170..212 && g < r * .36f && b < r * .47f)
    }

    /** owner 26.12.2026: every printed colour a little darker, but yellow and orange markers stay clean, or they turn olive and brown */
    @Test fun strongColoursGetDeeperMarkersStayClean() {
        assertEquals(.22f, SignumD2.tint(.75f, .35f, .6f), .001f)
        assertEquals(0f, SignumD2.tint(1f, .45f, .93f), .001f) // yellow marker
        assertEquals(0f, SignumD2.tint(.9f, .84f, .7f), .001f) // grey and pale paper
        assertTrue(SignumD2.tint(.28f, .1f, .15f) < .06f) // dark already
    }

    /** owner's four pens under a warm lamp: black ink is brown in the photo and must come out black, red stays red, blue stays blue */
    @Test fun blackInkUnderAWarmLampIsNotBrown() {
        val inks = listOf(rgb(66, 58, 84), rgb(136, 70, 58), rgb(84, 64, 44), rgb(78, 60, 42))
        val sheet = IntArray(w * h) { rgb(200, 184, 160) }
        for ((n, ink) in inks.withIndex()) for (k in 0 until 12) for (y in 100 + n * 150 + k * 9..101 + n * 150 + k * 9) for (x in 80 until 500) if (x / 20 % 4 != 3) sheet[y * w + x] = ink
        SignumD2.clean(sheet, w, h)
        fun of(n: Int) = sheet[(145 + n * 150) * w + 285].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        for (n in 2..3) of(n).let { (r, g, b) -> assertTrue("black $n: $r $g $b", maxOf(r, g, b) - minOf(r, g, b) < 26) }
        of(1).let { (r, g, b) -> assertTrue("red $r $g $b", r > g + 60 && r > b + 60) }
        of(0).let { (r, g, b) -> assertTrue("blue $r $g $b", b > r + 25 && b > g + 25) }
    }

    /** owner's second test under strong lamps: values measured in his photo. Blue ink is nearly black there and must be blue along the whole word, in the small preview and in the full picture */
    @Test fun nearlyBlackBlueInkIsBlueInEverySize() {
        val paper = Triple(204, 192, 172)
        fun of(r: Float, g: Float, b: Float) = rgb((paper.first * r).toInt(), (paper.second * g).toInt(), (paper.third * b).toInt())
        val inks = listOf(of(.379f, .363f, .402f), of(.626f, .505f, .478f), of(.396f, .376f, .353f), of(.443f, .428f, .385f))
        for (k in 1..2) { val ww = w * k; val hh = h * k; val noise = java.util.Random(7)
            val sheet = IntArray(ww * hh) { rgb(paper.first, paper.second, paper.third) }
            for ((n, ink) in inks.withIndex()) for (q in 0 until 12) for (y in (100 + n * 150 + q * 9) * k until (102 + n * 150 + q * 9) * k) for (x in 80 * k until 500 * k) if (x / k / 7 % 3 != 2) {
                val c = IntArray(3) { ((ink shr (16 - 8 * it) and 255) + noise.nextInt(17) - 8).coerceIn(0, 255) }
                sheet[y * ww + x] = rgb(c[0], c[1], c[2]) }
            SignumD2.clean(sheet, ww, hh)
            fun share(n: Int, ok: (Int, Int, Int) -> Boolean): Float { var all = 0; var good = 0
                for (y in (100 + n * 150) * k until (210 + n * 150) * k) for (x in 80 * k until 500 * k) { val p = sheet[y * ww + x]; val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255; if (minOf(r, g, b) < 150) { all++; if (ok(r, g, b)) good++ } }
                return good / all.coerceAtLeast(1).toFloat() }
            assertTrue("blue $k: ${share(0) { r, g, b -> b > maxOf(r, g) + 20 }}", share(0) { r, g, b -> b > maxOf(r, g) + 20 } > .9f)
            assertTrue("red $k", share(1) { r, g, b -> r > maxOf(g, b) + 40 } > .9f)
            for (n in 2..3) assertTrue("black $k $n", share(n) { r, g, b -> maxOf(r, g, b) - minOf(r, g, b) < 30 } > .95f)
        }
    }

    @Test fun aWordIsJudgedAgainstTheBlackInkOfItsPage() {
        fun word(r: Float, g: Float, b: Float) = SignumD2.Word(r, g, b, 900f)
        val blue = word(.379f, .363f, .402f); val red = word(.626f, .505f, .478f); val black = word(.396f, .376f, .353f); val brown = word(.40f, .34f, .29f); val caption = word(.60f, .53f, .56f)
        SignumD2.decide(listOf(blue, red, black, brown, caption))
        assertTrue(blue.pen > .9f && red.pen > .9f); for (p in listOf(black, brown, caption)) assertEquals(0f, p.pen, 0f); assertTrue(black.plain && brown.plain && !blue.plain && !red.plain)
        // the same faint blue beside black ink that is quite neutral is black writing in cool light (his list of signatures)
        val faint = word(.52f, .527f, .543f); SignumD2.decide(listOf(faint, word(.5f, .492f, .492f))); assertEquals(0f, faint.pen, 0f)
        // black print that gets bluish little by little is light, not a pen
        val print = (0..10).map { word(.40f, .40f, .40f + it * .005f) }; SignumD2.decide(print); for (p in print) assertEquals(0f, p.pen, 0f)
    }

    /** 1.7.8: an invented blue box under a warm lamp, darker band on top, big cream lettering: the letters turn white, the band stays darker */
    @Test fun aBlueBoxKeepsItsBandAndGetsWhiteLetters() {
        val box = IntArray(w * h) { i -> val x = i % w; val y = i / w
            if (y in 60..130 && x in 60..540 && (x / 24) % 2 == 0) rgb(228, 212, 184) else if (y < 230) rgb(32, 60, 104) else rgb(48, 92, 136) }
        SignumD2.clean(box, w, h)
        fun of(x: Int, y: Int) = box[y * w + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        val letter = of(60, 95); assertTrue("letter $letter", minOf(letter.first, letter.second, letter.third) > 225)
        val band = of(300, 200); val page = of(300, 500)
        assertTrue("band $band page $page", band.second < page.second - 12 && page.third > page.first + 60 && band.third > band.first + 45)
    }

    /** 1.7.8: small light letters on a dark blue field of a poster; the blue between them must not start to glow */
    @Test fun theFieldBetweenLightLettersStaysDark() {
        val poster = IntArray(w * h) { i -> val x = i % w; val y = i / w
            if (y in 500..760 && x in 250..580) { if (y in 600..612 && x in 280..540 && (x / 3) % 2 == 0) rgb(150, 155, 165) else rgb(22, 38, 78) } else rgb(172, 168, 160) }
        SignumD2.clean(poster, w, h)
        fun blue(x: Int, y: Int) = poster[y * w + x] and 255
        for (x in 286..534 step 6) for (k in 0..5) { val c = poster[606 * w + x + k]; if ((c shr 16 and 255) < 90) assertTrue("${x + k}: ${c and 255} beside ${blue(400, 700)}", (c and 255) < blue(400, 700) + 40) }
    }

    @Test fun aTinyPictureIsLeftAloneAndTheFilterIsForPaperOnly() {
        val tiny = IntArray(64) { rgb(1, 2, 3) }
        SignumD2.clean(tiny, 8, 8)
        assertEquals(rgb(1, 2, 3), tiny[0])
        assertTrue(ScanFilter.SIGNUM_D2.paperOnly)
        assertEquals(ScanFilter.SIGNUM_D, ScanFilter.documentOrder.last())
    }
}
