package io.github.karlagathon.signumpdf.scan

import android.graphics.Bitmap
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import kotlin.math.*

/** Version 1 of the internal camera recipe. Google pages never enter this pipeline. */
internal object OpenCvScanner {
    private var ready = false
    @Synchronized fun initialize(): Boolean {
        if (!ready) ready = try {
            if (!OpenCVLoader.initLocal()) false else {
                val probe = Mat.ones(2, 2, CvType.CV_8UC1)
                try { Core.countNonZero(probe) == 4 } finally { probe.release() }
            }
        } catch (_: LinkageError) { false } catch (_: RuntimeException) { false }
        return ready
    }

    private class Mats : AutoCloseable {
        private val owned = ArrayList<Mat>()
        fun <T : Mat> keep(mat: T): T = mat.also(owned::add)
        fun mat() = keep(Mat())
        override fun close() { owned.asReversed().forEach(Mat::release) }
    }

    enum class Quality { READY, NO_BOUNDARY, DARK, BRIGHT, BLURRED }
    /**
     * beta.23: the 12 x 16 page sample (mean removed) for an outline that came from a model rather than from
     * [analyze] — bilinear sampling inside the quad, so continuous scanning can still compare pages.
     */
    fun sceneOf(gray: IntArray, w: Int, h: Int, q: FloatArray): IntArray {
        val out = IntArray(192)
        for (j in 0 until 16) for (i in 0 until 12) {
            val u = (i + .5f) / 12f; val v = (j + .5f) / 16f
            val x = (1 - v) * ((1 - u) * q[0] + u * q[2]) + v * ((1 - u) * q[6] + u * q[4])
            val y = (1 - v) * ((1 - u) * q[1] + u * q[3]) + v * ((1 - u) * q[7] + u * q[5])
            val px = (x * (w - 1)).roundToInt().coerceIn(0, w - 1); val py = (y * (h - 1)).roundToInt().coerceIn(0, h - 1)
            var sum = 0; var n = 0
            for (dy in -2..2) for (dx in -2..2) { val yy = (py + dy).coerceIn(0, h - 1); val xx = (px + dx).coerceIn(0, w - 1); sum += gray[yy * w + xx]; n++ }
            out[j * 12 + i] = sum / n
        }
        val mean = out.average().roundToInt()
        for (k in out.indices) out[k] -= mean
        return out
    }

    /**
     * 1.4.0 (owner 16.12.2026: "first page instant, the second one it keeps searching"): paper pages only. [sceneOf] reads
     * one 5 x 5 pixel spot per cell; on a text page that spot lands on a letter or between lines depending on 1 px of
     * hand shake, so two frames of the SAME new page differed almost as much as two different pages and the page-turn
     * counter kept starting over. Here every cell is the average of 8 x 8 points spread over the whole cell (the text
     * density of that area), which stays put while the hand shakes. ID cards keep [sceneOf] unchanged.
     */
    fun layoutOf(gray: IntArray, w: Int, h: Int, q: FloatArray): IntArray {
        val out = IntArray(192)
        for (j in 0 until 16) for (i in 0 until 12) {
            var sum = 0
            for (sy in 0 until 8) for (sx in 0 until 8) {
                val u = (i + (sx + .5f) / 8f) / 12f; val v = (j + (sy + .5f) / 8f) / 16f
                val x = (1 - v) * ((1 - u) * q[0] + u * q[2]) + v * ((1 - u) * q[6] + u * q[4])
                val y = (1 - v) * ((1 - u) * q[1] + u * q[3]) + v * ((1 - u) * q[7] + u * q[5])
                val px = (x * (w - 1)).roundToInt().coerceIn(0, w - 1); val py = (y * (h - 1)).roundToInt().coerceIn(0, h - 1)
                sum += gray[py * w + px]
            }
            out[j * 12 + i] = sum / 64
        }
        val mean = out.average().roundToInt()
        for (k in out.indices) out[k] -= mean
        return out
    }

    data class Detection(val corners: FloatArray?, val quality: Quality, val scene: IntArray?,
                         /** another, clearly different page boundary scored almost as well (stacked sheets) */
                         val ambiguous: Boolean = false,
                         val meanLuminance: Double? = null,
                         val detail: Double? = null,
                         val reviewOuterBoundary: Boolean = false) {
        val goodQuality get() = quality == Quality.READY
    }

    /** 1.2.10: the detection of 1.2.4 again (owner's decision 08.12.2026); PASSPORT keeps its chip and uses the card
     *  detection of 1.2.4 with its own preferred ratio (125 × 88, 1.42) */
    enum class Profile(val minArea: Double, val aspectLimit: Double) {
        DOCUMENT(0.055, 8.0), CARD(0.025, 3.2), BOOK(0.055, 4.0),
        WHITEBOARD(0.055, 7.0), BUSINESS(0.025, 4.0), PASSPORT(0.025, 3.2)
    }

