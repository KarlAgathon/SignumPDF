package io.github.karlagathon.signumpdf.ui.v159

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import io.github.karlagathon.signumpdf.ui.components.Icons153
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.clickable
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.workspace.TextSel
import io.github.karlagathon.signumpdf.ui.workspace.WsState
import io.github.karlagathon.signumpdf.ui.workspace.wordAt
import kotlin.math.roundToInt

/** Pure (tested): what the wide magnifier shows. */
internal object LensMath159 {
    val ZOOM = floatArrayOf(1.5f, 2f, 2.6f, 3.4f, 4.4f)

    /** the part of the page (in points: left, top, width, height) that fills a lens of [w] x [h] pixels. The word under the finger stays under the finger, so one movement from edge to edge reads the whole line. */
    fun part(x: Float, y: Float, share: Float, pxPerPt: Float, w: Float, h: Float): FloatArray {
        val pw = w / pxPerPt.coerceAtLeast(.01f); val ph = h / pxPerPt.coerceAtLeast(.01f)
        return floatArrayOf(x - share.coerceIn(0f, 1f) * pw, y - ph / 2, pw, ph)
    }

    /** above the finger, so the hand never covers it; below only where there is no room above */
    fun top(finger: Float, lens: Float, area: Float, gap: Float): Float {
        val above = finger - gap - lens
        return if (above >= 0f) above else (finger + gap).coerceAtMost((area - lens).coerceAtLeast(0f))
    }

    /** the height a card may have so that it fits above the finger or below it */
    fun most(finger: Float, area: Float, gap: Float, wish: Float): Float = minOf(wish, maxOf(finger - gap, area - finger - gap)).coerceAtLeast(1f)

    /** the nearest character to a point of the page, also between the lines */
    fun near(sc: PageScan, x: Float, y: Float): Int? {
        var best = -1; var far = Float.MAX_VALUE
        sc.chars.forEachIndexed { i, c ->
            val dx = maxOf(c.box.left - x, 0f, x - c.box.right); val dy = maxOf(c.box.top - y, 0f, y - c.box.bottom); val d = dx * dx + dy * dy * 6f
            if (d < far) { far = d; best = i } }
        return best.takeIf { it >= 0 }
    }

    /** the sentence around character [i]: text, and where the touched word stands in it */
    fun sentence(sc: PageScan, i: Int, most: Int = 420, chosen: IntRange? = null, places: MutableList<Pair<Int, Int>>? = null): Triple<String, Int, Int> {
        val c = sc.chars
        fun height(k: Int) = (c[k].box.bottom - c[k].box.top).coerceAtLeast(1f)
        // a new paragraph, a heading or another column is another sentence
        fun apart(k: Int): Boolean { val a = c[k - 1]; val b = c[k]; if (a.run == b.run) return b.box.left - a.box.right > height(k) * 3f
            return b.box.top - a.box.bottom > height(k) * .9f || b.box.top < a.box.top - height(k) || kotlin.math.abs(height(k) - height(k - 1)) > height(k) * .35f }
        fun ends(k: Int): Boolean { val t = c[k].text; if (t != "." && t != "!" && t != "?" && t != ":") return false
            val next = c.getOrNull(k + 1) ?: return true
            if (!next.spaceBefore && next.run == c[k].run) return false
            if (t == ":" ) return next.run != c[k].run
            // "3. Januar", "Nr. 5", "z. B.": no end
            var digits = 0; while (k - 1 - digits >= 0 && c[k - 1 - digits].text.firstOrNull()?.isDigit() == true && !(digits > 0 && c[k - digits].spaceBefore)) digits++
            if (t == "." && (digits in 1..2 || (k < 2 || c[k - 1].spaceBefore || c[k - 2].spaceBefore))) return next.run != c[k].run && next.text.firstOrNull()?.isUpperCase() == true
            return next.text.firstOrNull()?.isLowerCase() != true }
        var a = i; while (a > 0 && i - a < most && !apart(a) && !ends(a - 1)) a--
        var b = i; while (b < c.size - 1 && b - a < most && !ends(b) && !apart(b + 1)) b++
        val (wa, wb) = chosen?.takeIf { it.first <= b && it.last >= a }?.let { maxOf(it.first, a) to minOf(it.last, b) } ?: wordAt(sc, i); val sb = StringBuilder(); var from = 0; var to = 0
        for (k in a..b) {
            if (k > a) {
                if (c[k].run != c[k - 1].run) {
                    // a word divided at the end of a line is put together again
                    if (c[k - 1].text in setOf("-", "\u00AD", "\u2010") && sb.length > 1 && sb[sb.length - 2].isLetter() && c[k].text.firstOrNull()?.isLowerCase() == true) sb.setLength(sb.length - 1) else sb.append(' ')
                } else if (c[k].spaceBefore) sb.append(' ')
            }
            if (k == wa) from = sb.length
            places?.add(k to sb.length)
            sb.append(c[k].text)
            if (k == wb) to = sb.length
        }
        return Triple(sb.toString(), from.coerceAtMost(sb.length), to.coerceIn(from.coerceAtMost(sb.length), sb.length))
    }

