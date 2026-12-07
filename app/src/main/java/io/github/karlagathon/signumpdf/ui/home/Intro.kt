package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** Next update: three short screens on the very first start — Open, Scan, Sign. Shown once; "Skip" any time. */
@Composable
fun IntroScreens(done: () -> Unit) {
    val c = LocalSignum.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val steps = listOf(
        Triple(Icons.Outlined.FolderOpen, R.string.intro_open_title, R.string.intro_open_text),
        Triple(Icons.Outlined.DocumentScanner, R.string.intro_scan_title, R.string.intro_scan_text),
        Triple(Icons.Outlined.Draw, R.string.intro_sign_title, R.string.intro_sign_text),
    )
    Dialog(done, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp).testTag("intro"),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                SButton(stringResource(R.string.intro_skip), done, outlined = false)
            }
            Spacer(Modifier.weight(1f))
            val (icon, title, text) = steps[step]
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(96.dp))
            Spacer(Modifier.height(24.dp))
            Text(stringResource(title), color = c.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(text), color = c.text2, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.indices.forEach { i -> Box(Modifier.size(10.dp).background(if (i == step) c.accent else c.separator, CircleShape)) }
            }
            Spacer(Modifier.height(20.dp))
            SButton(stringResource(if (step < steps.lastIndex) R.string.next else R.string.intro_start),
                { if (step < steps.lastIndex) step++ else done() }, Modifier.fillMaxWidth().testTag("intro_next"), outlined = false, primary = true)
        }
    }
}
