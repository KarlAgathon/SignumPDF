package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.CameraRow153
import io.github.karlagathon.signumpdf.ui.components.Round153
import io.github.karlagathon.signumpdf.ui.theme.champagne

/** what comes after this picture: the back of the card, nothing more, or another page */
internal enum class Next160 { TURN, LAST, MORE }

internal class Shot160(val path: String, val back: Boolean, val kind: ScanKind, val next: Next160, val soft: Boolean, val seconds: Int)

/** Pure (tested): the setting belongs to what is scanned; a card has one for "Careful" and one for "Fast" */
internal fun afterKey160(kind: ScanKind, careful: Boolean): String = if (kind.idDocument) kind.name + (if (careful) "_CAREFUL" else "_FAST") else kind.name
/** 1.6.1 (owner 24.12.2026: "the picture stays, I look at it slowly and go on myself"): the careful way waits for a touch; nothing for everything that has to be quick */
internal fun afterDefault160(key: String): Int = if (key.endsWith("_CAREFUL")) -1 else 0
/** none, 2, 3, 5 seconds, until touched */
internal val AFTER160 = listOf(0, 2, 3, 5, -1)

/**
 * 1.6.0 (owner 23.12.2026: "too short, I want time to look, enlarge it, take it again"): the picture that was just taken stays for the
 * seconds chosen in Settings. Nothing is taken behind it. The scan itself is already stored, this only shows it.
 */
internal class After160 {
    var now by mutableStateOf<Shot160?>(null)
    /** told by the camera just before a picture is handed over */
    var soft = false
    /** counts how often a picture is taken again: the camera then forgets that it has seen this side */
    var again by mutableStateOf(0)

    /** true = the picture is shown and [Next160.LAST] has to wait for it */
    fun show(page: ScanPage, next: Next160, back: Boolean = false): Boolean {
        val s = Prefs.after160(afterKey160(page.kind, Prefs.careful160(page.kind == ScanKind.PASSPORT))); if (s == 0) return false
        now = Shot160(page.file.absolutePath, back, page.kind, next, soft, s); return true
    }
}

/** the finished side as it will stand on the sheet; null when it could not be drawn */
internal fun afterPicture160(page: ScanPage, back: Boolean): Bitmap? = runCatching {
    (if (page.kind == ScanKind.CARD) renderCardSide(if (back) page.cardSide(true) else page.cardSide(false), 3000) else renderScanPage(page, 2600))?.bitmap?.apply { setHasMipMap(true) }
}.getOrNull()

@Composable
internal fun AfterHost160(a: After160, pages: List<ScanPage>, onRetake: (Shot160) -> Unit, onNext: (Shot160) -> Unit, onDone: (Shot160) -> Unit) {
    val shot = a.now ?: return
    val page = pages.firstOrNull { it.file.absolutePath == shot.path }
    if (page == null) { LaunchedEffect(shot) { a.now = null }; return }
    var picture by remember(shot) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(shot, page) { val b = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { afterPicture160(page, shot.back) }
        if (b != null) picture = b else if (picture == null) { a.now = null; onNext(shot) } }
    AfterView160(shot, picture, { a.again++; a.now = null; onRetake(shot) }, { a.now = null; onNext(shot) }, { a.now = null; onDone(shot) })
}

