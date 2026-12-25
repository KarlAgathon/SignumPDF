package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Group
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** One open-source component: name (proper noun), what it does for the user, licence and where its full text lives. */
private class Lic(val name: String, val what: Int, val icon: ImageVector, val licence: String, val tint: Color, val assets: List<String>, val extra: String? = null)

private val APACHE = Color(0xFF7FB0FF); private val MIT = Color(0xFF4ADE80); private val GPL = Color(0xFFFF8A8E)
private val OFL = Color(0xFFB79CFF); private val TERMS = Color(0xFFE2C98F)

/**
 * 1.4.0 (owner 15.12.2026, mockup "SIGNUM Licence"): licences as a list — icon, bold name, a short darker line what it
 * does, a coloured licence chip; a tap opens the full text (GPL-3.0 / AGPL-3.0 require that it stays available).
 */
@Composable
internal fun LicencesList() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var open by remember { mutableStateOf<Lic?>(null) }
    val fonts = remember { io.github.karlagathon.signumpdf.pdf.DocumentFonts.licenseAssets +
        (ctx.assets.list("licenses/hand").orEmpty().sorted().map { "licenses/hand/$it" }) }
    val items = remember {
        listOf(
            Lic("PdfBox-Android", R.string.lic_pdfbox, Icons.Outlined.PictureAsPdf, "Apache 2.0", APACHE, listOf("fonts/LICENSE-Apache-2.0.txt")),
            Lic("OpenCV 4.13", R.string.lic_opencv, Icons.Outlined.CropFree, "Apache 2.0", APACHE,
                listOf("OpenCV-LICENSE.txt") + ctx.assets.list("opencv-notices").orEmpty().sorted().map { "opencv-notices/$it" }),
            Lic("FairScan", R.string.lic_fairscan, Icons.Outlined.DocumentScanner, "GPL-3.0", GPL, listOf("licenses/models/FairScan-GPL-3.0.txt", "licenses/models/NOTICE.txt")),
            Lic("PageScan · YOLO", R.string.lic_pagescan, Icons.Outlined.CenterFocusStrong, "AGPL-3.0 · Apache 2.0", GPL,
                listOf("licenses/models/Ultralytics-AGPL-3.0.txt", "licenses/models/PageScan-Apache-2.0.txt", "licenses/models/NOTICE.txt")),
            Lic("DocAligner · ONNX Runtime", R.string.lic_docaligner, Icons.Outlined.ViewQuilt, "Apache 2.0 · MIT", APACHE, listOf("licenses/models/NOTICE.txt", "fonts/LICENSE-Apache-2.0.txt")),
            Lic("DocCornerNet LEAN · scanic", R.string.lic_lean146, Icons.Outlined.ViewQuilt, "MIT", MIT, listOf("licenses/models/NOTICE.txt")),
            Lic("ZXing 3.5", R.string.d159_lic_qr, Icons.Outlined.QrCode2, "Apache 2.0", APACHE, listOf("fonts/LICENSE-Apache-2.0.txt")),
            Lic("Tesseract OCR", R.string.lic_tesseract, Icons.Outlined.TextFields, "Apache 2.0", APACHE,
                ctx.assets.list("licenses/ocr").orEmpty().sorted().map { "licenses/ocr/$it" }),
            Lic("Google ML Kit", R.string.lic_mlkit, Icons.Outlined.AutoAwesome, "Google ToS", TERMS, emptyList(), extra = "ML Kit Text Recognition, Translation, GenAI Summarization – Google ML Kit Terms of Service (developers.google.com/ml-kit/terms)."),
            Lic("Bouncy Castle", R.string.lic_bouncy, Icons.Outlined.VerifiedUser, "MIT", MIT, emptyList(), extra = "Bouncy Castle 1.80 – MIT licence (bouncycastle.org/licence.html)."),
            Lic("AndroidX · Jetpack Compose · Kotlin", R.string.lic_androidx, Icons.Outlined.Code, "Apache 2.0", APACHE, listOf("fonts/LICENSE-Apache-2.0.txt")),
            Lic("Fonts", R.string.lic_fonts, Icons.Outlined.FontDownload, "OFL · Apache 2.0", OFL, fonts),
            Lic("ICC colour profiles", R.string.lic_icc, Icons.Outlined.Palette, "GPL-2+ · free", GPL, listOf("licenses/icc-profiles-free.txt")),
            Lic("UVDoc", R.string.d174_flat_lic, Icons.Outlined.ViewQuilt, "MIT", MIT, listOf("licenses/models/UVDoc-MIT.txt")),
        )
    }
    V2Label(stringResource(R.string.licenses))
    V2Group {
        items.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = c.separator)
            Row(Modifier.fillMaxWidth().clickable { open = l }.padding(vertical = 11.dp).testTag("lic_$i"), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(l.tint.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
                    Icon(l.icon, null, tint = l.tint, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(l.name, color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(stringResource(l.what), color = c.muted, fontSize = 12.5.sp)
                }
                Text(l.licence, color = l.tint, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(l.tint.copy(alpha = .14f)).padding(horizontal = 7.dp, vertical = 3.dp))
            }
        }
    }
    open?.let { l ->
        SignumDialog(l.name, { open = null }, dismissLabel = stringResource(R.string.close), icon = Icons.Outlined.Info) {
            Text(stringResource(l.what) + " · " + l.licence, color = V2.Gold, fontWeight = FontWeight.SemiBold)
            l.extra?.let { Text(it, color = c.text2, modifier = Modifier.padding(top = 8.dp)) }
            l.assets.forEach { path ->
                val text = remember(path) { runCatching { ctx.assets.open(path).bufferedReader().use { it.readText() } }.getOrNull() }
                if (text != null) {
                    Text(path.substringAfterLast('/'), color = c.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                    Text(text, color = c.text2, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp)
                }
            }
        }
    }
}

/** 1.4.0: version, package and signature folded into one small card at the bottom of About. */
@Composable
internal fun TechCard(version: String, pkg: String, signed: String) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(12.dp).testTag("about_tech")) {
        Text(stringResource(R.string.about_technical), color = c.text2, style = MaterialTheme.typography.labelLarge)
        Text("$version · $pkg", color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Text(signed, color = c.muted, fontSize = 12.sp)
    }
}
