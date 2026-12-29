package io.github.karlagathon.signumpdf.ui.read

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.BarSpot157
import io.github.karlagathon.signumpdf.ui.components.Group180
import io.github.karlagathon.signumpdf.ui.components.Sheet180
import kotlinx.coroutines.withContext

/*
 * 1.8.2 (approved 28.12.2026, "Prikaz: izabereš jednom"): how a document is shown is chosen in one place and kept. Only a choice made here counts;
 * who never chose anything has everything as before.
 */
internal enum class Kind182 { SCROLL, ONE, FLIP, SMART, TWO;
    companion object { fun of(l: ReaderLayout) = when (l) { ReaderLayout.VERTICAL -> SCROLL; ReaderLayout.SWIPE -> ONE; ReaderLayout.FLIP -> FLIP; ReaderLayout.DOUBLE -> TWO } } }

/** a choice, and whether it was made with the phone lying down */
internal data class Pick182(val kind: Kind182, val lying: Boolean) {
    fun text() = kind.name + if (lying) ":L" else ""
    companion object { fun read(t: String?): Pick182? = t?.let { v -> Kind182.entries.firstOrNull { it.name == v.removeSuffix(":L") }?.let { Pick182(it, v.endsWith(":L")) } } }
}

/** Pure (tested): what is kept. [all] = for every document, [before] = what stood there before [by] changed it */
internal data class Kept182(val all: String? = null, val own: Map<String, String> = emptyMap(), val before: String? = null, val by: String? = null) {
    fun of(doc: String): Pick182? = Pick182.read(own[doc] ?: all)
    fun forAll(doc: String) = doc !in own
    fun pick(doc: String, p: Pick182, everywhere: Boolean): Kept182 =
        if (everywhere) Kept182(p.text(), emptyMap(), if (by == doc) before else all, doc) else copy(own = own + (doc to p.text()))
    /** the switch: off = only this document; the others get back what they had before it was chosen here */
    fun everywhere(doc: String, on: Boolean, now: Pick182): Kept182 = if (on) pick(doc, now, true)
        else copy(own = own + (doc to now.text()), all = if (by == doc) before else all, before = null, by = null)
}

internal object View182 {
    private val sp get() = App.appCtx.getSharedPreferences("view182", android.content.Context.MODE_PRIVATE)
    private var turn by mutableIntStateOf(0)
    private fun load(): Kept182 { turn; val s = sp; return Kept182(s.getString("all", null), s.all.filterKeys { it.startsWith("d_") }.mapNotNull { (k, v) -> (v as? String)?.let { k.removePrefix("d_") to it } }.toMap(), s.getString("before", null), s.getString("by", null)) }
    private fun save(k: Kept182) { sp.edit().clear().putBoolean("gap", gapNow()).apply { k.all?.let { putString("all", it) }; k.before?.let { putString("before", it) }; k.by?.let { putString("by", it) }
        k.own.forEach { (d, v) -> putString("d_$d", v) } }.apply(); turn++ }
    fun key(s: DocumentSession) = (s.sourceUri?.toString() ?: s.id).hashCode().toString()
    fun chosen(s: DocumentSession): Pick182? = load().of(key(s))
    /** 1.8.3: this document will open in Smart Read (known before there is a session) */
    fun smart183(uri: android.net.Uri) = load().of(uri.toString().hashCode().toString())?.kind == Kind182.SMART
    fun forAll(s: DocumentSession) = load().forAll(key(s))
    fun pick(s: DocumentSession, k: Kind182, lying: Boolean) { val now = load(); save(now.pick(key(s), Pick182(k, lying), now.forAll(key(s)))) }
    fun everywhere(s: DocumentSession, on: Boolean, now: Kind182, lying: Boolean) = save(load().everywhere(key(s), on, chosen(s) ?: Pick182(now, lying)))
    private fun gapNow() = sp.getBoolean("gap", true)
    /** the space with the page number between the pages */
    val gap: Boolean get() { turn; return gapNow() }
    fun putGap(on: Boolean) { sp.edit().putBoolean("gap", on).apply(); turn++ }
    fun forget() { sp.edit().clear().apply(); turn++ }

