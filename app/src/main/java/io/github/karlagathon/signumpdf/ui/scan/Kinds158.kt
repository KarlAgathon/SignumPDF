package io.github.karlagathon.signumpdf.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.champagne
import kotlinx.coroutines.launch
import kotlin.math.abs

/** the order in "Šta skeniraš?" */
internal val KINDS158 = listOf(ScanKind.DOCUMENT, ScanKind.CARD, ScanKind.PASSPORT, ScanKind.BOOK, ScanKind.BUSINESS, ScanKind.WHITEBOARD, ScanKind.QR)

/** Pure (tested): the endless row of pictures; page [START158] shows the kind that was used last */
internal const val START158 = 6_000
internal fun kindAt158(page: Int, first: ScanKind): ScanKind { val n = KINDS158.size; return KINDS158[(((page - START158 + KINDS158.indexOf(first).coerceAtLeast(0)) % n) + n) % n] }

/** what to do, and what comes out of it */
internal fun kindText158(k: ScanKind): Pair<Int, Int> = when (k) {
    ScanKind.DOCUMENT -> R.string.d158_doc_1 to R.string.d158_doc_2
    ScanKind.CARD -> R.string.d158_card_1 to R.string.d158_card_2
    ScanKind.PASSPORT -> R.string.d158_pass_1 to R.string.d158_pass_2
    ScanKind.BOOK -> R.string.d158_book_1 to R.string.d158_book_2
    ScanKind.BUSINESS -> R.string.d158_biz_1 to R.string.d158_biz_2
    ScanKind.WHITEBOARD -> R.string.d158_board_1 to R.string.d158_board_2
    ScanKind.QR -> R.string.d159_qr_1 to R.string.d159_qr_2
}

