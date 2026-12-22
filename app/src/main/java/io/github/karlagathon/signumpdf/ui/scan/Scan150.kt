package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.asImageBitmap
import io.github.karlagathon.signumpdf.ui.theme.choice152
import io.github.karlagathon.signumpdf.ui.theme.champagne
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import kotlin.math.abs

/** 1.5.0 (owner 21.12.2026, mockups "Nastavi skenirati", "Kamera B", "Lična vodič", "Pasoš vodič"): gold / black / white. */
internal val Gold150 = Color(0xFFE2C98F)
internal val Tile150 = Color(0xFF161619)
private val Grey150 = Color(0xFF9A9A9A)

internal fun kindLabel150(k: ScanKind): Int = when (k) {
    ScanKind.DOCUMENT -> R.string.scan_kind_doc
    ScanKind.CARD -> R.string.scan_kind_card
    ScanKind.PASSPORT -> R.string.scan_kind_passport
    ScanKind.WHITEBOARD -> R.string.scan_kind_whiteboard
    ScanKind.BOOK -> R.string.scan_kind_book
    ScanKind.BUSINESS -> R.string.scan_kind_business
}

@Composable
private fun Labelled150(label: String, labelColor: Color, content: @Composable () -> Unit) {
    Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(88.dp), contentAlignment = Alignment.Center) { content() }
        Text(label, color = labelColor, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/**
 * The bottom row: pages (gallery while there are none) / shutter with the steady ring / gold Done — the two side
 * buttons are the same circle, both carry the page count.
 */
@Composable
internal fun CamBottom150(
    pages: Int, steady: Float, auto: Boolean, shutterEnabled: Boolean, sideEnabled: Boolean, doneEnabled: Boolean,
    onPages: () -> Unit, onGallery: () -> Unit, onShoot: () -> Unit, onDone: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        CamPages158(pages, sideEnabled, onPages, onGallery)
        CamShutter158(steady, auto, shutterEnabled, onShoot)
        CamDone158(pages, doneEnabled, onDone)
    }
}