    /** RGB is optional for existing grayscale callers. All coordinates use the upright image.
     * Multiple complementary proposals are ranked by boundary evidence, not by largest area.
     * Never auto-crop a contour touching the image border or lacking four reliable sides. */
    fun analyze(gray: IntArray, w: Int, h: Int, rgb: IntArray? = null,
                profile: Profile = Profile.DOCUMENT, fairScanMask: ByteArray? = null,
                detectFlashGlare: Boolean = false): Detection = Mats().use { m ->
        require(w > 16 && h > 16 && gray.size == w*h && (rgb == null || rgb.size == gray.size))
        val image = m.keep(Mat(h, w, CvType.CV_8UC1))
        image.put(0, 0, ByteArray(gray.size) { gray[it].toByte() })
        val smooth = m.mat()
        // Suppress fabric grain and isolated sensor noise before proposing edges.
        val blur = if (min(w,h) >= 1000) 7.0 else 5.0
        Imgproc.GaussianBlur(image, smooth, Size(blur, blur), 0.0)
        val broad = m.mat()
        Imgproc.GaussianBlur(image, broad, Size(9.0,9.0), 0.0)
        val channels = ArrayList<Mat>()
        channels.add(smooth)
        if (rgb != null) for (shift in intArrayOf(16, 8, 0)) {
            val channel = m.keep(Mat(h,w,CvType.CV_8UC1))
            channel.put(0,0,ByteArray(rgb.size) { (rgb[it] ushr shift and 255).toByte() })
            Imgproc.GaussianBlur(channel,channel,Size(blur,blur),0.0)
            channels.add(channel)
        }
        val samples = channels.map { channel -> ByteArray(w*h).also { channel.get(0,0,it) } }
        val closeSize = ((min(w,h)/120).coerceIn(3,13) or 1).toDouble()
        val kernel = m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(closeSize,closeSize)))
        val edge = m.mat()
        val scratch = m.mat()
        val contours = ArrayList<MatOfPoint>()
        try {
            fun collect(mask: Mat) {
                val found = ArrayList<MatOfPoint>()
                try { Imgproc.findContours(mask, found, m.mat(), Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE) }
                finally { contours.addAll(found) }
            }
            // The dominant mask component supplies a proposal. It must pass the same
            // original-pixel geometry and four-side evidence checks as classic contours.
            if (fairScanMask != null) {
                val size = FairScanInput.SIZE
                val mask = m.keep(Mat(size, size, CvType.CV_8UC1))
                mask.put(0, 0, fairScanMask)
                val components = ArrayList<MatOfPoint>()
                try {
                    Imgproc.findContours(mask, components, m.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
                    val largest = components.maxByOrNull { Imgproc.contourArea(it) }
                    if (largest != null && Imgproc.contourArea(largest) >= fairScanMask.count { it != 0.toByte() } * 0.75) {
                        val points = largest.toArray()
                        if (points.all { it.x > 0 && it.y > 0 && it.x < size - 1 && it.y < size - 1 }) {
                            contours.add(MatOfPoint(*points.map {
                                Point((it.x + 0.5) * w / size - 0.5, (it.y + 0.5) * h / size - 0.5)
                            }.toTypedArray()))
                        }
                    }
                } finally { components.forEach(Mat::release) }
            }
            // Normal and weak contrast passes work at all brightness levels.
            val threshold = (Core.mean(smooth).`val`[0]*0.16).coerceIn(9.0,40.0)
            Imgproc.Canny(smooth,edge,threshold,threshold*2.5)
            Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel)
            collect(edge)
            Imgproc.Canny(broad,edge,6.0,18.0)
            Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel)
            collect(edge)
            if (rgb != null) {
                edge.setTo(Scalar(0.0))
                for (channel in channels.drop(1)) {
                    Imgproc.Canny(channel,scratch,9.0,24.0)
                    Core.bitwise_or(edge,scratch,edge)
                }
                Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel)
                collect(edge)
            }
            // Region proposals can close gaps when an outline is not a continuous Canny contour.
            Imgproc.threshold(broad,edge,0.0,255.0,Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
            Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,kernel)
            collect(edge)
            Core.bitwise_not(edge,edge)
            collect(edge)

            var best = 0.0
            var winner: FloatArray? = null
            val scored = ArrayList<Pair<FloatArray, Double>>()
            // 1.2.10 build 29: ID card / passport / business card — see [CardBoundary]
            val idLike = profile == Profile.CARD || profile == Profile.BUSINESS || profile == Profile.PASSPORT
            val idCandidates = ArrayList<CardBoundary.Candidate>()
            val minDimension = min(w,h).toDouble()
            val band = (minDimension*0.016).coerceIn(3.0,24.0)
            fun value(channel: ByteArray, x: Double, y: Double): Int =
                channel[y.roundToInt().coerceIn(0,h-1)*w+x.roundToInt().coerceIn(0,w-1)].toInt() and 255
            // Bound scoring work on highly textured scenes while keeping smaller centred pages.
            fun rankCandidates(weak: Boolean = false) {
            val candidates = contours.map { it to Imgproc.contourArea(it)/(w.toDouble()*h) }
                .filter { it.second in (if (profile == Profile.DOCUMENT) 0.025 else profile.minArea)..0.94 }
                .sortedByDescending { it.second }.take(100)
            for ((contour,_) in candidates) {
                Mats().use { c ->
                    val curve = c.keep(MatOfPoint2f(*contour.toArray()))
                    val poly = c.keep(MatOfPoint2f())
                    val perimeter = Imgproc.arcLength(curve,true)
                    val polygons = ArrayList<Array<Point>>()
                    for (epsilon in doubleArrayOf(0.012,0.022,0.035,0.048)) {
                        Imgproc.approxPolyDP(curve,poly,perimeter*epsilon,true)
                        val found = poly.toArray()
                        if (found.size == 4) polygons.add(found)
                        else if (idLike && found.size in 5..6) polygons.addAll(CardBoundary.complete(found.map { doubleArrayOf(it.x,it.y) }).map { r -> Array(4) { Point(r[it][0],r[it][1]) } })
                    }
                    if (idLike) {
                        // the printed header, a photo box or a finger can cut a card corner off the contour: its
                        // convex hull still follows the card's outline
                        val hullIndex = c.keep(MatOfInt())
                        Imgproc.convexHull(contour,hullIndex)
                        val all = contour.toArray()
                        val hull = c.keep(MatOfPoint2f(*hullIndex.toArray().map { Point(all[it].x,all[it].y) }.toTypedArray()))
                        val hullPerimeter = Imgproc.arcLength(hull,true)
                        for (epsilon in doubleArrayOf(0.02,0.035,0.05)) {
                            Imgproc.approxPolyDP(hull,poly,hullPerimeter*epsilon,true)
                            val found = poly.toArray()
                            if (found.size == 4) { polygons.add(found); break }
                            if (found.size in 5..6) polygons.addAll(CardBoundary.complete(found.map { doubleArrayOf(it.x,it.y) }).map { r -> Array(4) { Point(r[it][0],r[it][1]) } })
                        }
                    }
                    for (points in polygons) {
                        val cx = points.map { it.x }.average()
                        val cy = points.map { it.y }.average()
                        val ring = points.sortedBy { atan2(it.y-cy,it.x-cx) }
                        val start = ring.indices.minBy { ring[it].x/w+ring[it].y/h }
                        val ordered = List(4) { ring[(start+it)%4] }
                        val q = FloatArray(8) { i ->
                            val p = ordered[i/2]
                            (if (i%2 == 0) p.x/(w-1) else p.y/(h-1)).toFloat()
                        }
                        if (!CropGeometry.valid(q)) continue
                        // A clipped couch/table or the preview frame cannot be a safe paper crop.
                        if (ordered.any { it.x < band || it.y < band || it.x > w-1-band || it.y > h-1-band }) continue
                        val lengths = List(4) { k ->
                            val a=ordered[k]; val b=ordered[(k+1)%4]
                            hypot(b.x-a.x,b.y-a.y)
                        }
                        if (lengths.min() < minDimension*0.065) continue
                        val width=(lengths[0]+lengths[2])/2
                        val height=(lengths[1]+lengths[3])/2
                        val aspect=max(width,height)/min(width,height)
                        if (aspect > profile.aspectLimit) continue
                        val area=abs(ordered.indices.sumOf { k ->
                            val a=ordered[k]; val b=ordered[(k+1)%4]
                            a.x*b.y-b.x*a.y
                        })/(2*w.toDouble()*h)
                        val minArea = if (profile == Profile.DOCUMENT && aspect >= 2.5) 0.025 else profile.minArea
                        if (area !in minArea..0.94) continue
                        val worstAngle = ordered.indices.maxOf { k ->
                            val a=ordered[(k+3)%4]; val b=ordered[k]; val d=ordered[(k+1)%4]
                            abs((a.x-b.x)*(d.x-b.x)+(a.y-b.y)*(d.y-b.y)) /
                                (lengths[(k+3)%4]*lengths[k])
                        }
                        if (worstAngle > 0.86) continue

                        val sideScores = DoubleArray(4)
                        val weakScores = DoubleArray(4)
                        for (k in 0..3) {
                            val a=ordered[k]; val b=ordered[(k+1)%4]
                            val nx=-(b.y-a.y)/lengths[k]
                            val ny=(b.x-a.x)/lengths[k]
                            val signed=DoubleArray(samples.size)
                            val absolute=DoubleArray(samples.size)
                            val supported=IntArray(samples.size)
                            var shadowCount=0; var textureCount=0; var weakCount=0
                            for (step in 1..13) {
                                val t=step/14.0
                                val x=a.x+(b.x-a.x)*t; val y=a.y+(b.y-a.y)*t
                                if (weak || idLike) {
                                    val ch=samples[0]
                                    fun at(t: Double)=value(ch,x+nx*t,y+ny*t).toDouble()
                                    val inside=at(band); val outside=at(-band)
                                    val edgeDark=min(at(-band*0.25),at(band*0.25))
                                    if (inside-edgeDark>=3 && outside-edgeDark>=2) shadowCount++
                                    if (abs(inside-outside)>=3) weakCount++
                                    fun variation(sign: Double): Double {
                                        val v=doubleArrayOf(at(sign*band*.5),at(sign*band),at(sign*band*1.5))
                                        return v.max()-v.min()
                                    }
                                    if (variation(-1.0)>variation(1.0)+3.0) textureCount++
                                }
                                for (ch in samples.indices) {
                                    val channel=samples[ch]
                                    val delta=(value(channel,x+nx*band,y+ny*band)-value(channel,x-nx*band,y-ny*band)).toDouble()
                                    signed[ch]+=delta; absolute[ch]+=abs(delta)
                                    if (abs(delta)>=7) supported[ch]++
                                }
                            }
                            // Consistent signed transition distinguishes a sheet boundary from fabric stripes.
                            sideScores[k]=samples.indices.maxOf { ch ->
                                val coverage=supported[ch]/13.0
                                val coherence=abs(signed[ch])/max(1.0,absolute[ch])
                                val strength=(abs(signed[ch])/13.0/32.0).coerceIn(0.0,1.0)
                                coverage*coherence*(0.45+0.55*strength)
                            }
                            if (weak || idLike) {
                                // A faint coherent transition, narrow shadow or smoother interior is
                                // independent evidence. Require support along most of each side.
                                val coherent=samples.indices.maxOf { ch -> abs(signed[ch])/max(1.0,absolute[ch]) }
                                val faint=weakCount/13.0*coherent
                                val shadow=shadowCount/13.0
                                val texture=textureCount/13.0
                                weakScores[k]=max(faint,max(shadow,texture*0.85))
                            }
                        }
                        val strong = sideScores.count { it >= 0.23 } == 4 && sideScores.average() >= 0.38
                        if (!strong) {
                            // 1.2.10 build 29: a pale card on a woven cloth has a weak, non-uniform edge — its faint, shadow or
                            // texture evidence is enough for an ID profile (centred, card-sized, near rectangular)
                            val idWeak = idLike && worstAngle <= 0.55 && area >= 0.04 && hypot(cx/w-0.5,cy/h-0.5) <= 0.30
                            if ((!idWeak && (!weak || worstAngle > 0.55 || area < 0.12 ||
                                hypot(cx/w-0.5,cy/h-0.5) > 0.28)) ||
                                weakScores.min() < 0.50 || weakScores.average() < 0.68) continue
                            for (k in 0..3) sideScores[k]=max(sideScores[k],weakScores[k]*0.55)
                        }
                        val centerDistance=hypot(cx/w-0.5,cy/h-0.5)
                        val centerWeight=(1.0-centerDistance*0.85).coerceAtLeast(0.45)
                        val shapeWeight=1.0-worstAngle*0.25
                        val profileWeight=when (profile) {
                            Profile.CARD, Profile.BUSINESS -> 1.0-0.15*abs(aspect-1.6).coerceAtMost(2.0)
                            Profile.PASSPORT -> 1.0-0.15*abs(aspect-1.42).coerceAtMost(2.0)
                            else -> 1.0
                        }
                        val score=(if(strong) 1.0 else 0.78)*(sideScores.average()*0.72+sideScores.min()*0.28)*
                            centerWeight*shapeWeight*profileWeight*(0.70+0.30*sqrt(area))
                        if (score > 0.3) {
                            scored.add(q to score)
                            if (idLike) idCandidates.add(CardBoundary.Candidate(q, score, area, aspect, sideScores.min()))
                        }
                        if (score > best) {
                            best=score
                            // Slight outward allowance protects small text near the true paper edge.
                            winner=FloatArray(8) { i ->
                                val center=if (i%2==0) cx/(w-1) else cy/(h-1)
                                (center+(q[i]-center)*1.012).toFloat().coerceIn(0f,1f)
                            }
                        }
                    }
                }
            }
            }
            rankCandidates()
            if (best < 0.72) {
                // A coloured cover or a fold can interrupt the contour. Suppress larger
                // texture patterns and close short gaps; only independently supported
                // four-sided candidates can survive the same safety ranking.
                val wide = ((min(w,h)/48).coerceIn(9,31) or 1).toDouble()
                val gap = ((min(w,h)/48).coerceIn(7,21) or 1).toDouble()
                val gapKernel = m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(gap,gap)))
                val softened=m.mat()
                val start=contours.size
                for (scale in doubleArrayOf(wide,wide+6.0)) {
                    edge.setTo(Scalar(0.0))
                    for (channel in if (rgb == null) channels else channels.drop(1)) {
                        Imgproc.GaussianBlur(channel,softened,Size(scale,scale),0.0)
                        Imgproc.Canny(softened,scratch,12.0,32.0)
                        Core.bitwise_or(edge,scratch,edge)
                    }
                    Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,gapKernel)
                    collect(edge)
                }
                // A convex envelope is a proposal, never a crop by itself.
                val rough=contours.drop(start).map { it to Imgproc.contourArea(it) }
                    .filter { it.second >= profile.minArea*w.toDouble()*h*0.65 }
                    .sortedByDescending { it.second }.take(30)
                for ((contour,_) in rough) {
                    val indices=m.keep(MatOfInt())
                    Imgproc.convexHull(contour,indices)
                    val points=contour.toArray()
                    val hull=indices.toArray().map { points[it] }
                    if (hull.size >= 4) contours.add(MatOfPoint(*hull.toTypedArray()))
                }
                // Reuse the existing independent line/region detector as an additional
                // proposal, but do not bypass the four-sided colour/luminance checks.
                val legacyKind=when(profile) {
                    Profile.CARD, Profile.BUSINESS, Profile.PASSPORT -> QuadDetector.Kind.CARD
                    Profile.BOOK -> QuadDetector.Kind.BOOK
                    else -> QuadDetector.Kind.DOCUMENT
                }
                QuadDetector.find(gray,w,h,legacyKind)?.quad?.let { q ->
                    if (CropGeometry.valid(q)) contours.add(MatOfPoint(*Array(4) { i ->
                        Point(q[2*i]*(w-1.0),q[2*i+1]*(h-1.0))
                    }))
                }
                rankCandidates()
            }
            if (winner == null) {
                // Enhance local contrast only in analysis, not the output photo.
                val local=m.mat()
                val clahe=Imgproc.createCLAHE(2.5,Size(8.0,8.0))
                try { clahe.apply(smooth,local) } finally { clahe.collectGarbage(); clahe.clear() }
                Imgproc.Canny(local,edge,5.0,15.0)
                val join=m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(closeSize+4,closeSize+4)))
                Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,join)
                collect(edge)
                Imgproc.Canny(smooth,edge,2.0,7.0)
                Imgproc.morphologyEx(edge,edge,Imgproc.MORPH_CLOSE,join)
                collect(edge)
                // Weak lines can be interrupted. Hough segments give bounded near-rectangular proposals.
                val lines=m.mat()
                Imgproc.HoughLinesP(edge,lines,1.0,PI/180,40,minDimension*.18,minDimension*.07)
                val horizontal=ArrayList<Double>(); val vertical=ArrayList<Double>()
                for (i in 0 until lines.rows()) {
                    val l=lines.get(i,0) ?: continue
                    if(l.size<4) continue
                    val dx=abs(l[2]-l[0]); val dy=abs(l[3]-l[1])
                    if(dx>dy*5 && dx>w*.18) horizontal.add((l[1]+l[3])/2)
                    if(dy>dx*5 && dy>h*.18) vertical.add((l[0]+l[2])/2)
                }
                fun positions(v: List<Double>, limit:Int)=v.filter { it>band && it<limit-band }
                    .sortedBy { abs(it-limit*.5) }.fold(mutableListOf<Double>()) { a,p ->
                        if(a.size<10 && a.none { abs(it-p)<band }) a.add(p); a
                    }.sorted()
                val xs=positions(vertical,w); val ys=positions(horizontal,h)
                val proposed=ArrayList<MatOfPoint>()
                for(l in xs.filter{it<w*.5}) for(r in xs.filter{it>w*.5})
                    for(t in ys.filter{it<h*.5}) for(b in ys.filter{it>h*.5}) {
                        if((r-l)*(b-t)<w.toDouble()*h*.12) continue
                        proposed.add(MatOfPoint(Point(l,t),Point(r,t),Point(r,b),Point(l,b)))
                    }
                contours.addAll(proposed)
                rankCandidates(weak=true)
            }
            if (idLike && winner != null) CardBoundary.outer(idCandidates)?.let { chosen ->
                // a box inside a well-supported larger card-shaped outline is part of the card, not the card
                best = chosen.score
                val ccx = (0 until 4).sumOf { chosen.q[2*it].toDouble() }/4
                val ccy = (0 until 4).sumOf { chosen.q[2*it+1].toDouble() }/4
                winner = FloatArray(8) { i ->
                    val center = if (i%2==0) ccx else ccy
                    (center+(chosen.q[i]-center)*1.012).toFloat().coerceIn(0f,1f)
                }
            }
            // 1.4.3 (owner 16.12.2026, several sheets on a sofa): a page edge never runs through print. Outlines put
            // together from the table rules of two sheets cut through the text of both; for paper such an outline is
            // replaced by the best-scored outline that cuts no print (the same rule as the final crop, CropCheck).
            val printPx by lazy { IntArray(gray.size) { val g = gray[it] and 255; (g shl 16) or (g shl 8) or g } }
            fun cutsPrint(c: FloatArray) = profile == Profile.DOCUMENT && CropCheck.sidesCuttingPrint(printPx, w, h, c) > 0
            val first = winner
            if (first != null && cutsPrint(first)) {
                val floor = best * .35
                val clean = scored.filter { (c, score) -> score >= floor && CropDecision.area(c) > .03f && !cutsPrint(c) }
                    .maxByOrNull { (c, score) ->
                        val cx = (c[0] + c[2] + c[4] + c[6]) / 4 - .5f; val cy = (c[1] + c[3] + c[5] + c[7]) / 4 - .5f
                        score * (1.0 - hypot(cx.toDouble(), cy.toDouble()))
                    }
                if (clean != null) { winner = clean.first; best = clean.second }
            }
            val inside = winner
            var expandedBoundary = false
            if (inside != null) {
                val outside = scored.filter { (candidate, score) ->
                    score >= best * .68 && CropGeometry.surroundsPartial(inside, candidate) && !cutsPrint(candidate)
                }.maxByOrNull { it.second }
                if (outside != null) {
                    winner = CropGeometry.expand(outside.first, 1.018f)
                    expandedBoundary = true
                }
            }
            val q = winner ?: return@use Detection(null, Quality.NO_BOUNDARY, null)
            // Measure and fingerprint the page itself after rectification, independently of the background.
            fun side(a: Int, b: Int) = hypot(
                (q[2 * a] - q[2 * b]).toDouble() * w, (q[2 * a + 1] - q[2 * b + 1]).toDouble() * h)
            val ratio = (side(0, 1) + side(2, 3)) / (side(1, 2) + side(3, 0))
            // Stretching a narrow receipt to a nearly square preview suppresses its
            // detail on one axis. Keep the rectified sampling aspect for receipts.
            val flat = when {
                profile == Profile.DOCUMENT && ratio < 0.4 -> warp(image, q, (192 * ratio).roundToInt().coerceAtLeast(24), 192, m)
                profile == Profile.DOCUMENT && ratio > 2.5 -> warp(image, q, 192, (192 / ratio).roundToInt().coerceAtLeast(24), m)
                else -> warp(image, q, 160, 192, m)
            }
            val mean = Core.mean(flat).`val`[0]
            val lap = m.mat()
            Imgproc.Laplacian(flat,lap,CvType.CV_32F)
            val deviation = m.keep(MatOfDouble())
            Core.meanStdDev(lap,m.keep(MatOfDouble()),deviation)
            val small = m.mat()
            Imgproc.resize(flat,small,Size(12.0,16.0),0.0,0.0,Imgproc.INTER_AREA)
            val pixels = ByteArray(192)
            small.get(0,0,pixels)
            val detail = deviation.toArray()[0]
            val quality = when {
                mean < 38.0 -> Quality.DARK
                mean > 251.0 || (detectFlashGlare && ScanEnhance.hasFlashHotspot(pixels, 12, 16)) -> Quality.BRIGHT
                detail < 5 -> Quality.BLURRED
                else -> Quality.READY
            }
            Detection(q, quality,
                IntArray(pixels.size) { (pixels[it].toInt() and 255)-mean.roundToInt() },
                ambiguous = CropGeometry.ambiguous(q, best, scored.filterNot {
                    expandedBoundary && CropGeometry.surroundsPartial(it.first, q)
                }), meanLuminance = mean, detail = detail,
                reviewOuterBoundary = !expandedBoundary && profile == Profile.DOCUMENT &&
                    ratio in 1.28..2.0 && (q.maxOf { it } - q.minOf { it }) < .8f)
        } finally { contours.forEach(Mat::release) }
    }

    private fun warp(src: Mat,q: FloatArray,w: Int,h: Int,m: Mats): Mat {
        require(CropGeometry.valid(q))
        val corners = m.keep(MatOfPoint2f(*Array(4) { i ->
            Point(q[2*i]*(src.cols()-1.0),q[2*i+1]*(src.rows()-1.0))
        }))
        val target = m.keep(MatOfPoint2f(Point(),Point(w-1.0,0.0),Point(w-1.0,h-1.0),Point(0.0,h-1.0)))
        val transform = m.keep(Imgproc.getPerspectiveTransform(corners,target))
        return m.mat().also { Imgproc.warpPerspective(src,it,transform,Size(w.toDouble(),h.toDouble()),
            Imgproc.INTER_CUBIC,Core.BORDER_REPLICATE) }
    }

    fun rectify(input: Bitmap, q: FloatArray): Bitmap {
        if (q.contentEquals(Perspective.FULL)) return input
        return Mats().use { m ->
            val src = m.mat()
            Utils.bitmapToMat(input,src)
            fun distance(a: Int,b: Int) = hypot((q[2*a]-q[2*b])*input.width,(q[2*a+1]-q[2*b+1])*input.height)
            val w = max(distance(0,1),distance(2,3)).roundToInt().coerceAtLeast(2)
            val h = max(distance(1,2),distance(3,0)).roundToInt().coerceAtLeast(2)
            val flat = warp(src,q,w,h,m)
            Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(flat,it) }
        }
    }

    /** Remove only narrow, continuous exterior strips from an already rectified document.
     * Sample a bounded thumbnail but apply the crop at the original resolution.
     * Never erase interior pixels, trim a fixed margin, or change the Original filter. */
    /** [card]: a card has colours up to its edge, so its rim is never painted in a "paper" colour (1.5.7: that drew stripes over it) */
    fun cleanExterior(input: Bitmap, card: Boolean = false): Bitmap {
        val w=input.width; val h=input.height
        if(min(w,h)<200) return input
        val factor=min(1.0,1200.0/max(w,h))
        val sw=(w*factor).roundToInt(); val sh=(h*factor).roundToInt()
        val sample=if(sw==w && sh==h) input else Bitmap.createScaledBitmap(input,sw,sh,true)
        val px=IntArray(sw*sh)
        try { sample.getPixels(px,0,sw,0,0,sw,sh) }
        finally { if(sample!==input) sample.recycle() }
        val gray=QuadDetector.luminance(px)
        fun trim(side:Int): Int {
            val depth=if(side<2) sw else sh
            val length=if(side<2) sh else sw
            // beta.15 (owner 14.12.2026): a jagged dark edge (table / background seen past the paper edge, uneven
            // width) was kept because the old rule wanted one straight band. Now each line measures its own dark
            // run from the outside; when most lines start dark, the crop takes the 90th percentile of those runs
            // (still never more than 3 % of the side), so the whole ragged strip goes.
            val limit=(depth*.03).roundToInt().coerceIn(2,36)
            val probe=(limit+4).coerceAtMost(depth-1)
            fun at(a:Int,d:Int): Int = when(side) {
                0 -> gray[a*sw+d]
                1 -> gray[a*sw+sw-1-d]
                2 -> gray[d*sw+a]
                else -> gray[(sh-1-d)*sw+a]
            }
            val runs=ArrayList<Int>()
            var started=0; var count=0
            for(a in length/12 until length-length/12 step max(1,length/240)) {
                count++
                val inner=at(a,probe)
                if(inner<150) { runs.add(0); continue }   // dark inside too: a dark page or a photo, do not guess
                var d=0
                while(d<limit && inner-at(a,d)>=38) d++
                if(d>0) started++
                runs.add(d)
            }
            if(count==0 || started<count*.55) return 0
            runs.sort()
            val p90=runs[((runs.size-1)*.9).roundToInt()]
            // a run that hits the limit everywhere is not an edge strip (dark border printed on the page)
            if(runs[runs.size/2]>=limit) return 0
            return (p90+1).coerceAtMost(limit)
        }
        val l=(trim(0)*w.toDouble()/sw).roundToInt()
        val r=(trim(1)*w.toDouble()/sw).roundToInt()
        val t=(trim(2)*h.toDouble()/sh).roundToInt()
        val b=(trim(3)*h.toDouble()/sh).roundToInt()
        val trimmed = if(l+r+t+b==0 || w-l-r<2 || h-t-b<2) input else Bitmap.createBitmap(input,l,t,w-l-r,h-t-b)
        return if(card) trimmed else paintExteriorWedges(trimmed)
    }

    /**
     * beta.22 (owner 3-page test 14.12.2026): when a corner is a little off, a WEDGE of table / carpet stays along one
     * side (narrow at one end, wider at the other) or a torn corner shows the background. Such background is not
     * paper: on each line, the run of non-paper pixels that touches the outside edge (at most 7 % deep and stopping
     * at the first paper pixel) is painted in the page's own paper colour. Text sits behind a paper margin, so it is
     * never reached; nothing is painted when the side does not look like that.
     */
    private fun paintExteriorWedges(input: Bitmap): Bitmap {
        val w=input.width; val h=input.height
        if(min(w,h)<200) return input
        val factor=min(1.0,900.0/max(w,h))
        val sw=max(2,(w*factor).roundToInt()); val sh=max(2,(h*factor).roundToInt())
        val sample=if(sw==w && sh==h) input else Bitmap.createScaledBitmap(input,sw,sh,true)
        val px=IntArray(sw*sh)
        try { sample.getPixels(px,0,sw,0,0,sw,sh) } finally { if(sample!==input) sample.recycle() }
        val gray=QuadDetector.luminance(px)
        // paper level: the bright majority in the middle of the page
        val mid=ArrayList<Int>()
        for(y in sh/4 until sh*3/4 step 3) for(x in sw/4 until sw*3/4 step 3) mid += gray[y*sw+x]
        if(mid.isEmpty()) return input
        mid.sort()
        val paper=mid[(mid.size*.8).toInt().coerceAtMost(mid.size-1)]
        if(paper<150) return input
        var pr=0L; var pg=0L; var pb=0L; var pn=0
        for(y in sh/4 until sh*3/4 step 3) for(x in sw/4 until sw*3/4 step 3) {
            val c=px[y*sw+x]; if(abs(gray[y*sw+x]-paper)<=8) { pr+=c shr 16 and 255; pg+=c shr 8 and 255; pb+=c and 255; pn++ } }
        if(pn==0) return input
        val paperColour=(0xFF shl 24) or ((pr/pn).toInt() shl 16) or ((pg/pn).toInt() shl 8) or (pb/pn).toInt()
        fun isPaper(v:Int)=v>=paper-26
        // runs[side][line] in sample pixels
        val runs=Array(4){ side -> IntArray(if(side<2) sh else sw) }
        var anyPaint=false
        for(side in 0 until 4) {
            val depth=if(side<2) sw else sh; val length=if(side<2) sh else sw
            val limit=(depth*.07).roundToInt().coerceAtLeast(2)
            fun at(a:Int,d:Int)=when(side){0->gray[a*sw+d];1->gray[a*sw+sw-1-d];2->gray[d*sw+a];else->gray[(sh-1-d)*sw+a]}
            var touched=0
            for(a in 0 until length) {
                var d=0
                while(d<limit && !isPaper(at(a,d))) d++
                // a run that reaches the limit is not a wedge but content or a dark page border: leave the line
                runs[side][a]=if(d in 1 until limit) d else 0
                if(runs[side][a]>0) touched++
            }
            if(touched < length/5) java.util.Arrays.fill(runs[side],0) else anyPaint=true
        }
        if(!anyPaint) return input
        val out=if(input.isMutable) input else input.copy(Bitmap.Config.ARGB_8888,true).also { if(it!==input) input.recycle() }
        val canvas=android.graphics.Canvas(out)
        val paint=android.graphics.Paint().apply { color=paperColour; isAntiAlias=false }
        val kx=w.toFloat()/sw; val ky=h.toFloat()/sh
        for(side in 0 until 4) for((a,d) in runs[side].withIndex()) if(d>0) {
            val extra=1.5f
            when(side){
                0->canvas.drawRect(0f,a*ky,(d+extra)*kx,(a+1)*ky,paint)
                1->canvas.drawRect(w-(d+extra)*kx,a*ky,w.toFloat(),(a+1)*ky,paint)
                2->canvas.drawRect(a*kx,0f,(a+1)*kx,(d+extra)*ky,paint)
                else->canvas.drawRect(a*kx,h-(d+extra)*ky,(a+1)*kx,h.toFloat(),paint)
            }
        }
        return out
    }

    /** [look]: the filter actually used (AUTO resolved) */
    data class Output(val bitmap: Bitmap,val fallback: Boolean,val binary: Boolean,val look: ScanFilter = ScanFilter.ORIGINAL)

    fun enhance(input: Bitmap, requested: ScanFilter, card: Boolean = false): Output = Mats().use { m ->
        val filter = if (requested != ScanFilter.AUTO) requested else {
            val scale = minOf(1f, 960f / maxOf(input.width, input.height))
            val small = Bitmap.createScaledBitmap(input, maxOf(1, (input.width * scale).roundToInt()),
                maxOf(1, (input.height * scale).roundToInt()), true)
            try {
                val px = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
                ScanEnhance.resolveAuto(px, small.width, small.height, card)
            } finally { if (small !== input) small.recycle() }
        }
        if (filter == ScanFilter.ORIGINAL || filter == ScanFilter.PHOTO) return@use Output(input,false,false,filter)
        val rgba = m.mat()
        Utils.bitmapToMat(input,rgba)
        val gray = m.mat()
        Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY)
        val kernel = m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE,Size(9.0,9.0)))
        /**
         * Paper level of one plane (never below 45). Next update: the letters are removed first with a small max
         * filter at full size, then the level is taken at 1/16 scale with only a 3 x 3 closing. The old 9 x 9 closing
         * at 1/24 scale (≈ 216 px) also filled real shadows and bright spots of that size, so a hand's or phone's
         * soft shadow stayed in the colour and gray looks.
         */
        val small3 = m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(3.0,3.0)))
        fun paperOf(plane: Mat): Mat {
            // beta.21 (owner test 14.12.2026, bank letter): bold headlines are ~30 px thick at full size; the old
            // 1/180 max filter left them in the paper level, which made bright / orange halos round the letters
            val stroke = ((min(plane.rows(), plane.cols()) / 80).coerceIn(5, 31) or 1).toDouble()
            // beta.22 (owner dim-light test 14.12.2026: grey blotches on the page): a big max filter on a noisy, dim
            // photo picks up noise peaks, so the paper level came out too high and the paper too grey. A 5 x 5 median
            // first removes the sensor noise (tested on the owner's photo: paper median 226 -> 240).
            val quiet = m.mat()
            Imgproc.medianBlur(plane, quiet, 5)
            val noText = m.mat()
            Imgproc.dilate(quiet, noText, m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(stroke, stroke))))
            val reduced = m.mat()
            Imgproc.resize(noText,reduced,Size(max(1,plane.cols()/16).toDouble(),max(1,plane.rows()/16).toDouble()),0.0,0.0,Imgproc.INTER_AREA)
            Imgproc.morphologyEx(reduced,reduced,Imgproc.MORPH_CLOSE,small3)
            Imgproc.GaussianBlur(reduced,reduced,Size(5.0,5.0),0.0)
            val level = m.mat()
            Imgproc.resize(reduced,level,plane.size(),0.0,0.0,Imgproc.INTER_LINEAR)
            Core.max(level,Scalar(45.0),level)
            return level
        }
        val background = paperOf(gray)
        val normalized = m.mat()
        Core.divide(gray,background,normalized,245.0)
        var fallback = false
        var binary = false
        val out = when {
            filter.isDocumentBw || filter == ScanFilter.BW || filter == ScanFilter.DOCUMENT_CLEAN -> {
                val result = m.mat()
                val block = ((min(gray.rows(),gray.cols())/70).coerceIn(9,99) or 1)
                // Mild edge-preserving denoising before thresholding, not an erosion of binary text.
                // Keep the original normalized image for the existing fine-detail fallback.
                val denoised = m.mat()
                Imgproc.bilateralFilter(normalized,denoised,5,12.0,2.0)
                val lowLight = Core.mean(gray).`val`[0] < 145.0
                Imgproc.adaptiveThreshold(denoised,result,255.0,Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,Imgproc.THRESH_BINARY,block,if (lowLight) 11.0 else 8.0)
                // 1.2.3: folds, creases and low-light noise are wide/shallow dips, not ink (ScanEnhance.ContrastGate).
                // Bold strokes darker than half of white are filled instead of staying hollow.
                run {
                    val w = denoised.cols(); val h = denoised.rows()
                    val plane = ByteArray(w * h).also { denoised.get(0, 0, it) }
                    val raw = ByteArray(w * h).also { normalized.get(0, 0, it) }
                    val noise = ScanEnhance.estimateNoise(raw, w, h)
                    val binaryPlane = ByteArray(w * h).also { result.get(0, 0, it) }
                    ScanEnhance.ContrastGate(plane, w, h, noise).apply(binaryPlane)
                    // next update, "Document": white paper, ink with its own soft edges (no photocopier look)
                    result.put(0, 0, if (filter == ScanFilter.DOCUMENT_CLEAN) ScanEnhance.softInk(raw, binaryPlane) else binaryPlane)
                }
                if (filter == ScanFilter.DOCUMENT_BW) {
                    val fine = m.mat()
                    Imgproc.Laplacian(normalized,fine,CvType.CV_16S)
                    val peaks = m.mat()
                    Core.compare(fine,Scalar(26.0),peaks,Core.CMP_GT)
                    val count = Core.countNonZero(peaks)
                    Core.bitwise_and(peaks,result,peaks)
                    fallback = count > 16 && Core.countNonZero(peaks) > count * 0.15
                }
                binary = !fallback && filter != ScanFilter.DOCUMENT_CLEAN
                if (fallback) normalized else result
            }
            filter == ScanFilter.GRAY -> normalized
            else -> {
                // beta.21: every channel is divided by the SAME gray paper level (so no channel gets its own halo round
                // dark letters), times one white-balance gain per channel taken from the paper itself (so a warm or
                // cool light cast still goes away — the reason 1.2.3 used separate levels).
                val paperMask = m.mat()
                Core.compare(normalized, Scalar(225.0), paperMask, Core.CMP_GE)
                val channel = m.mat()
                val means = DoubleArray(3) { i -> Core.extractChannel(rgba, channel, i); Core.mean(channel, paperMask).`val`[0] }
                val top = means.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                for (i in 0..2) {
                    Core.extractChannel(rgba,channel,i)
                    val gain = if (means[i] > 1.0) (top / means[i]).coerceIn(0.8, 1.35) else 1.0
                    Core.divide(channel,background,channel,245.0 * gain)
                    Core.insertChannel(channel,rgba,i)
                }
                rgba
            }
        }
        // 1.3.7 beta.2 (owner 14.12.2026, Adobe Scan comparison): gray and colour pages get white paper and deep
        // ink (black / white point) and, for an explicitly chosen look, a fine unsharp mask at full resolution, so
        // zoomed text stays crisp. Auto is sharpened later by ScanLooks; binary looks are left as they are.
        if (!binary && !fallback) crisp(out, card, sharpen = requested != ScanFilter.AUTO, m)   // beta.22: documents are always clarified (see crisp)
        Output(Bitmap.createBitmap(input.width,input.height,Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(out,it) },fallback,binary,filter)
    }

    /** White point / black point stretch plus an optional unsharp mask, in place (1 or 4 channels). */
    private fun crisp(img: Mat, card: Boolean, sharpen: Boolean, m: Mats) {
        val black = 18.0
        // beta.15: pages go a little further to white (light grey cast / faint shading → paper) and a gentle
        // gamma deepens the mid tones, so small or faint print gets darker while paper stays white
        val white = if (card) 222.0 else 234.0
        val gain = 255.0 / (white - black)
        img.convertTo(img, -1, gain, -black * gain)
        if (!card) {
            val lut = m.keep(Mat(1, 256, CvType.CV_8U))
            lut.put(0, 0, ByteArray(256) { i -> (255.0 * Math.pow(i / 255.0, 1.08)).roundToInt().coerceIn(0, 255).toByte() })
            Core.LUT(img, lut, img)
        }
        if (!sharpen && card) return
        // beta.22 (owner: "Adobe is sharper with the same camera"): text clarity. A plain unsharp mask on the whole
        // page also sharpened paper grain and drew halos, so it had to stay weak. Now a strong, fine sharpening is
        // applied ONLY on edges (letters, lines): the edge map is the gradient of the page, slightly widened; flat
        // paper and colour areas keep the calm, denoised look. No pixel is invented — only existing edges get steeper.
        val sigma = max(0.9, min(img.rows(), img.cols()) / 2600.0)
        val blur = m.mat()
        Imgproc.GaussianBlur(img, blur, Size(0.0, 0.0), sigma)
        val strong = m.mat()
        val amount = if (card) 0.8 else 1.3
        Core.addWeighted(img, 1.0 + amount, blur, -amount, 0.0, strong)
        val gray = m.mat()
        if (img.channels() == 4) Imgproc.cvtColor(img, gray, Imgproc.COLOR_RGBA2GRAY) else img.copyTo(gray)
        val gx = m.mat(); val gy = m.mat()
        Imgproc.Sobel(gray, gx, CvType.CV_16S, 1, 0, 3, 1.0, 0.0)
        Imgproc.Sobel(gray, gy, CvType.CV_16S, 0, 1, 3, 1.0, 0.0)
        Core.convertScaleAbs(gx, gx); Core.convertScaleAbs(gy, gy)
        val grad = m.mat()
        Core.addWeighted(gx, .5, gy, .5, 0.0, grad)
        val edges = m.mat()
        Imgproc.threshold(grad, edges, 28.0, 255.0, Imgproc.THRESH_BINARY)
        Imgproc.dilate(edges, edges, m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(3.0, 3.0))))
        strong.copyTo(img, edges)
        // calm paper: the flat (non-edge) parts get a light smoothing of sensor grain
        if (!card) {
            val calm = m.mat()
            Imgproc.GaussianBlur(img, calm, Size(0.0, 0.0), 0.7)
            val flat = m.mat()
            Core.bitwise_not(edges, flat)
            calm.copyTo(img, flat)
        }
    }
}