/** 1.5.8 (owner 22.12.2026, mockup "Šta skeniraš konačno"): one big picture, swiped left and right, its explanation below, one gold button. */
@Composable
internal fun Kinds158(first: ScanKind, onOpen: (ScanKind) -> Unit, onClose: () -> Unit) {
    var way by remember { mutableStateOf(false) }
    io.github.karlagathon.signumpdf.ui.components.LowBars158()
    BackHandler { if (way) way = false else onClose() }
    val pager = rememberPagerState(START158) { START158 * 2 }
    val now by remember { derivedStateOf { kindAt158(pager.currentPage, first) } }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0A08)).testTag("kinds158")) {
        Behind158(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Color(0x99000000)))
        // a tablet is held further away: everything a little bigger
        val density = androidx.compose.ui.platform.LocalDensity.current; val big = if (fit157().tablet) 1.25f else 1f
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density * big, density.fontScale)) { BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val flat = maxWidth > maxHeight
            val low = flat && maxHeight < 480.dp
            val room = if (flat) maxWidth * .54f else maxWidth
            val cardH = (if (low) maxHeight * .74f else if (flat) maxHeight * .6f else maxHeight * .43f).coerceIn(170.dp, 460.dp)
            val cardW = minOf(room * .74f, cardH * .98f, 430.dp)
            val pictures: @Composable (Modifier) -> Unit = { m ->
                HorizontalPager(pager, m.height(cardH + 8.dp).testTag("kinds_pager158"), contentPadding = PaddingValues(horizontal = (room - cardW) / 2), pageSize = PageSize.Fixed(cardW), pageSpacing = 14.dp,
                    beyondViewportPageCount = 1, verticalAlignment = Alignment.CenterVertically) { i ->
                    val k = kindAt158(i, first); val label = stringResource(kindLabel150(k)); val mid = i == pager.currentPage
                    val shape = RoundedCornerShape(28.dp)
                    Column(Modifier.width(cardW).height(cardH).graphicsLayer {
                            val far = abs(pager.currentPage - i + pager.currentPageOffsetFraction).coerceIn(0f, 1f); val s = 1f - .2f * far; scaleX = s; scaleY = s; alpha = 1f - .5f * far }
                        .clip(shape).background(Color(0x6B0C0B09)).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .17f), Color.White.copy(alpha = .05f))))
                        .border(if (mid) 2.5.dp else 1.dp, if (mid) Gold150 else Color.White.copy(alpha = .2f), shape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { if (i == pager.currentPage) onOpen(k) else scope.launch { pager.animateScrollToPage(i) } }
                        .semantics { contentDescription = label }.testTag(if (mid) "kind_now158" else "kind_side158"), horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.weight(1f).fillMaxWidth()) { kindPicture158(k, Offset(size.width / 2, size.height * .53f), minOf(size.width / 262f, size.height / 224f)) }
                        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, if (mid) Gold150 else Color.White, Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = if (low) 12.dp else 24.dp),
                            maxSp = if (low) 22f else 28f, minSp = 15f)
                    }
                }
            }
            val words: @Composable (Modifier) -> Unit = { m ->
                val (a, b) = kindText158(now)
                Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(a), color = Color(0xFFF7F4EC), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.testTag("kind_text158"))
                    Text(stringResource(b), color = Color(0xFFE6E2D8), fontSize = 17.sp, lineHeight = 23.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    // the same choice as in Settings, right where it is needed
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        if (now == ScanKind.CARD) Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { way = true }.padding(horizontal = 12.dp, vertical = 10.dp).testTag("kind_way158"), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.d158_way_now, stringResource(if (Prefs.carefulCard158) R.string.d158_careful else R.string.d158_fast)), color = Gold150, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Gold150, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
            val go: @Composable () -> Unit = {
                val label = stringResource(R.string.t_scan)
                Column(Modifier.clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button) { onOpen(now) }.padding(horizontal = 14.dp, vertical = 4.dp).testTag("kinds_scan158"), horizontalAlignment = Alignment.CenterHorizontally) {
                    val side = if (low) 66.dp else 82.dp
                    Box(Modifier.size(side).border(2.5.dp, Gold150, CircleShape).padding(6.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PhotoCamera, null, tint = Color(0xFF18140C), modifier = Modifier.size(side * .4f)) }
                    Text(label, color = Gold150, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
            }
            val title: @Composable (Modifier) -> Unit = { m -> Text(stringResource(R.string.d158_what), color = Color.White, fontSize = if (low) 25.sp else 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = m) }
            if (flat) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                pictures(Modifier.width(room))
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) { title(Modifier.fillMaxWidth().padding(horizontal = 40.dp).padding(bottom = if (low) 6.dp else 18.dp)); words(Modifier.fillMaxWidth()); go() }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                title(Modifier.fillMaxWidth().padding(start = 56.dp, end = 56.dp, top = 52.dp, bottom = 12.dp))
                pictures(Modifier.fillMaxWidth()); words(Modifier.fillMaxWidth().heightIn(min = 168.dp).padding(horizontal = 26.dp, vertical = 14.dp)); Box(Modifier.padding(bottom = 26.dp)) { go() }
            }
            Box(Modifier.align(Alignment.TopStart).padding(4.dp).size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).testTag("kinds_close158"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(28.dp)) }
        } }
        if (way) Column(Modifier.matchParentSize().background(Color(0xFF0A0A0B)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.safeDrawing).testTag("kinds_way158")) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button) { way = false }.testTag("way_back158"), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = Color.White) }
                Text(stringResource(R.string.scan_kind_card), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) { CardWay158() }
        }
    }
}

/** the camera already runs behind the glass, so it opens at once; nothing is looked at, taken or kept here */
@Composable
private fun Behind158(modifier: Modifier) {
    val ctx = LocalContext.current; val owner = LocalLifecycleOwner.current
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
    val used = remember { arrayOfNulls<Pair<ProcessCameraProvider, Preview>>(1) }
    val alive = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    DisposableEffect(Unit) { onDispose { alive.set(false); used[0]?.let { (p, u) -> runCatching { p.unbind(u) } } } }
    AndroidView(factory = { c ->
        PreviewView(c).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            val future = ProcessCameraProvider.getInstance(c)
            future.addListener({ runCatching {
                if (alive.get()) { val p = future.get(); val u = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }
                    p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, u); used[0] = p to u }
            } }, ContextCompat.getMainExecutor(c))
        }
    }, modifier = modifier.blur(22.dp).semantics { contentDescription = "" })
}
