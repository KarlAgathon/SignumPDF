package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.roundToInt

/** changes whenever another size or margin is chosen */
internal val PaperRev162 = mutableIntStateOf(0)

/** 1.6.2 (owner's video 24.12.2026: a size was chosen and nothing changed on the screen): the scan on the paper of the PDF, placed by the same numbers as in the file */
@Composable
internal fun Paper162(scan: Bitmap, layout: PdfTools.PageLayout) {
    if (scan.isRecycled) return
    Canvas(Modifier.fillMaxSize().padding(8.dp).testTag("paper162")) {
        val box = PdfTools.pageBox(layout, scan.width, scan.height); val at = PdfTools.imageBox(layout, scan.width, scan.height)
        // A5 beside A4 looks smaller, as it is; only a sheet larger than A4 fills the room by itself
        val whole = maxOf(maxOf(box.width, box.height), 842f); val k = minOf(size.width / box.width, size.height / box.height, maxOf(size.width, size.height) / whole)
        val w = box.width * k; val h = box.height * k; val x = (size.width - w) / 2; val y = (size.height - h) / 2
        drawRect(Color.White, Offset(x, y), Size(w, h))
        drawImage(scan.asImageBitmap(), dstOffset = IntOffset((x + at[0] * k).roundToInt(), (y + at[1] * k).roundToInt()), dstSize = IntSize((at[2] * k).roundToInt(), (at[3] * k).roundToInt()), filterQuality = FilterQuality.Medium)
        if (layout.paper != PdfTools.Paper.FIT) drawRect(Champagne.Line, Offset(x + at[0] * k, y + at[1] * k), Size(at[2] * k, at[3] * k), style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
        drawRect(Champagne.Soft, Offset(x, y), Size(w, h), style = Stroke(2.dp.toPx()))
    }
}