    /** 1.7.3: the letters of the page behind the part [marked] of the sentence around [i]; null = none */
    fun letters(sc: PageScan, i: Int, marked: IntRange, chosen: IntRange? = null): IntRange? {
        val places = ArrayList<Pair<Int, Int>>(); sentence(sc, i, chosen = chosen, places = places)
        val inside = places.filter { it.second in marked }
        return if (inside.isEmpty()) null else inside.first().first..inside.last().first
    }
}

/** two fingers move the page while the magnifier stays */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.pan160(list: LazyListState, across: androidx.compose.foundation.ScrollState) {
    while (true) {
        val e = awaitPointerEvent(); val on = e.changes.filter { it.pressed }; val by = on.map { it.position.y - it.previousPosition.y }
        e.changes.forEach { it.consume() }
        if (on.isEmpty()) break
        if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "pan $by at ${list.firstVisibleItemIndex} ${list.firstVisibleItemScrollOffset}")
        if (on.size > 1) { list.dispatchRawDelta(-by.average().toFloat()); if (across.maxValue > 0) across.dispatchRawDelta(-on.map { it.position.x - it.previousPosition.x }.average().toFloat()) }
    }
}

private val Cream159 = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(.985f, 0f, 0f, 0f, 0f, 0f, .955f, 0f, 0f, 0f, 0f, 0f, .87f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
private val Black159 = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))

/**
 * 1.5.9 (owner 23.12.2026: "ovo pogotovo razviti … širinu koliko zahvati"): a magnifier as wide as the screen. The finger moves over
 * the text, the lens stands above it. "Sentence" shows the whole sentence in large letters. Nothing in the document is changed.
 */