/** the gallery until the first picture; then the pages that were taken, with their number */
@Composable
internal fun CamPages158(pages: Int, enabled: Boolean, onPages: () -> Unit, onGallery: () -> Unit) {
    if (pages > 0) {
        val label = stringResource(R.string.scan_pages_taken, pages)
        Labelled150(stringResource(R.string.d150_pages), Color.White) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onPages)
                .semantics { contentDescription = label }.testTag("scan_page_count"), contentAlignment = Alignment.Center) {
                val shape = RoundedCornerShape(4.dp)
                if (pages > 2) Box(Modifier.offset(7.dp, 6.dp).size(38.dp, 52.dp).clip(shape).background(Color(0xFFC9C9C9)).border(.8.dp, Color(0xFF777777), shape))
                if (pages > 1) Box(Modifier.offset(3.5.dp, 3.dp).size(38.dp, 52.dp).clip(shape).background(Color(0xFFE4E4E4)).border(.8.dp, Color(0xFF777777), shape))
                Column(Modifier.size(38.dp, 52.dp).clip(shape).background(Color.White).padding(horizontal = 6.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (k in 0 until 4) Box(Modifier.fillMaxWidth(if (k % 2 == 0) 1f else .7f).height(2.5.dp).background(Color(0xFF9A9A9A))) }
                Box(Modifier.align(Alignment.TopEnd).size(26.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
                    Text(pages.toString(), color = Color(0xFF18140C), fontSize = if (pages > 99) 10.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
    } else Labelled150(stringResource(R.string.gallery), Color.White) {
        Box(Modifier.size(64.dp).alpha(if (enabled) 1f else .45f).clip(CircleShape).background(Tile150).border(1.dp, Color.White.copy(alpha = .22f), CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onGallery)
            .testTag("cam_gallery150"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PhotoLibrary, stringResource(R.string.gallery), tint = Gold150, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
internal fun CamShutter158(steady: Float, auto: Boolean, enabled: Boolean, onShoot: () -> Unit) {
    val shutterLabel = stringResource(R.string.nav_scan)
    Box(Modifier.size(90.dp).semantics { contentDescription = shutterLabel }
        .clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onShoot).testTag("shutter"), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(86.dp)) {
            drawCircle(Gold150, size.minDimension / 2 - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
            if (auto && steady > 0f) drawArc(Color.White, -90f, 360f * steady, false,
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        }
        Box(Modifier.size(68.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PhotoCamera, null, tint = Color.Black, modifier = Modifier.size(32.dp))
        }
    }
}

/** stands there only when there is something to finish */
@Composable
internal fun CamDone158(pages: Int, enabled: Boolean, onDone: () -> Unit) {
    if (pages <= 0) { Spacer(Modifier.width(96.dp).height(1.dp)); return }
    val doneLabel = stringResource(R.string.done)
    Labelled150(doneLabel, Gold150) {
        Box(Modifier.size(66.dp).alpha(if (enabled) 1f else .45f).clip(CircleShape).champagne().clickable(enabled = enabled, role = Role.Button, onClick = onDone)
            .semantics { contentDescription = doneLabel }.testTag("cam_pages"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, tint = Color(0xFF18140C), modifier = Modifier.size(36.dp))
        }
    }
}

/** "1 Prednja — 2 Zadnja" (ID card) or "1 Stranica sa slikom — 2 Ostale" (passport). */
@Composable
internal fun StepChips150(kind: ScanKind, second: Boolean, modifier: Modifier) {
    val first = if (kind == ScanKind.PASSPORT) R.string.d150_step_photo else R.string.d150_step_front
    val next = if (kind == ScanKind.PASSPORT) R.string.d150_step_more else R.string.d150_step_back
    Row(modifier.testTag("cam_steps150"), verticalAlignment = Alignment.CenterVertically) {
        @Composable fun chip(n: Int, text: Int, active: Boolean, done: Boolean) {
            Row(Modifier.clip(RoundedCornerShape(12.dp)).background(if (active) Champagne.Chosen else Color(0xCC1E1E1E))
                .border(if (active) 2.dp else 1.dp, if (active || done) Gold150 else Color(0xFF5A5A5A), RoundedCornerShape(12.dp)).heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (done) Icon(Icons.Outlined.Check, null, tint = Gold150, modifier = Modifier.size(18.dp).padding(end = 2.dp))
                else Text("$n  ", color = if (active) Gold150 else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(text), color = if (active || done) Gold150 else Color.White, fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        chip(1, first, !second, second)
        Box(Modifier.width(18.dp).height(2.dp).background(if (second) Gold150 else Color(0xFF5A5A5A)))
        chip(2, next, second, false)
    }
}

/** Four rounded corners of the ID / passport guide (instead of the dashed frame); gold once the card sits right. */
internal fun DrawScope.guideCorners150(l: Float, t: Float, r: Float, b: Float, color: Color) {
    val arm = minOf(r - l, b - t) * .16f
    val rad = arm * .45f
    val st = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    for ((x, y, sx, sy) in listOf(floatArrayOf(l, t, 1f, 1f), floatArrayOf(r, t, -1f, 1f), floatArrayOf(r, b, -1f, -1f), floatArrayOf(l, b, 1f, -1f))) {
        drawPath(Path().apply {
            moveTo(x, y + sy * arm)
            lineTo(x, y + sy * rad)
            quadraticTo(x, y, x + sx * rad, y)
            lineTo(x + sx * arm, y)
        }, color, style = st)
    }
}

/** Gold arrows pointing out of the frame: "move closer" (shown only when the camera already says the card is too small). */
internal fun DrawScope.closerArrows150(l: Float, t: Float, r: Float, b: Float) {
    val s = 11.dp.toPx(); val w = 3.5.dp.toPx(); val g = 18.dp.toPx()
    val cx = (l + r) / 2; val cy = (t + b) / 2
    fun arrow(x: Float, y: Float, dx: Float, dy: Float) {
        drawLine(Gold150, Offset(x - dx * s, y - dy * s), Offset(x + dx * s, y + dy * s), w, StrokeCap.Round)
        drawLine(Gold150, Offset(x + dx * s, y + dy * s), Offset(x + dx * s - (dx + dy) * s * .6f, y + dy * s - (dy - dx) * s * .6f), w, StrokeCap.Round)
        drawLine(Gold150, Offset(x + dx * s, y + dy * s), Offset(x + dx * s - (dx - dy) * s * .6f, y + dy * s - (dy + dx) * s * .6f), w, StrokeCap.Round)
    }
    arrow(cx, t + g, 0f, -1f); arrow(cx, b - g, 0f, 1f); arrow(l + g, cy, -1f, 0f); arrow(r - g, cy, 1f, 0f)
}

/**
 * "Nastavi skenirati": what comes next (five big cards, the last kind pre-selected), the "Više stranica zaredom"
 * switch (remembered) and a gold "Otvori kameru".
 */
@Composable
internal fun ContinueSheet150(start: ScanKind, onOpen: (ScanKind, Boolean) -> Unit, onDismiss: () -> Unit) {
    var chosen by remember { mutableStateOf(if (start in WHEEL150.take(5)) start else ScanKind.DOCUMENT) }
    var multi by remember { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.scanContinuous150) }
    androidx.compose.ui.window.Dialog(onDismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
        .testTag("scan_continue_sheet150")) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF121212))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.navigationBars).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(56.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF5A5A5A)))
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.d150_continue_title), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.d150_continue_sub), color = Grey150, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
            WHEEL150.take(5).forEach { k ->
                val on = k == chosen
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Tile150)
                    .border(if (on) 2.dp else 1.dp, if (on) Gold150 else Champagne.Edge, RoundedCornerShape(16.dp))
                    .clickable(role = Role.RadioButton) { chosen = k }.padding(10.dp).testTag("scan_next_${k.name}"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Champagne.Chosen else Color(0xFF202023)), contentAlignment = Alignment.Center) {
                        KindIcon150(k, Gold150, Modifier.size(32.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(stringResource(kindLabel150(k)), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text(stringResource(kindSub150(k)), color = Grey150, fontSize = 14.sp, maxLines = 2)
                    }
                    if (on) Icon(Icons.Outlined.Check, null, tint = Gold150, modifier = Modifier.size(28.dp))
                }
            }
            Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { multi = !multi }.padding(vertical = 12.dp).testTag("scan_multi150"),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.d150_multi), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.d150_multi_sub), color = Grey150, fontSize = 14.sp)
                }
                Switch(multi, { multi = it }, colors = SwitchDefaults.colors(checkedThumbColor = Gold150, checkedTrackColor = Color(0xFF3A3324), checkedBorderColor = Champagne.Line,
                    uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF3A3A3A), uncheckedBorderColor = Color(0xFF5A5A5A)))
            }
            // 1.5.3: no pill — the round gold button of the camera
            Column(Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { onOpen(chosen, multi) }
                .padding(horizontal = 16.dp, vertical = 4.dp).testTag("scan_open_camera150"), horizontalAlignment = Alignment.CenterHorizontally) {
                io.github.karlagathon.signumpdf.ui.components.GoldRound153(Icons.Outlined.PhotoCamera, 80.dp)
                Text(stringResource(R.string.d150_open_camera), color = Gold150, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    }
}