    /** Pure (tested): a phone held upright has no room for two pages, and lying down a turning whole page would be tiny unless it was chosen lying down */
    fun layout(p: Pick182?, lying: Boolean, phone: Boolean): ReaderLayout? = when (p?.kind) {
        Kind182.ONE -> ReaderLayout.SWIPE
        Kind182.FLIP -> if (phone && lying && !p.lying) ReaderLayout.SWIPE else ReaderLayout.FLIP
        Kind182.TWO -> if (phone && !lying) ReaderLayout.SWIPE else ReaderLayout.DOUBLE
        else -> null
    }
    fun screen(s: DocumentSession, k: Kind182): Screen? = when (k) { Kind182.SCROLL -> null; Kind182.SMART -> Screen.SmartRead(s.id); else -> Screen.Reader(s.id) }

    /** the chosen view, once for a document that is opened just to be read; null = the document itself */
    fun opens(scr: Screen.Workspace): Screen? {
        val s = Sessions.get(scr.sessionId) ?: return null
        if (s.seen182 || scr.mode != WsMode.VIEW || scr.action != StartAction.NONE || s.geoms.isEmpty()) return null
        if (App.pendingNotes151 == s.id) return null
        return chosen(s)?.let { screen(s, it.kind) }
    }
    /** marks it as done, also where the document itself is what was chosen */
    fun opened(s: DocumentSession, to: Screen?) { s.wayOpened157 = true; s.seen182 = true; s.home182 = to }

    /** from one view to another: never two of them on top of each other */
    fun go(s: DocumentSession, to: Screen) {
        opened(s, to)
        while (App.stack.size > 1 && App.top.let { (it is Screen.Reader && it.sessionId == s.id) || (it is Screen.SmartRead && it.sessionId == s.id) }) App.back()
        App.go(to)
    }

    /** Back in the view a document lives in closes the document, as it does in the document itself: one press. True = done here */
    fun close(s: DocumentSession): Boolean {
        val home = s.home182 ?: return false; val top = App.top
        if (!((home is Screen.Reader && top is Screen.Reader) || (home is Screen.SmartRead && top is Screen.SmartRead))) return false
        val below = App.stack.getOrNull(App.stack.size - 2)
        if (!(below is Screen.Workspace && below.sessionId == s.id)) return false
        // unsaved changes: the document asks first, as always
        if (s.dirty && Prefs.unsavedWarn144) { s.askClose182 = true; App.back() } else io.github.karlagathon.signumpdf.ui.workspace.closeDocument182(s)
        return true
    }
}

/** the page turns also where the phone has its animations switched off, because it was chosen */
private object Move182 : MotionDurationScale { override val scaleFactor = 1f }

internal class Turn182(private val base: TargetedFlingBehavior) : TargetedFlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float, onRemainingDistanceUpdated: (Float) -> Unit): Float {
        val scope = this
        return withContext(Move182) { with(base) { scope.performFling(initialVelocity, onRemainingDistanceUpdated) } }
    }
}

/** the number of the next page in the space between two pages; it takes no room of its own, so nothing that reckons with the pages changes */
@Composable
internal fun BoxScope.Gap182(next: Int, pages: Int, room: Dp) {
    if (next > pages) return
    Box(Modifier.align(Alignment.BottomCenter).layout { m, _ ->
        val high = room.roundToPx(); val p = m.measure(Constraints(maxWidth = 260.dp.roundToPx(), minHeight = high, maxHeight = high))
        layout(0, 0) { p.place(-p.width / 2, 0) }
    }.testTag("gap182"), contentAlignment = Alignment.Center) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp, 1.dp).background(Color(0xFFA88F5B)))
            Text(stringResource(R.string.sr_page_of, next, pages), color = Color(0xFFD9C08A), fontSize = with(d) { 13.dp.toSp() }, lineHeight = with(d) { 17.dp.toSp() }, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 9.dp))
            Box(Modifier.size(26.dp, 1.dp).background(Color(0xFFA88F5B)))
        }
    }
}
/** how far apart the pages stand */
internal fun room182(gap: Boolean, pages: Int): Dp = if (pages <= 1) 10.dp else if (gap) 30.dp else 1.dp