@Composable
internal fun BoxScope.Lens159(st: WsState, list: LazyListState, across: androidx.compose.foundation.ScrollState, origin: Offset, loadScan: (Int) -> Unit,
                             onEdit: (Int, Int, Int) -> Unit, onClose: () -> Unit) {
    val s = st.s; val fit = fit157(); val density = LocalDensity.current
    var step by remember { mutableIntStateOf(Prefs.lensZoom159) }
    var words by remember { mutableStateOf(Prefs.lensWords159) }
    var paper by remember { mutableIntStateOf(Prefs.lensPaper159) }
    var finger by remember { mutableStateOf(st.lensAt159?.let { (p, x, y) -> st.pagePlacement[p]?.let { (o, k) -> o + Offset(x * k, y * k) - origin } } ?: Offset.Unspecified) }
    // 1.7.3 (owner's video 25.12.2026: marked words, then Magnifier: only the first word was left): kept until the finger moves on
    var carried by remember { mutableStateOf(st.lensSel173) }
    LaunchedEffect(Unit) { st.lensAt159 = null; st.lensSel173 = null; st.marking154 = false; st.markTool154 = null }
    val view = androidx.compose.ui.platform.LocalView.current
    var down by remember { mutableStateOf(false) }
    // 1.6.2: a quick stroke moves the page, and it glides on when the finger leaves
    var sliding by remember { mutableStateOf(false) }
    val fling = androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior(); val scope = androidx.compose.runtime.rememberCoroutineScope()
    var glide by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    BackHandler { onClose() }
    // 1.7.3: how long the magnifier takes to open and whether the picture stops meanwhile (his video 25.12.2026)
    LaunchedEffect(Unit) {
        val began = withFrameNanos { it }; var last = began; var worst = 0L; var frames = 0
        while (last - began < 1_000_000_000L) { val t = withFrameNanos { it }; worst = maxOf(worst, t - last); last = t; if (++frames == 1) io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("LENS_FIRST_FRAME_${(t - began) / 1_000_000}ms") }
        io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("LENS_WORST_FRAME_${worst / 1_000_000}ms")
    }
    val ctx168 = androidx.compose.ui.platform.LocalContext.current
    BoxWithConstraints(Modifier.matchParentSize().testTag("lens159")) {
        // 1.6.2 (owner's video 24.12.2026): the tools of a lying phone stand beside the magnifier, no longer over the end of the lines
        val kit162 = if (fit.low) 212.dp else 0.dp
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        // 1.6.1 (owner): the magnifier stands still at the bottom, over the whole width; the finger reads above it
        var own by remember { mutableIntStateOf(0) }
        val under161 = if (fit.low) with(density) { 8.dp.toPx() } else with(density) { 104.dp.toPx() }
        val floor161 = (h - under161 - maxOf(own, if (fit.low) with(density) { KIT162.roundToPx() } else 0) - with(density) { 8.dp.toPx() }).coerceAtLeast(h * .25f)
        val at = if (finger == Offset.Unspecified) Offset(w * .5f, h * .3f) else Offset(finger.x.coerceIn(0f, w), finger.y.coerceIn(0f, floor161))
        // the page under the finger; between two pages the nearer one
        val seen = list.layoutInfo.visibleItemsInfo.map { it.index }
        val root = origin + at
        val shown162 = seen.mapNotNull { i -> val (o, k) = st.pagePlacement[i] ?: return@mapNotNull null; val g = s.geoms.getOrNull(i) ?: return@mapNotNull null
            val f = st.frame162(i); Triple(i, o.y + g.height * f[1] * k, o.y + g.height * f[3] * k) }
        val hit = LensMove162.page(root.y, shown162)?.let { i -> val (o, k) = st.pagePlacement.getValue(i); val tall = s.geoms[i].height; val f = st.frame162(i)
            i to Offset((root.x - o.x) / k, ((root.y - o.y) / k).coerceIn(tall * f[1], maxOf(tall * f[1], tall * f[3]))) }
        androidx.compose.runtime.SideEffect { st.lensPage162 = hit?.first }
        val page = hit?.first ?: 0; val pt = hit?.second ?: Offset.Zero; val k = st.pagePlacement[page]?.second ?: 1f
        val g = s.geoms.getOrNull(page) ?: return@BoxWithConstraints
        LaunchedEffect(page, s.current.rev) { loadScan(page) }
        val scan = st.scans[st.scanKey(page)]
        // 1.6.2 (owner's video 24.12.2026: his own text was not seen): what was added lies above the page and is read as well
        val added = st.overlays.filter { it.page == page }
        // the marked words are taken as they are, also when the lens had to stand a little away from them
        val kept = carried?.takeIf { it.page == page }
        val typed = if (words && kept == null) LensTyped162.at(added, scan, pt.x, pt.y) else null
        val here = if (words && typed == null) scan?.let { sc -> kept?.a?.takeIf { it in sc.chars.indices } ?: LensMath159.near(sc, pt.x, pt.y) } else null
        val picked = st.textSel?.takeIf { it.page == page }?.norm() ?: kept
        val said = if (typed != null) typed else remember(scan, here, picked) { if (scan != null && here != null) LensMath159.sentence(scan, here, chosen = picked?.let { it.a..it.b }) else null }
        /** the page and the character right under a finger; null = there is no text */
        fun charUnder(o: Offset): Pair<Int, Int>? {
            val r = origin + o
            for (i in seen) { val (from, kk) = st.pagePlacement[i] ?: continue; val x = (r.x - from.x) / kk; val y = (r.y - from.y) / kk; val sc = st.scans[st.scanKey(i)] ?: continue
                val tall = s.geoms.getOrNull(i)?.height ?: 0f; val f = st.frame162(i); if (y < tall * f[1] || y > tall * f[3]) continue
                val n = LensMath159.near(sc, x, y) ?: continue; val b = sc.chars[n].box; val room = with(density) { 22.dp.toPx() } / kk
                if (x > b.left - room && x < b.right + room && y > b.top - room && y < b.bottom + room) return i to n }
            return null
        }
        val under by rememberUpdatedState<(Offset) -> Pair<Int, Int>?> { charUnder(it) }
        val stay by rememberUpdatedState { st.lensAt159 = Triple(page, pt.x, pt.y) }

        // moving near the upper or lower edge turns the page on
        val edge = with(density) { 54.dp.toPx() }; val atNow by rememberUpdatedState(at); val floorNow by rememberUpdatedState(floor161)
        val sideways = with(density) { 34.dp.toPx() }
        val near = down && !sliding && !st.selDragging && (at.y > floor161 - edge || at.y < edge || (across.maxValue > 0 && (at.x < sideways || at.x > w - sideways)))
        LaunchedEffect(near) {
            if (near) { kotlinx.coroutines.delay(160); var last = withFrameNanos { it }
                while (true) { val t = withFrameNanos { it }; val dt = ((t - last) / 1e9f).coerceIn(0f, .05f) * density.density; last = t
                    val y = atNow.y; val x = atNow.x
                    val v = if (y > floorNow - edge) LensMove162.edge((y - floorNow + edge) / edge) else -LensMove162.edge((edge - y) / edge)
                    if (v != 0f) list.dispatchRawDelta(v * dt)
                    if (across.maxValue > 0) { val q = if (x > w - sideways) LensMove162.edge((x - w + sideways) / sideways) else -LensMove162.edge((sideways - x) / sideways); if (q != 0f) across.dispatchRawDelta(q * dt * .6f) } } }
        }
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val first = awaitFirstDown(); first.consume(); carried = null; glide?.cancel(); finger = first.position; down = true; sliding = false
                val speed = Speed162(); speed.add(first.uptimeMillis, first.position.x, first.position.y)
                fun now(): Offset = speed.now().let { (x, y) -> Offset(x, y) / density.density }
                fun throwIt() { val v = -now().y * density.density; glide = scope.launch { list.scroll { with(fling) { performFling(v) } } } }
                // 1.6.0 (owner's video 23.12.2026: "I have to switch it off to choose text"): one finger reads, a held word is chosen,
                // two fingers move the page
                try {
                    // 0 = lifted, 1 = moved, 2 = a second finger, null = held still
                    val kind = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { var out = -1
                        while (out < 0) { val e = awaitPointerEvent(); val c = e.changes.firstOrNull { it.id == first.id }; val more = e.changes.count { it.pressed } > 1; e.changes.forEach { it.consume() }
                            if (c == null || !c.pressed) out = 0 else if (more) out = 2 else { finger = c.position; speed.add(c.uptimeMillis, c.position.x, c.position.y); if ((c.position - first.position).getDistance() > viewConfiguration.touchSlop) out = 1 } }
                        out }
                    if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "lens $kind")
                    if (kind == 0) return@awaitEachGesture
                    if (kind == 2) { down = false; pan160(list, across); return@awaitEachGesture }
                    val start = if (kind == null) under(finger) else null
                    val word = start?.let { (p, i) -> st.scans[st.scanKey(p)]?.let { wordAt(it, i) } }
                    if (start != null && word != null) {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                        st.selDragging = true; st.selAnchor = word.first; st.selAnchorEnd = word.second; st.textSel = TextSel(start.first, word.first, word.second)
                    }
                    try {
                        var calm = 0L
                        while (true) {
                            // a finger that rests after a stroke reads again
                            val e = (if (sliding) withTimeoutOrNull(LensMove162.REST_MS) { awaitPointerEvent() } else awaitPointerEvent()) ?: run { sliding = false; speed.clear(); null } ?: continue
                            val c = e.changes.firstOrNull { it.id == first.id } ?: break; val more = e.changes.count { it.pressed } > 1; val by = c.position - c.previousPosition; e.changes.forEach { it.consume() }
                            if (!c.pressed) { if (start == null && now().let { sliding || LensMove162.slides(it.x, it.y) }) throwIt(); break }
                            if (more && start == null) { down = false; sliding = false; pan160(list, across); break }
                            finger = c.position; speed.add(c.uptimeMillis, c.position.x, c.position.y)
                            if (start == null) { val v = now()
                                if (!sliding) { if (LensMove162.slides(v.x, v.y)) { sliding = true; calm = c.uptimeMillis } }
                                else { list.dispatchRawDelta(-by.y); if (v.getDistance() > LensMove162.CALM) calm = c.uptimeMillis else if (c.uptimeMillis - calm > LensMove162.REST_MS) { sliding = false; speed.clear() } } }
                            if (start != null && word != null && (c.position - first.position).getDistance() > viewConfiguration.touchSlop) under(c.position)?.takeIf { it.first == start.first }?.let { (p, i) ->
                                val (a, b) = st.scans[st.scanKey(p)]?.let { wordAt(it, i) } ?: return@let
                                st.textSel = TextSel(p, minOf(a, word.first), maxOf(b, word.second)) }
                        }
                    } finally { if (st.selDragging) { stay(); st.selDragging = false; st.marking154 = true } }
                } finally { down = false; sliding = false }
            }
        }.testTag("lens159_pad"))

        val shape = RoundedCornerShape(24.dp)
        val colours = when (paper) { 1 -> Color(0xFFFBF3DF) to Color(0xFF1B1B1B); 2 -> Color(0xFF0C0C0D) to Color(0xFFF7F4EC); else -> Color.White to Color(0xFF1B1B1B) }
        val lens = Modifier.offset { IntOffset(with(density) { 6.dp.roundToPx() }, (h - under161 - own).roundToInt()) }
            .width(with(density) { w.toDp() } - 12.dp - kit162).onSizeChanged { own = it.height }.shadow(18.dp, shape).clip(shape).background(colours.first).border(3.dp, Champagne.Soft, shape)
        val size = LensMath159.ZOOM[step]
        val most = h * (if (fit.low) .55f else .4f)
        if (words && said != null) Column(lens.padding(horizontal = 14.dp, vertical = 12.dp).testTag("lens159_words")) {
            // 1.6.8 (owner 25.12.2026): draw over the words to choose them, then Copy or Edit. All of this is only here, in the magnifier.
            var cut by remember(said.first) { mutableStateOf<IntRange?>(null) }
            var laid by remember(said.first) { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
            val long = rememberScrollState()
            // letters by themselves, so this grows less steeply than the picture
            val sp = (17f + 5f * step).sp
            fun wordIn(at: Int): IntRange { val line = said.first; var x = at.coerceIn(0, (line.length - 1).coerceAtLeast(0)); var y = x
                while (x > 0 && !line[x - 1].isWhitespace()) x--
                while (y < line.length - 1 && !line[y + 1].isWhitespace()) y++
                return x..y }
            Box(Modifier.fillMaxWidth().heightIn(max = (with(density) { most.toDp() } - 74.dp).coerceAtLeast(40.dp)).verticalScroll(long)) {
                Text(buildAnnotatedString {
                    append(said.first)
                    val c2 = cut
                    if (c2 != null) addStyle(SpanStyle(background = Color(0xFFB7D3F5), color = Color(0xFF1B1B1B)), c2.first, (c2.last + 1).coerceAtMost(said.first.length))
                    else addStyle(SpanStyle(background = Color(0xFFF0D492), color = Color(0xFF1B1B1B), fontWeight = FontWeight.SemiBold), said.second, said.third)
                }, color = colours.second, fontSize = sp, lineHeight = sp * 1.42f, onTextLayout = { laid = it },
                    modifier = Modifier.fillMaxWidth().pointerInput(said.first) {
                        var from = 0..0
                        fun under(p: Offset) = laid?.let { wordIn(it.getOffsetForPosition(p)) }
                        detectDragGestures(
                            onDragStart = { p -> under(p)?.let { from = it; cut = it } },
                            onDrag = { change, _ -> change.consume(); under(change.position)?.let { cut = minOf(it.first, from.first)..maxOf(it.last, from.last) } })
                    }.pointerInput(said.first) {
                        detectTapGestures { p -> laid?.let { cut = wordIn(it.getOffsetForPosition(p)) } }
                    }.testTag("lens159_sentence"))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Act168(Icons.Outlined.ContentCopy, androidx.compose.ui.res.stringResource(R.string.sel_copy_short), true, "lens168_copy", Modifier.weight(1f)) {
                    if (s.info?.canCopy == false) io.github.karlagathon.signumpdf.ui.App.toast(io.github.karlagathon.signumpdf.ui.App.str(R.string.restricted_text)) else {
                        val c2 = cut; val text = if (c2 != null) said.first.substring(c2.first, (c2.last + 1).coerceAtMost(said.first.length)) else said.first
                        ctx168.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("text", text))
                        io.github.karlagathon.signumpdf.ui.App.toast(io.github.karlagathon.signumpdf.ui.App.str(R.string.copied)) }
                }
                // added text is not part of the page's letters: it is edited with Edit of the document itself
                if (typed == null && scan != null && here != null) Act168(Icons153.Pen, androidx.compose.ui.res.stringResource(R.string.document_edit), false, "lens168_edit", Modifier.weight(1f)) {
                    // 1.7.3 (owner's video 25.12.2026: a marked sentence, only one word edited): everything marked is edited
                    val marked = cut ?: (said.second until said.third)
                    val all = LensMath159.letters(scan, here, marked, picked?.let { it.a..it.b })
                    if (all != null) onEdit(page, all.first, all.last) else wordAt(scan, here).let { (wa, wb) -> onEdit(page, wa, wb) } }
            }
        } else {
            val lh = if (fit.low) KIT162 else if (fit.tablet) 200.dp else 150.dp
            val lw = w - with(density) { (12.dp + kit162).toPx() }; val lhPx = with(density) { lh.toPx() }
            val per = k * size; val part = LensMath159.part(pt.x, pt.y, at.x / w.coerceAtLeast(1f), per, lw, lhPx)
            // a picture of the page that is large enough for smooth moving, and the shown part at its real size once the finger rests
            var base by remember(page, s.renderer) { mutableStateOf(s.renderer?.cachedClosest(page, 1920)) }
            LaunchedEffect(page, s.renderer) { val bw = 1920; s.renderer?.render(page, bw, (bw * g.height / g.width.coerceAtLeast(1f)).roundToInt())?.let { base = it } }
            var sharp by remember { mutableStateOf<Pair<FloatArray, Bitmap>?>(null) }
            LaunchedEffect(page, part[0], part[1], per, s.renderer) {
                sharp = null; kotlinx.coroutines.delay(90)
                val fw = (g.width * per).roundToInt(); val fh = (g.height * per).roundToInt()
                s.renderer?.renderPart(page, fw, fh, (part[0] * per).roundToInt(), (part[1] * per).roundToInt(), lw.roundToInt(), lhPx.roundToInt())?.let { sharp = part to it }
            }
            val filter = when (paper) { 1 -> Cream159; 2 -> Black159; else -> null }
            val marks160 = picked?.let { r -> scan?.chars?.subList(r.a.coerceIn(0, scan.chars.size), (r.b + 1).coerceIn(0, scan.chars.size))?.map { it.box } }.orEmpty()
            Box(lens.height(lh).testTag("lens159_page")) {
            Canvas(Modifier.fillMaxSize()) {
                val now = sharp
                if (now != null && !now.second.isRecycled) drawImage(now.second.asImageBitmap(), colorFilter = filter)
                else base?.takeIf { !it.isRecycled }?.let { b ->
                    val bx = b.width / g.width; val by = b.height / g.height
                    // only what is on the page; the rest stays paper
                    val l = (part[0] * bx).coerceIn(0f, b.width - 1f); val t = (part[1] * by).coerceIn(0f, b.height - 1f)
                    val rr = ((part[0] + part[2]) * bx).coerceIn(l + 1f, b.width.toFloat()); val bb = ((part[1] + part[3]) * by).coerceIn(t + 1f, b.height.toFloat())
                    drawImage(b.asImageBitmap(), IntOffset(l.toInt(), t.toInt()), IntSize((rr - l).toInt().coerceAtLeast(1), (bb - t).toInt().coerceAtLeast(1)),
                        IntOffset(((l / bx - part[0]) * per).roundToInt(), ((t / by - part[1]) * per).roundToInt()), IntSize(((rr - l) / bx * per).roundToInt(), ((bb - t) / by * per).roundToInt()), colorFilter = filter, filterQuality = FilterQuality.Medium)
                }
            }
            if (added.isNotEmpty()) Box(Modifier.fillMaxSize().then(if (filter == null) Modifier else Modifier.drawWithContent { drawIntoCanvas { c -> c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, this.size), androidx.compose.ui.graphics.Paint().apply { colorFilter = filter }); drawContent(); c.restore() } })) {
                Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset { IntOffset((-part[0] * per).roundToInt(), (-part[1] * per).roundToInt()) }.size(with(density) { (g.width * per).toDp() }, with(density) { (g.height * per).toDp() })) {
                    io.github.karlagathon.signumpdf.ui.workspace.Added162(added, per) }
            }
            if (marks160.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
                // the words that are being chosen
                marks160.forEach { m -> drawRect(Color(0x66E3B23C), Offset((m.left - part[0]) * per, (m.top - part[1]) * per), androidx.compose.ui.geometry.Size((m.right - m.left) * per, (m.bottom - m.top) * per)) }
            }
            }
        }
        // where the finger is (or was)
        Box(Modifier.offset { IntOffset((at.x - 21.dp.toPx()).roundToInt(), (at.y - 21.dp.toPx()).roundToInt()) }.size(42.dp).clip(CircleShape).background(Champagne.Soft.copy(alpha = if (down) .18f else .32f)).border(2.dp, Champagne.Line, CircleShape))

        // one word cannot say it, so the first look does: said for a moment when it is switched on
        val hint160 = stringResource(R.string.d160_sentence_hint); val how160 = stringResource(R.string.w160_lens_hold)
        LaunchedEffect(Unit) { if (Prefs.lensHow160 < 3) { Prefs.lensHow160 += 1; io.github.karlagathon.signumpdf.ui.App.toast(how160) } }
        androidx.compose.runtime.DisposableEffect(fit.low, own) { io.github.karlagathon.signumpdf.ui.App.snackLift159 = with(density) { (under161 + own).toDp().value } + 14f; onDispose { io.github.karlagathon.signumpdf.ui.App.snackLift159 = 80f } }
        val items = listOf(
            BarItem157("more", Icons.Outlined.ZoomIn, stringResource(R.string.larger)) { step = (step + 1).coerceAtMost(LensMath159.ZOOM.lastIndex); Prefs.lensZoom159 = step },
            BarItem157("less", Icons.Outlined.ZoomOut, stringResource(R.string.smaller)) { step = (step - 1).coerceAtLeast(0); Prefs.lensZoom159 = step },
            BarItem157("words", Icons.Outlined.TextFields, stringResource(R.string.d159_sentence), words) { words = !words; Prefs.lensWords159 = words; if (words) io.github.karlagathon.signumpdf.ui.App.toast(hint160) },
            BarItem157("paper", Icons.Outlined.Contrast, stringResource(R.string.d159_paper)) { paper = (paper + 1) % 3; Prefs.lensPaper159 = paper })
        val close = BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close), run = onClose)
        // a scanned page without text has no sentences: said once, and the page itself is shown
        if (words && typed == null && scan != null && scan.chars.isEmpty()) Plate159(Icons.Outlined.Info, stringResource(R.string.d159_no_text), null, "lens159_none", Modifier.align(Alignment.TopCenter).padding(12.dp).widthIn(max = 460.dp))
        if (fit.low) Kit162(items, close, "lens159_bar", Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 8.dp))
        else Bar159(items, close, "lens159_bar", Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 14.dp).widthIn(max = 560.dp).fillMaxWidth())
    }
}



