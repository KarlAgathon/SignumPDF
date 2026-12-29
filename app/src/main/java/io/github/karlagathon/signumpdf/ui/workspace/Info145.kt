package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.App
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** 1.5.2: champagne on dark, its deep variant on the light theme (readable text) */
private val GoldI: Color @androidx.compose.runtime.Composable get() = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
private val GoldLI = Color(0xFFE2C98F)

@Composable
internal fun Info145(s: DocumentSession, ctx: Context, onClose: () -> Unit, onShare: () -> Unit) {
    val c = LocalSignum.current
    val inf = s.info
    val notSet = stringResource(R.string.i145_not_set)
    val unknown = stringResource(R.string.i145_unknown)
    val dateFormat = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
    SignumDialog(stringResource(R.string.doc_info), onClose, dismissLabel = stringResource(R.string.close)) {
        Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
            // hero
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface2).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp, 72.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF4F4F0)), contentAlignment = Alignment.BottomStart) {
                    Text("PDF", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(5.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFD9443C)).padding(horizontal = 4.dp, vertical = 1.dp))
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(s.name, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 3)
                    val chips = listOfNotNull(androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, s.geoms.size, s.geoms.size), FileIO.human(s.current.rev.length()),
                        inf?.version?.let { "PDF $it" })
                    LazyRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(chips) { t ->
                            Text(t, color = c.text, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF34343C))
                                .padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    if (inf?.pageWidthPt != null && inf.pageHeightPt != null) Text(SIZE_MM.format(inf.pageWidthPt * 25.4f / 72f, inf.pageHeightPt * 25.4f / 72f),
                        color = c.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            @Composable fun group(title: Int, rows: List<Pair<Int, String?>>, missing: String) {
                Text(stringResource(title).uppercase(), color = GoldI, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    rows.forEach { (label, value) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text(stringResource(label), color = c.text2, fontSize = 14.sp, modifier = Modifier.weight(0.42f))
                            Text(value ?: missing, color = if (value == null) c.text2 else c.text, fontSize = 14.sp, modifier = Modifier.weight(0.58f))
                        }
                    }
                }
            }
            if (inf != null) {
                group(R.string.i145_basic, listOfNotNull(R.string.info_title to inf.title, R.string.info_author to inf.author,
                    R.string.info_subject to inf.subject, inf.keywords?.let { R.string.info_keywords to it }), notSet)
                // the program is shown once; the PDF producer only when it differs
                group(R.string.i145_origin, listOfNotNull(R.string.info_creator to inf.creator,
                    inf.producer?.takeIf { it != inf.creator }?.let { R.string.info_producer to it },
                    R.string.info_created to inf.created?.let { dateFormat.format(java.util.Date(it)) },
                    R.string.info_modified to inf.modified?.let { dateFormat.format(java.util.Date(it)) }), unknown)
                Text(stringResource(R.string.i145_security).uppercase(), color = GoldI, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val protectedDoc = inf.encrypted || s.password != null
                    @Composable fun tile(icon: ImageVector, label: Int, value: String, good: Boolean, m: Modifier) {
                        Column(m.clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(10.dp)) {
                            Icon(icon, null, tint = GoldLI, modifier = Modifier.size(24.dp))
                            Text(stringResource(label), color = c.text2, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                            Text(value, color = if (good) Color(0xFF4CC878) else c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    tile(if (protectedDoc) Icons.Outlined.Lock else Icons.Outlined.LockOpen, R.string.info_security,
                        stringResource(if (protectedDoc) R.string.info_security_protected else R.string.info_security_none), !protectedDoc, Modifier.weight(1f))
                    tile(Icons.Outlined.EditNote, R.string.info_fields, inf.fieldCount.toString(), false, Modifier.weight(1f))
                    tile(Icons.Outlined.Verified, R.string.info_signatures, inf.signatureCount.toString(), false, Modifier.weight(1f))
                }
                if (inf.hasXfa) Text(stringResource(R.string.xfa_warning), color = c.error, modifier = Modifier.padding(top = 6.dp))
                if (inf.hasSignatures) Text(stringResource(R.string.info_signed), color = c.error)
                if (!inf.canModify) Text(stringResource(R.string.info_restricted), color = c.error)
            }
            // location as far as Android reveals it — nothing invented
            val loc = remember(s.sourceUri) { io.github.karlagathon.signumpdf.io.DocLocations.of(ctx, s.sourceUri, ctx.getString(R.string.info_internal_storage)) }
            Text(stringResource(R.string.info_location).uppercase(), color = GoldI, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Folder, null, tint = GoldLI)
                Text(when {
                    s.openedFromCopy -> stringResource(R.string.info_location_copy)
                    loc.path != null -> loc.path
                    loc.provider != null -> stringResource(R.string.info_location_provider, loc.provider)
                    else -> unknown
                }, color = c.text, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable fun act(icon: ImageVector, label: Int, tag: String, enabled: Boolean, run: () -> Unit) {
                    Column(Modifier.weight(1f).heightIn(min = 76.dp).clip(RoundedCornerShape(16.dp)).background(c.surface2)
                        .clickable(enabled = enabled, role = Role.Button, onClick = run).padding(8.dp).testTag(tag),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(icon, null, tint = if (enabled) GoldLI else c.muted)
                        Text(stringResource(label), color = if (enabled) c.text else c.muted, fontSize = 12.sp, maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                act(Icons.Outlined.ContentCopy, R.string.i145_copy_name, "info_copy_name", true) {
                    ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("name", s.name))
                    App.toast(App.str(R.string.copied))
                }
                // 1.4.6 item 3: SIGNUM's own Files opens that folder with the file highlighted
                act(Icons.Outlined.Folder, R.string.info_open_location, "info_open_location", loc.file != null || loc.parent != null) {
                    val f = loc.file
                    if (f != null && java.io.File(f).isFile) { onClose(); App.revealInFiles(f) }
                    else loc.parent?.let { if (!io.github.karlagathon.signumpdf.io.DocLocations.openFolder(ctx, it)) App.toast(App.str(R.string.info_open_location_unavailable)) }
                }
                act(Icons.Outlined.Share, R.string.share, "info_share", true, onShare)
            }
            if (loc.parent != null) Text(stringResource(R.string.i146_open_system_files), color = GoldLI, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
                    .clickable { loc.parent?.let { if (!io.github.karlagathon.signumpdf.io.DocLocations.openFolder(ctx, it)) App.toast(App.str(R.string.info_open_location_unavailable)) } }
                    .padding(10.dp).testTag("info_open_system_files"), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (loc.file == null && loc.parent == null && !s.openedFromCopy) Text(stringResource(R.string.i146_no_location, loc.provider ?: unknown),
                color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            if (s.password != null) Text(stringResource(R.string.info_was_protected), color = c.text2, modifier = Modifier.padding(top = 6.dp))
            if (inf?.hasForm == true) Text(stringResource(R.string.info_form), color = c.text2)
            if (!s.sourceWritable) Text(stringResource(R.string.info_read_only), color = c.text2, fontSize = 13.sp)
        }
    }
}
private const val SIZE_MM = "%.0f × %.0f mm"