/** mockups "SIGNUM_Pregled_kartice" 1 and 2 */
@Composable
internal fun AfterView160(shot: Shot160, picture: Bitmap?, onRetake: () -> Unit, onNext: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current; val density = LocalDensity.current
    var zoom by remember(shot) { mutableFloatStateOf(1f) }; var pan by remember(shot) { mutableStateOf(Offset.Zero) }
    // who listens to the screen instead of looking at it gets all the time in the world
    var calm by remember(shot) { mutableStateOf(shot.seconds < 0 || (ctx.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager)?.isTouchExplorationEnabled == true) }
    var left by remember(shot) { mutableFloatStateOf(1f) }
    // the clock starts with the picture, not before
    LaunchedEffect(shot, picture != null, calm) {
        if (picture == null || calm) return@LaunchedEffect
        val from = android.os.SystemClock.elapsedRealtime(); val all = shot.seconds * 1000f
        while (left > 0f) { kotlinx.coroutines.delay(33); left = (1f - (android.os.SystemClock.elapsedRealtime() - from) / all).coerceAtLeast(0f) }
        onNext()
    }
    BackHandler { onNext() }
    val view: @Composable (Modifier) -> Unit = { m ->
        BoxWithConstraints(m.clipToBounds().testTag("after160_view"), contentAlignment = Alignment.Center) {
            val b = picture ?: return@BoxWithConstraints
            val aw = constraints.maxWidth.toFloat(); val ah = constraints.maxHeight.toFloat(); val edge = with(density) { 14.dp.toPx() }
            val k = minOf((aw - 2 * edge) / b.width, (ah - 2 * edge - with(density) { 34.dp.toPx() }) / b.height).coerceAtLeast(.001f); val w = b.width * k; val h = b.height * k
            fun hold(p: Offset, z: Float): Offset { val x = ((w * z - aw) / 2).coerceAtLeast(0f); val y = ((h * z - ah) / 2).coerceAtLeast(0f); return Offset(p.x.coerceIn(-x, x), p.y.coerceIn(-y, y)) }
            Box(Modifier.fillMaxSize().pointerInput(shot, aw, ah) {
                detectTransformGestures { centre, move, z, _ -> calm = true; val next = (zoom * z).coerceIn(1f, 8f); val c = centre - Offset(aw / 2, ah / 2)
                    pan = hold(c - (c - pan) * (next / zoom) + move, next); zoom = next }
            }.pointerInput(shot, aw, ah) {
                detectTapGestures(onPress = { calm = true }, onTap = { at -> if (zoom > 1.01f) { zoom = 1f; pan = Offset.Zero } else { val c = at - Offset(aw / 2, ah / 2); zoom = 2.6f; pan = hold(c - c * 2.6f, 2.6f) } })
            }, contentAlignment = Alignment.Center) {
                val shape = RoundedCornerShape(if (zoom > 1.01f) 0.dp else if (shot.kind.idDocument || shot.kind == ScanKind.BUSINESS) 16.dp else 4.dp)
                Image(b.asImageBitmap(), stringResource(if (shot.back) R.string.d150_step_back else R.string.d150_step_front), Modifier.size(with(density) { w.toDp() }, with(density) { h.toDp() })
                    .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }.clip(shape).background(Color.White).border(if (zoom > 1.01f) 1.dp else 3.dp, Gold150, shape).testTag("after160_picture"), contentScale = ContentScale.FillBounds)
            }
            // on the lower edge of the picture, so nothing written on the card is covered
            val large = zoom > 1.01f
            Row(Modifier.align(if (large) Alignment.BottomEnd else Alignment.Center).then(if (large) Modifier.padding(12.dp) else Modifier.offset { androidx.compose.ui.unit.IntOffset(((w / 2 - 74.dp.toPx()).coerceAtLeast(0f)).toInt(), ((h / 2 + 8.dp.toPx()).coerceAtMost(ah / 2 - 22.dp.toPx())).toInt()) })
                .heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xF0101012)).border(1.2.dp, Gold150, RoundedCornerShape(14.dp)).clickable(role = Role.Button) { calm = true; if (large) { zoom = 1f; pan = Offset.Zero } else zoom = 2.6f }
                .padding(horizontal = 13.dp).testTag(if (large) "after160_whole" else "after160_zoom"), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (large) Icons.Outlined.ZoomOut else Icons.Outlined.ZoomIn, null, tint = Gold150, modifier = Modifier.size(22.dp)); Text(stringResource(if (large) R.string.scan_whole_photo else R.string.d153_zoom_in), color = Color.White, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(start = 7.dp)) }
        }
    }
    val steps: @Composable () -> Unit = { if (shot.kind.idDocument) StepChips150(shot.kind, shot.back, Modifier, done1 = true, done2 = shot.back) }
    // owner 23.12.2026 ("will my mother understand what is counting?"): the sentence says what comes next, and the number stands in it (mockups "SIGNUM_Odbrojavanje")
    val number = kotlin.math.ceil(left * shot.seconds).toInt().coerceAtLeast(1)
    val words: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(min = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.CheckCircle, null, tint = Gold150, modifier = Modifier.size(24.dp))
                Text(stringResource(if (picture == null) R.string.d158_taken else if (calm) R.string.d160_calm else if (shot.soft) R.string.d158_taken else R.string.d158_sharp), color = Color.White, fontSize = if (calm) 21.sp else 18.sp, lineHeight = 25.sp, fontWeight = if (calm) FontWeight.Bold else FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp).testTag("after160_words")) }
            // the clock is not running before the picture is there
            if (picture == null) androidx.compose.material3.CircularProgressIndicator(Modifier.padding(top = 10.dp).size(28.dp), color = Gold150, strokeWidth = 3.dp)
            else if (calm) Text(stringResource(R.string.d160_calm_sub), color = Color(0xFFD9D5CB), fontSize = 16.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            else Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(when (shot.next) { Next160.TURN -> R.string.d160_in_back; Next160.LAST -> R.string.d160_in_done; Next160.MORE -> R.string.d160_in_next }), color = Color.White, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false).testTag("after160_next_words"))
                Text(stringResource(R.string.d160_sec, number), color = io.github.karlagathon.signumpdf.ui.theme.Champagne.Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(8.dp)).champagne().padding(horizontal = 11.dp, vertical = 3.dp).testTag("after160_number"))
            }
        }
    }
    val row: @Composable (Boolean) -> Unit = { low ->
        val again = Round153(Icons.Outlined.PhotoCamera, stringResource(R.string.scan_retake), "after160_retake") { onRetake() }
        val done = Round153(Icons.Outlined.Check, stringResource(R.string.done), "after160_done") { onDone() }
        val gold = when (shot.next) { Next160.TURN -> Round153(Icons.Outlined.Flip, stringResource(R.string.scan_card_turn), "after160_next") { onNext() }
            Next160.MORE -> Round153(Icons.Outlined.AddAPhoto, stringResource(R.string.w160_add), "after160_next") { onNext() }; Next160.LAST -> done }
        CameraRow153(again, gold, if (shot.next == Next160.LAST) null else done, mainSize = if (low) 76.dp else 92.dp, sideSize = if (low) 58.dp else 72.dp, ring = if (calm) 0f else left, night = true)
    }
    val head: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { val close = stringResource(R.string.close)
            Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button) { onDone() }.semantics { contentDescription = close }.testTag("after160_close"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
            Text(stringResource(kindLabel150(shot.kind)), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp)) }
    }
    // nothing goes through to the camera behind
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).pointerInput(Unit) { detectTapGestures { } }.windowInsetsPadding(WindowInsets.safeDrawing).testTag("after160")) {
        if (maxWidth > maxHeight) { val low = maxHeight < 480.dp
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1.35f).fillMaxHeight()) { head(); view(Modifier.weight(1f).fillMaxWidth()) }
                Column(Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) { steps(); words() }
                    row(low)
                }
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            head(); steps(); view(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)); words(); Box(Modifier.padding(top = 10.dp, bottom = 12.dp)) { row(false) }
        }
    }
}