/** 1.6.1: the magnifier stands at the bottom, so the last lines of a document can be moved above it */
@Composable
internal fun lensRoom161(st: WsState, usual: androidx.compose.foundation.layout.PaddingValues): androidx.compose.foundation.layout.PaddingValues {
    if (!st.lens159 || st.editing153) return usual
    val fit = fit157(); val left = usual.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)
    return androidx.compose.foundation.layout.PaddingValues(start = left, end = left, top = usual.calculateTopPadding(), bottom = if (fit.low) 150.dp else if (fit.tablet) 330.dp else 280.dp)
}

internal val KIT162 = 124.dp

/** 1.6.2: the four tools of the magnifier in two rows and the gold circle, as high as the magnifier itself (phone lying down) */
@Composable
private fun Kit162(items: List<BarItem157>, last: BarItem157, tag: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    androidx.compose.foundation.layout.Row(modifier.width(204.dp).height(KIT162).shadow(12.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape)
        // the page behind it is not touched through the gaps
        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }.testTag(tag).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            items.chunked(2).forEach { two -> androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) { two.forEach { e ->
                val cell = RoundedCornerShape(14.dp)
                androidx.compose.foundation.layout.Column(Modifier.weight(1f).height(60.dp).padding(1.dp).clip(cell).then(if (e.on) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, cell) else Modifier)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = e.run).testTag("${tag}_${e.key}"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                    e.icon?.let { androidx.compose.material3.Icon(it, null, tint = Champagne.Soft, modifier = Modifier.size(25.dp)) }
                    io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(e.label, if (e.on) Champagne.Soft else Color.White, Modifier.fillMaxWidth().padding(horizontal = 1.dp), maxSp = 12.5f, minSp = 9f, lines = 1)
                } } } }
        }
        io.github.karlagathon.signumpdf.ui.components.End161(last, "${tag}_${last.key}")
    }
}

