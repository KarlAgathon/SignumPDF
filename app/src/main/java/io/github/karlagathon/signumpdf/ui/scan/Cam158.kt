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
import androidx.compose.foundation.layout.fillMaxSize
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
internal fun CamTop158(title: String, mayChange: Boolean, onClose: () -> Unit, onTitle: () -> Unit, auto: Boolean, onAuto: () -> Unit, flash: Int, lit: Boolean, hasFlash: Boolean, onFlash: () -> Unit, speed: io.github.karlagathon.signumpdf.scan.Speed178, speedOpen: Boolean, onSpeed: () -> Unit) {
    // the title keeps enough room for its words on a narrow telephone too
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.let { if (it < 350) 54.dp else if (it < 400) 60.dp else 66.dp }
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
        val close = stringResource(R.string.close)
        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = close }.testTag("cam_close158"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
        Row(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = mayChange, role = Role.Button, onClick = onTitle).padding(horizontal = 6.dp).testTag("cam_title150"),
            verticalAlignment = Alignment.CenterVertically) {
            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(title, Color.White, Modifier.weight(1f, fill = false), maxSp = 20f, minSp = 11f)
            if (mayChange) Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Gold150, modifier = Modifier.padding(start = 4.dp).size(24.dp))
        }
        TopKey158(null, stringResource(R.string.speed178_title), true, speedOpen, "cam_speed178", onSpeed, wide) { Gauge178(speed, it, Modifier.size(28.dp)) }
        TopKey158(if (auto) Icons.Outlined.MotionPhotosAuto else Icons.Outlined.TouchApp, stringResource(if (auto) R.string.d158_auto else R.string.d158_manual), true, false, "cam_auto", onAuto, wide)
        TopKey158(when (flash) { 1 -> Icons.Outlined.FlashOn; 2 -> Icons.Outlined.FlashOff; else -> Icons.Outlined.FlashAuto },
            stringResource(when (flash) { 1 -> R.string.d158_flash_on; 2 -> R.string.d158_flash_off; else -> R.string.d158_flash_auto }), hasFlash, lit, "cam_flash158", onFlash, wide)
    }
}

/** the same for a camera lying down: beside the picture, so the picture keeps the whole height */
@Composable
internal fun CamSide158(title: String, mayChange: Boolean, onClose: () -> Unit, onTitle: () -> Unit, auto: Boolean, onAuto: () -> Unit, flash: Int, lit: Boolean, hasFlash: Boolean, onFlash: () -> Unit, speed: io.github.karlagathon.signumpdf.scan.Speed178, speedOpen: Boolean, onSpeed: () -> Unit, modifier: Modifier) {
    // a low screen (small phone, everything enlarged): Auto and Flash stand side by side, so nothing is cut
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) { val tight = maxHeight < 320.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.3f)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        val close = stringResource(R.string.close)
        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = close }.testTag("cam_close158"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = mayChange, role = Role.Button, onClick = onTitle).padding(vertical = 6.dp).testTag("cam_title150"), horizontalAlignment = Alignment.CenterHorizontally) {
            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(title, Color.White, Modifier.fillMaxWidth(), maxSp = 17f, minSp = 10f)
            if (mayChange) Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Gold150, modifier = Modifier.size(24.dp))
        }
        val keys: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { wide ->
            TopKey158(if (auto) Icons.Outlined.MotionPhotosAuto else Icons.Outlined.TouchApp, stringResource(if (auto) R.string.d158_auto else R.string.d158_manual), true, false, "cam_auto", onAuto, wide, true)
            TopKey158(when (flash) { 1 -> Icons.Outlined.FlashOn; 2 -> Icons.Outlined.FlashOff; else -> Icons.Outlined.FlashAuto },
            stringResource(when (flash) { 1 -> R.string.d158_flash_on; 2 -> R.string.d158_flash_off; else -> R.string.d158_flash_auto }), hasFlash, lit, "cam_flash158", onFlash, wide, true)
        }
        TopKey158(null, stringResource(R.string.speed178_title), true, speedOpen, "cam_speed178", onSpeed, low = true) { Gauge178(speed, it, Modifier.size(26.dp)) }
        if (tight) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { keys(48.dp) } else keys(74.dp)
    }
    }
}

@Composable
private fun TopKey158(icon: ImageVector?, label: String, enabled: Boolean, on: Boolean, tag: String, run: () -> Unit, wide: androidx.compose.ui.unit.Dp = 74.dp, low: Boolean = false, picture: @Composable (Color) -> Unit = {}) {
    Column(Modifier.width(wide).clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, role = Role.Button, onClick = run).alpha(if (enabled) 1f else .4f).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = if (low) 1.dp else 3.dp).size(if (low) 38.dp else 44.dp).clip(CircleShape).then(if (on) Modifier.champagne() else Modifier.background(Color(0xB3101012))).border(1.dp, Color.White.copy(alpha = .22f), CircleShape), contentAlignment = Alignment.Center) {
            val tint = if (on) Color(0xFF18140C) else Gold150
            if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp)) else picture(tint) }
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, Color.White, Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 3.dp), maxSp = 13f, minSp = 9f)
    }
}
