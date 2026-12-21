package io.github.karlagathon.signumpdf.ui.home

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrandingWatermark
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * 1.4.6 item 10 (owner 21.12.2026, mockup "SIGNUM_1.4.6_Datoteke_alati"): "Process all" became "Obradi" (Process) —
 * one tap shows what can be done with the chosen PDFs right here; choosing one opens the batch screen with it set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProcessSheet146(uris: List<Uri>, onClose: () -> Unit) {
    val c = LocalSignum.current
    val gold = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
    ModalBottomSheet(onDismissRequest = onClose, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 16.dp).testTag("process146_sheet")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Handyman, null, tint = gold, modifier = Modifier.size(26.dp))
                Text(pluralStringResource(R.plurals.p146_process_n, uris.size, uris.size), color = c.text, fontSize = 21.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
            Text(stringResource(R.string.f146_process_sub), color = c.text2, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            val ops = listOf(
                Triple("COMPRESS", Icons.Outlined.Compress, R.string.compress to R.string.b2_d_compress),
                Triple("PROTECT", Icons.Outlined.Lock, R.string.t_protect to R.string.b2_d_protect),
                Triple("OCR", Icons.Outlined.TextFields, R.string.t_ocr to R.string.b2_d_ocr),
                Triple("PAGE_NUMBERS", Icons.Outlined.FormatListNumbered, R.string.t_page_numbers to R.string.b2_d_numbers),
                Triple("WATERMARK", Icons.Outlined.BrandingWatermark, R.string.watermark to R.string.b2_d_watermark),
                Triple("SANITIZE", Icons.Outlined.CleaningServices, R.string.t_sanitize to R.string.b2_d_clean),
            )
            ops.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (key, icon, texts) -> Tile(icon, stringResource(texts.first), stringResource(texts.second), Modifier.weight(1f)) {
                        onClose(); App.go(Screen.Batch(uris, key))
                    } }
                }
            }
        }
    }
}

@Composable
private fun Tile(icon: ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val gold = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.heightIn(min = 112.dp).clip(shape).background(Color(0xFF121214)).border(1.dp, Color(0xFF5A4E28), shape)
        .clickable(onClick = onClick).padding(14.dp).testTag("process146_tile")) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(gold.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = gold)
        }
        Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
        Text(sub, color = c.text2, fontSize = 12.sp, maxLines = 2, lineHeight = 15.sp)
    }
}