/** 1.6.2: the added text under the finger, or the nearest one when it is nearer than the printed text. Pure (tested). */
internal object LensTyped162 {
    fun at(added: List<io.github.karlagathon.signumpdf.pdf.Overlay>, scan: PageScan?, x: Float, y: Float): Triple<String, Int, Int>? {
        val texts = added.filter { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT && it.text.isNotBlank() }
        fun far(l: Float, t: Float, r: Float, b: Float): Float { val dx = maxOf(l - x, 0f, x - r); val dy = maxOf(t - y, 0f, y - b); return dx * dx + dy * dy * 6f }
        // the last one lies on top
        val o = texts.asReversed().minByOrNull { far(it.cx - it.w / 2, it.cy - it.h / 2, it.cx + it.w / 2, it.cy + it.h / 2) } ?: return null
        val mine = far(o.cx - o.w / 2, o.cy - o.h / 2, o.cx + o.w / 2, o.cy + o.h / 2)
        if (mine > 0f && scan != null && scan.chars.any { c -> far(c.box.left, c.box.top, c.box.right, c.box.bottom) < mine }) return null
        val lines = o.text.split('\n'); val n = ((y - (o.cy - o.h / 2)) / (o.fontSize * 1.25f).coerceAtLeast(1f)).toInt().coerceIn(0, lines.lastIndex)
        val all = lines.joinToString(" "); val start = lines.take(n).sumOf { it.length + 1 }; val line = lines[n]; if (line.isBlank()) return Triple(all, 0, 0)
        val i = ((x - (o.cx - o.w / 2)) / o.w.coerceAtLeast(1f) * lines.maxOf { it.length }).toInt().coerceIn(0, line.length - 1)
        var a = i; while (a > 0 && line[a].isWhitespace()) a--
        var b = a; while (a > 0 && !line[a - 1].isWhitespace()) a--
        while (b < line.length && !line[b].isWhitespace()) b++
        return Triple(all, start + a, start + maxOf(a, b))
    }
}

/** a button of the magnifier's card */
@Composable
private fun Act168(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, gold: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Row(modifier.heightIn(min = 48.dp).clip(shape).background(if (gold) Champagne.Soft else Color(0xFF121214)).border(1.dp, Champagne.Line, shape)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).testTag(tag), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(icon, null, tint = if (gold) Champagne.Ink else Champagne.Soft, modifier = Modifier.size(20.dp))
        Text(label, color = if (gold) Champagne.Ink else Champagne.Soft, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
}