/** the window "View" in every way of reading. [now] = what is on the screen */
@Composable
internal fun BoxScope.ViewSheet182(s: DocumentSession, now: Kind182, onPick: (Kind182) -> Unit, onHide: () -> Unit, bar: BarSpot157 = remember { BarSpot157("view182") },
    /** only in Smart: how its text goes on */ turn: ReaderLayout? = null, two: Boolean = false, onTurn: (ReaderLayout) -> Unit = {}) {
    BackHandler(onBack = onHide)
    val c = LocalConfiguration.current; val lying = c.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val pair = lying || c.smallestScreenWidthDp >= 600 || now == Kind182.TWO
    Sheet180("view182", bar, stringResource(R.string.v182_view), Icons.Outlined.ViewDay, listOf(Group180("view", null, emptyList(), body = {
        Column {
            val names = listOfNotNull(Kind182.SCROLL to R.string.reader_vertical, Kind182.ONE to R.string.v182_one, Kind182.FLIP to R.string.d157_turn, Kind182.SMART to R.string.w160_smart, if (pair) Kind182.TWO to R.string.v182_two else null)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val font = androidx.compose.ui.platform.LocalDensity.current.fontScale; val half = (maxWidth - 7.dp * 3) / 3.45f; val each = (maxWidth - 7.dp * (names.size - 1)) / names.size
                // all of them at once; only where a word would become too small they are moved sideways, and one is seen by half
                val fits = each >= 66.dp * font.coerceIn(1f, 1.4f)
                Row(if (fits) Modifier.fillMaxWidth() else Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    names.forEach { (k, n) -> Card182(k, stringResource(n), k == now, if (fits) Modifier.weight(1f) else Modifier.width(half)) { onPick(k) } }
                }
            }
            // 1.8.2: Smart shows the words in its own way; how they go on stands here too, so there is one place for all of it
            if (turn != null) { io.github.karlagathon.signumpdf.ui.components.Caption180(stringResource(R.string.w160_smart))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOfNotNull(ReaderLayout.VERTICAL to R.string.reader_vertical, ReaderLayout.SWIPE to R.string.v182_one, ReaderLayout.FLIP to R.string.d157_turn, if (two) ReaderLayout.DOUBLE to R.string.v182_two else null).forEach { (l, n) ->
                        val on = l == turn; val shape = RoundedCornerShape(13.dp); val word = stringResource(n)
                        Box(Modifier.weight(1f).clip(shape).background(if (on) Color(0xFF26231A) else Color(0xFF1C1C1E)).then(if (on) Modifier.border(1.8.dp, Color(0xFFE2C77F), shape) else Modifier).clickable(role = Role.RadioButton) { onTurn(l) }
                            .semantics { contentDescription = word; selected = on }.testTag("view182_turn_${l.name.lowercase()}").heightIn(min = 46.dp).padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) { AdaptiveLabel(word, Color.White, Modifier.fillMaxWidth(), maxSp = 13.5f, minSp = 9.5f, lines = 1) } } } }
            val gaps = now == Kind182.SCROLL && s.geoms.size > 1
            // 1.8.5: lying they stand beside each other, so all of it is seen and the window stays low
            if (lying && gaps) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.weight(1f)) { Switch182(stringResource(R.string.v182_gap), View182.gap, "view182_gap") { View182.putGap(it) } }
                Box(Modifier.weight(1f)) { Switch182(stringResource(R.string.v182_all), View182.forAll(s), "view182_all") { View182.everywhere(s, it, now, lying) } } }
            else {
                if (gaps) Switch182(stringResource(R.string.v182_gap), View182.gap, "view182_gap") { View182.putGap(it) }
                Switch182(stringResource(R.string.v182_all), View182.forAll(s), "view182_all") { View182.everywhere(s, it, now, lying) } }
        }
    })), onHide, order = false, itemTag = { "view182_$it" })
}

@Composable
private fun Switch182(name: String, on: Boolean, tag: String, put: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).toggleable(on, role = Role.Switch, onValueChange = put).testTag(tag).heightIn(min = 46.dp).padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically) {
    Text(name, color = Color.White, fontSize = 15.5.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 10.dp))
    Switch(on, null, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF17140C), checkedTrackColor = Color(0xFFE2C77F), checkedBorderColor = Color(0xFFE2C77F), uncheckedThumbColor = Color(0xFFA39A86), uncheckedTrackColor = Color(0xFF26241D), uncheckedBorderColor = Color(0xFF6F6751)))
}

