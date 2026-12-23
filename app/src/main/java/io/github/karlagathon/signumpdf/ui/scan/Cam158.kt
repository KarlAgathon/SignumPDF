package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MotionPhotosAuto
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.champagne

/** 1.5.8 (mockup "Skeniranje čisto"): close, what is scanned (a tap changes it), takes by itself / by hand, light — nothing else */
@Composable
internal fun CamTop158(title: String, mayChange: Boolean, onClose: () -> Unit, onTitle: () -> Unit, auto: Boolean, onAuto: () -> Unit, flash: Int, lit: Boolean, hasFlash: Boolean, onFlash: () -> Unit) {
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
        val close = stringResource(R.string.close)
        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = close }.testTag("cam_close158"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
        Row(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = mayChange, role = Role.Button, onClick = onTitle).padding(horizontal = 6.dp).testTag("cam_title150"),
            verticalAlignment = Alignment.CenterVertically) {
            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(title, Color.White, Modifier.weight(1f, fill = false), maxSp = 20f, minSp = 13f)
            if (mayChange) Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Gold150, modifier = Modifier.padding(start = 4.dp).size(24.dp))
        }
        TopKey158(if (auto) Icons.Outlined.MotionPhotosAuto else Icons.Outlined.TouchApp, stringResource(if (auto) R.string.d158_auto else R.string.d158_manual), true, false, "cam_auto", onAuto)
        TopKey158(when (flash) { 1 -> Icons.Outlined.FlashOn; 2 -> Icons.Outlined.FlashOff; else -> Icons.Outlined.FlashAuto },
            stringResource(when (flash) { 1 -> R.string.d158_flash_on; 2 -> R.string.d158_flash_off; else -> R.string.d158_flash_auto }), hasFlash, lit, "cam_flash158", onFlash)
    }
}

/** the same for a camera lying down: beside the picture, so the picture keeps the whole height */
@Composable
internal fun CamSide158(title: String, mayChange: Boolean, onClose: () -> Unit, onTitle: () -> Unit, auto: Boolean, onAuto: () -> Unit, flash: Int, lit: Boolean, hasFlash: Boolean, onFlash: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        val close = stringResource(R.string.close)
        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = close }.testTag("cam_close158"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = mayChange, role = Role.Button, onClick = onTitle).padding(vertical = 6.dp).testTag("cam_title150"), horizontalAlignment = Alignment.CenterHorizontally) {
            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(title, Color.White, Modifier.fillMaxWidth(), maxSp = 17f, minSp = 10f)
            if (mayChange) Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Gold150, modifier = Modifier.size(24.dp))
        }
        TopKey158(if (auto) Icons.Outlined.MotionPhotosAuto else Icons.Outlined.TouchApp, stringResource(if (auto) R.string.d158_auto else R.string.d158_manual), true, false, "cam_auto", onAuto)
        TopKey158(when (flash) { 1 -> Icons.Outlined.FlashOn; 2 -> Icons.Outlined.FlashOff; else -> Icons.Outlined.FlashAuto },
            stringResource(when (flash) { 1 -> R.string.d158_flash_on; 2 -> R.string.d158_flash_off; else -> R.string.d158_flash_auto }), hasFlash, lit, "cam_flash158", onFlash)
    }
}

@Composable
private fun TopKey158(icon: ImageVector, label: String, enabled: Boolean, on: Boolean, tag: String, run: () -> Unit) {
    Column(Modifier.width(74.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, role = Role.Button, onClick = run).alpha(if (enabled) 1f else .4f).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = 3.dp).size(44.dp).clip(CircleShape).then(if (on) Modifier.champagne() else Modifier.background(Color(0xB3101012))).border(1.dp, Color.White.copy(alpha = .22f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (on) Color(0xFF18140C) else Gold150, modifier = Modifier.size(24.dp)) }
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, Color.White, Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 3.dp), maxSp = 13f, minSp = 9f)
    }
}

/** one short sentence on a see-through plate: what to do now, and why */
internal class Tip158(val icon: ImageVector, val title: String, val sub: String? = null)

@Composable
internal fun TipPlate158(tip: Tip158, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    // a little darker than glass, so white letters stay readable on a white table too
    Row(modifier.clip(shape).background(Color(0xB8101012)).border(1.dp, Color.White.copy(alpha = .2f), shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag("cam_hint"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(tip.icon, null, tint = Color(0xFF18140C), modifier = Modifier.size(24.dp)) }
        Column(Modifier.padding(start = 14.dp).weight(1f, fill = false)) {
            Text(tip.title, color = Color.White, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            if (tip.sub != null) Text(tip.sub, color = Color(0xFFE9E6DF), fontSize = 15.sp, lineHeight = 19.sp)
        }
    }
}

/** the side of the card that was just taken, a little larger for a moment: everybody sees at once whether it can be read */
@Composable
internal fun BoxScope.Taken158(picture: Bitmap?, shown: Boolean) {
    if (picture == null || !shown || picture.isRecycled) return
    val grow = remember(picture) { Animatable(.74f) }
    LaunchedEffect(picture) { grow.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    val shape = RoundedCornerShape(18.dp)
    // room for "Front / Back" above and the sentence below, so nothing lies on the card; the tick stands in both of them already
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .7f)).padding(horizontal = 16.dp, vertical = 76.dp).testTag("cam_taken158"), contentAlignment = Alignment.Center) {
        Image(picture.asImageBitmap(), stringResource(R.string.d150_step_front), Modifier.aspectRatio(picture.width.toFloat() / picture.height.coerceAtLeast(1)).testTag("cam_taken_picture158")
            .graphicsLayer { scaleX = grow.value; scaleY = grow.value }.clip(shape).background(Color.White).border(3.dp, Gold150, shape), contentScale = ContentScale.Fit)
    }
}

/**
 * 1.5.9 (owner 23.12.2026): the card shown for a moment after the front was taken. It was drawn 260 pixels wide, made for
 * the small picture beside "turn it over", and looked blurred on the whole screen although the scan itself was sharp.
 * Now it is the finished side as it stands on the sheet. Fast shows only the small picture, so it stays quick.
 */
internal fun takenPicture158(page: ScanPage): Bitmap? = runCatching {
    (if (io.github.karlagathon.signumpdf.data.Prefs.carefulCard158) renderCardSide(page, 3000) else renderScanPage(page, 260, composeCard = false))?.bitmap?.apply { setHasMipMap(true) }
}.getOrNull()
