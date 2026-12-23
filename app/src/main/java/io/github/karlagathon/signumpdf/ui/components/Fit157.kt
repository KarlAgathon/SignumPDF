package io.github.karlagathon.signumpdf.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * 1.5.7 (owner 22.12.2026, mockups "Jedno ispod drugog" and "Donji meni"): menus fill the whole screen of every device, one row
 * below the other, and the sizes go with the screen. Pure (tested).
 */
internal data class Fit157(val tablet: Boolean, val lying: Boolean, val width: Int, val height: Int) {
    /** a phone lying down: little height */
    val low get() = lying && height < 480
    /** the four big buttons in one row, and the four big fields at the bottom */
    val one get() = lying || tablet
    val favourites get() = if (tablet) (if (lying) 5 else 3) else if (lying) 4 else 2
    val thumb get() = if (tablet) (if (lying) 112 else 136) else if (low) 58 else 90
    /** letters and icons a little bigger on a tablet: it is held further away */
    val scale get() = if (!tablet) 1f else if (minOf(width, height) >= 720) 1.15f else 1.08f
    fun groups(font: Float) = if (width < 330 || font > 1.35f) 1 else if (width >= 600) 3 else 2
    fun tools(font: Float) = if (width < 330 || font > 1.35f) 1 else if (width >= 1000) 4 else if (width >= 600) 3 else 2
}

@Composable
internal fun fit157(): Fit157 { val c = LocalConfiguration.current
    return Fit157(c.smallestScreenWidthDp >= 600, c.orientation == Configuration.ORIENTATION_LANDSCAPE, c.screenWidthDp, c.screenHeightDp) }

/** a menu screen: the whole width, never under the camera or the buttons of the phone at the side */
@Composable
internal fun Full157(content: @Composable () -> Unit) {
    val fit = fit157(); val d = LocalDensity.current; val s = fit.scale
    LowBars158()
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        CompositionLocalProvider(LocalDensity provides if (s == 1f) d else Density(d.density * s, d.fontScale)) { content() }
    }
}

@Composable
internal fun LowBars158() {
    val fit = fit157()
    // 1.5.8 (mockup "Telefon položeno"): a phone lying down has little height — the clock comes back when pulled down
    val window = (androidx.compose.ui.platform.LocalView.current.context as? android.app.Activity)?.window ?: io.github.karlagathon.signumpdf.ui.App.activity?.window
    androidx.compose.runtime.DisposableEffect(fit.low, window) {
        val ctl = if (fit.low) window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) } else null
        ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        onDispose { ctl?.show(androidx.core.view.WindowInsetsCompat.Type.statusBars()) }
    }
}