/** 1.5.2 (mockup "Lična vodič"): the front already taken, and a card that turns over — display only. */
@Composable
internal fun TurnCard152(front: android.graphics.Bitmap?) {
    val turn = androidx.compose.animation.core.rememberInfiniteTransition(label = "turn152").animateFloat(0f, 180f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1300, delayMillis = 700, easing = androidx.compose.animation.core.FastOutSlowInEasing)), label = "turn152")
    Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xCC101012)).padding(horizontal = 12.dp, vertical = 8.dp).testTag("cam_turn152"),
        verticalAlignment = Alignment.CenterVertically) {
        if (front != null) {
            Box(Modifier.width(66.dp).height(42.dp).clip(RoundedCornerShape(5.dp)).background(Color.White).border(1.5.dp, Gold150, RoundedCornerShape(5.dp))) {
                androidx.compose.foundation.Image(front.asImageBitmap(), stringResource(R.string.d150_step_front), Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
            Icon(Icons.Outlined.Check, null, tint = Gold150, modifier = Modifier.padding(horizontal = 6.dp).size(20.dp))
        }
        Canvas(Modifier.width(66.dp).height(42.dp)) {
            // the card seen while it turns round its upright axis: first the side with the photo, then the back
            val a = Math.toRadians(turn.value.toDouble())
            val half = (abs(kotlin.math.cos(a)).toFloat() * size.width / 2).coerceAtLeast(1.5.dp.toPx())
            val cx = size.width / 2; val st = Stroke(2.dp.toPx())
            drawRoundRect(Gold150, Offset(cx - half, 2.dp.toPx()), androidx.compose.ui.geometry.Size(half * 2, size.height - 4.dp.toPx()),
                androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = st)
            if (half > size.width * .2f) {
                val l = cx - half
                if (turn.value < 90f) {
                    drawCircle(Gold150, half * .24f, Offset(l + half * .5f, size.height * .45f), style = st)
                    for (k in 0..2) drawLine(Gold150, Offset(l + half * .95f, size.height * (.3f + .2f * k)), Offset(l + half * 1.7f, size.height * (.3f + .2f * k)), 2.dp.toPx())
                } else {
                    for (k in 0..2) drawLine(Gold150, Offset(l + half * .25f, size.height * (.3f + .2f * k)), Offset(l + half * 1.75f, size.height * (.3f + .2f * k)), 2.dp.toPx())
                }
            }
        }
    }
}
