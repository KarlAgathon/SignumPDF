package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.SignumD
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SignumDialog

/** 1.7.3 test: Signum D is chosen only after its warning; the same two dialogs serve every place that offers filters. */
object SignumDAsk {
    var pending by mutableStateOf<Pair<ScanFilter, () -> Unit>?>(null)
        private set
    fun ask(before: ScanFilter, then: () -> Unit) { pending = before to then }
    fun close() { pending = null }
}

@Composable
fun SignumDDialogs() {
    Sd2Dialog178()
    SignumDAsk.pending?.let { (before, then) ->
        SignumDialog(stringResource(R.string.signumd_title), SignumDAsk::close, confirmLabel = stringResource(R.string.signumd_enable),
            onConfirm = { SignumDAsk.close(); SignumD.enable(before); then() }, icon = Icons.Outlined.Warning) {
            Box(Modifier.testTag("signumd_warning")) { Hint(stringResource(R.string.signumd_warning)) }
        }
    }
    if (SignumD.notice) SignumDialog(stringResource(R.string.signumd_off_title), SignumD::seen, dismissLabel = null,
        confirmLabel = stringResource(R.string.ok), onConfirm = SignumD::seen, icon = Icons.Outlined.Info) {
        Box(Modifier.testTag("signumd_off")) { Hint(stringResource(R.string.signumd_off_text, stringResource(scanFilterLabels.getValue(SignumD.previous())))) }
    }
}

/** the gold "!" that marks the experimental filter */
@Composable
internal fun SignumDBadge(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Color(0xFFE3B341)), contentAlignment = Alignment.Center) {
        Text("!", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.68f).sp, lineHeight = (size.value * 0.68f).sp)
    }
}