@Composable
private fun Card182(kind: Kind182, name: String, on: Boolean, modifier: Modifier, run: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.padding(top = 8.dp).clip(shape).background(if (on) Color(0xFF26231A) else Color(0xFF1C1C1E)).then(if (on) Modifier.border(1.8.dp, Color(0xFFE2C77F), shape) else Modifier)
        .clickable(role = Role.RadioButton, onClick = run).semantics { contentDescription = name; selected = on }.testTag("view182_${kind.name.lowercase()}").padding(horizontal = 3.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(56.dp, 48.dp)) { view182(kind) }
        AdaptiveLabel(name, Color.White, Modifier.fillMaxWidth().padding(top = 5.dp, start = 1.dp, end = 1.dp), maxSp = 13.5f, minSp = 9.5f, lines = 1)
    }
}

/** what each choice looks like */
private fun DrawScope.view182(k: Kind182) {
    val d = 1.dp.toPx(); val paper = Color(0xFFF2E6C9); val ink = Color(0xFF6F5C33); val gold = Color(0xFFE2C77F); val mx = size.width / 2; val h = size.height
    fun sheet(x: Float, y: Float, w: Float, t: Float, lines: Int) { drawRoundRect(paper, Offset(x, y), Size(w, t), CornerRadius(1.5f * d))
        for (i in 0 until lines) drawLine(ink, Offset(x + 4 * d, y + 5 * d + i * 4.6f * d), Offset(x + w - (if (i == lines - 1) 11 else 4) * d, y + 5 * d + i * 4.6f * d), 1.4f * d, StrokeCap.Round) }
    fun arrow(x: Float, to: Float) = drawPath(Path().apply { moveTo(x - to * 2.5f * d, h / 2 - 5 * d); lineTo(x + to * 2.5f * d, h / 2); lineTo(x - to * 2.5f * d, h / 2 + 5 * d) }, gold, style = Stroke(1.8f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
    when (k) {
        Kind182.SCROLL -> { sheet(mx - 13 * d, 0f, 26 * d, 19 * d, 3); sheet(mx - 13 * d, h - 19 * d, 26 * d, 19 * d, 3)
            drawLine(gold, Offset(mx - 13 * d, h / 2), Offset(mx - 5 * d, h / 2), 1.4f * d); drawLine(gold, Offset(mx + 5 * d, h / 2), Offset(mx + 13 * d, h / 2), 1.4f * d); drawCircle(gold, 2 * d, Offset(mx, h / 2)) }
        Kind182.ONE -> { sheet(mx - 14 * d, 4 * d, 28 * d, h - 8 * d, 3); arrow(mx - 22 * d, -1f); arrow(mx + 22 * d, 1f) }
        Kind182.FLIP -> { sheet(mx - 19 * d, 4 * d, 36 * d, h - 8 * d, 3); drawRect(Color(0xFF8D8778), Offset(mx + 14 * d, 4 * d), Size(6 * d, h - 8 * d))
            drawPath(Path().apply { moveTo(mx + 5 * d, 4 * d); quadraticTo(mx + 15 * d, 6 * d, mx + 15 * d, 13 * d); lineTo(mx + 15 * d, h - d); quadraticTo(mx + 14 * d, h - 5 * d, mx + 5 * d, h - 4 * d); close() }, gold) }
        Kind182.SMART -> { drawRoundRect(paper, Offset(mx - 15 * d, 0f), Size(30 * d, h), CornerRadius(1.5f * d)); for (i in 0..5) drawLine(ink, Offset(mx - 10 * d, 6 * d + i * 7.2f * d), Offset(mx + (if (i % 3 == 2) 4 else 10) * d, 6 * d + i * 7.2f * d), 3.2f * d) }
        Kind182.TWO -> { sheet(mx - 25 * d, 6 * d, 24 * d, h - 12 * d, 3); sheet(mx + d, 6 * d, 24 * d, h - 12 * d, 3) }
    }
}
