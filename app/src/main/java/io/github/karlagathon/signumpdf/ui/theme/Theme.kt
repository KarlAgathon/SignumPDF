package io.github.karlagathon.signumpdf.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.ThemeMode

/** Every colour of the app comes from here. Accent = thin structural outline only (gold in Dark, blue in Light). */
@Immutable
data class SignumColors(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val text2: Color,
    val muted: Color,
    val accent: Color,
    val separator: Color,
    val homeIcon: Color,
    val homeOutline: Color,
    val cardOutline: Color,
    val selectedFill: Color,
    val brandRed: Color,
    val error: Color,
    val handle: Color,
)

val DarkTokens = SignumColors(
    dark = true,
    background = Color(0xFF0B0B0C), surface = Color(0xFF161618), surface2 = Color(0xFF1C1C1F),
    text = Color(0xFFFFFFFF), text2 = Color(0xFFA0A0A0), muted = Color(0xFF969696),
    accent = Color(0xFFC7AA72), separator = Color(0xFF2A2A2E), homeIcon = Color(0xFFE2C98F), homeOutline = Color(0xFF34343A), cardOutline = Color(0xFF2E2E33), selectedFill = Color(0xFF231F17),
    brandRed = Color(0xFFE01B24), error = Color(0xFFD77979), handle = Color(0xFF4DA3FF),
)

val LightTokens = SignumColors(
    dark = false,
    background = Color(0xFFFFFFFF), surface = Color(0xFFF7F9FB), surface2 = Color(0xFFF0F3F6),
    text = Color(0xFF111111), text2 = Color(0xFF4B5563), muted = Color(0xFF5F6B7A),
    // #58A8CF is a little light for focus states on white; this deeper sky/ocean blue keeps 3:1 contrast.
    accent = Color(0xFF3C8DB8), separator = Color(0xFFDDE3EA), homeIcon = Color(0xFF775715), homeOutline = Color(0xFF96783E), cardOutline = Color(0xFF758A99), selectedFill = Color(0xFFE8EEF3),
    brandRed = Color(0xFFD0161F), error = Color(0xFFB3261E), handle = Color(0xFF1A73E8),
)

object Dims {
    val border = 1.dp
    val tileRadius = 13.dp
    val panelRadius = 14.dp
    val margin = 16.dp
    val gap = 10.dp
    val pad = 14.dp
    val icon = 26.dp
    val touch = 48.dp
}

val LocalSignum = staticCompositionLocalOf { DarkTokens }

@Composable
fun isDarkUi(): Boolean = when (Prefs.themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun SignumTheme(content: @Composable () -> Unit) {
    val base = if (isDarkUi()) DarkTokens else LightTokens
    // next update: "Easy view" — larger text and buttons, stronger contrast for secondary text (older users)
    val easy = io.github.karlagathon.signumpdf.data.Prefs.easyView
    val t = if (!easy) base else base.copy(text2 = base.text, muted = base.text2)
    val scheme = if (t.dark) darkColorScheme(
        primary = t.text, onPrimary = t.background, secondary = t.text2, background = t.background,
        surface = t.surface, onSurface = t.text, onBackground = t.text, surfaceVariant = t.surface2,
        onSurfaceVariant = t.text2, outline = t.accent, outlineVariant = t.separator, error = t.error,
        surfaceContainer = t.surface, surfaceContainerHigh = t.surface2, surfaceContainerHighest = t.surface2,
        surfaceContainerLow = t.surface, secondaryContainer = t.selectedFill, onSecondaryContainer = t.text,
        primaryContainer = t.selectedFill, onPrimaryContainer = t.text,
    ) else lightColorScheme(
        primary = t.text, onPrimary = t.background, secondary = t.text2, background = t.background,
        surface = t.surface, onSurface = t.text, onBackground = t.text, surfaceVariant = t.surface2,
        onSurfaceVariant = t.text2, outline = t.accent, outlineVariant = t.separator, error = t.error,
        surfaceContainer = t.surface, surfaceContainerHigh = t.surface2, surfaceContainerHighest = t.surface2,
        surfaceContainerLow = t.surface, secondaryContainer = t.selectedFill, onSecondaryContainer = t.text,
        primaryContainer = t.selectedFill, onPrimaryContainer = t.text,
    )
    val type = Typography(
        titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 16.sp),
        bodyMedium = TextStyle(fontSize = 15.sp),
        bodySmall = TextStyle(fontSize = 13.sp),
        labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 13.sp),
    )
    val density = androidx.compose.ui.platform.LocalDensity.current
    // beta.26 (1.4.2): text size in four steps on top of the system setting (and of easy view)
    val step = floatArrayOf(0.9f, 1f, 1.12f, 1.25f)[io.github.karlagathon.signumpdf.data.Prefs.textSize]
    // 1.6.5 (owner 25.12.2026): whatever the phone asks for, at least 360 dp of width stay and the system letters grow to 1.3 at most;
    // the text size chosen inside the app comes on top of that
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp
    val fit = if (narrow in 1..359) narrow / 360f else 1f
    val font = density.fontScale.coerceAtMost(1.3f)
    val scaled = if (!easy) androidx.compose.ui.unit.Density(density.density * fit, font * step)
        else androidx.compose.ui.unit.Density(density.density * fit * 1.10f, font * 1.12f * step)
    CompositionLocalProvider(LocalSignum provides t, androidx.compose.ui.platform.LocalDensity provides scaled) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
