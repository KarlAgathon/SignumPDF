package io.github.karlagathon.signumpdf.ui.scan

import android.net.Uri
import io.github.karlagathon.signumpdf.io.Place166
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.height
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.io.SaveHere160
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.CameraRow153
import io.github.karlagathon.signumpdf.ui.components.Round153
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.champagne

private val soft160: Color @Composable get() = LocalSignum.current.let { if (it.dark) Color(0xFF2C261A) else it.homeIcon.copy(alpha = .14f) }

/** a white sheet with a folded corner and a coloured band: everybody knows these colours. Own drawing, no signs of other makers. */
@Composable
internal fun FileIcon160(f: ScanSaveFormat, width: Dp = 42.dp) {
    val (name, colour) = when (f) { ScanSaveFormat.PDF -> "PDF" to Color(0xFFD92D27); ScanSaveFormat.JPG -> "JPG" to Color(0xFF2F8F5B); ScanSaveFormat.PNG -> "PNG" to Color(0xFF7A4FC4)
        ScanSaveFormat.DOCX -> "WORD" to Color(0xFF2B5FB8); ScanSaveFormat.PPTX -> "PPT" to Color(0xFFD0532B) }
    val scale = LocalDensity.current.fontScale
    Box(Modifier.width(width).aspectRatio(48f / 60f)) {
        Canvas(Modifier.fillMaxSize()) { sheet160(f, colour) }
        // the name on the band never grows with the letters of the phone: it belongs to the picture
        Box(Modifier.align(Alignment.BottomStart).offset(y = -(width * (6f / 48f))).size(width * (42f / 48f), width * (17f / 48f)), contentAlignment = Alignment.Center) {
            Text(name, color = Color.White, fontSize = (width.value * (if (name.length > 3) .225f else .265f) / scale).sp, lineHeight = (width.value * .3f / scale).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false) }
    }
}

private fun DrawScope.sheet160(f: ScanSaveFormat, colour: Color) {
    val k = size.width / 48f
    fun o(x: Float, y: Float) = Offset(x * k, y * k)
    fun bar(x: Float, y: Float, w: Float, c: Color, h: Float = 2.6f) = drawRoundRect(c, o(x, y), Size(w * k, h * k), CornerRadius(1.3f * k))
    fun path(c: Color, vararg p: Float) = drawPath(Path().apply { moveTo(p[0] * k, p[1] * k); for (i in 2 until p.size step 2) lineTo(p[i] * k, p[i + 1] * k); close() }, c)
    drawPath(Path().apply { moveTo(4 * k, 5 * k); quadraticTo(4 * k, 0f, 9 * k, 0f); lineTo(34 * k, 0f); lineTo(48 * k, 14 * k); lineTo(48 * k, 55 * k); quadraticTo(48 * k, 60 * k, 43 * k, 60 * k)
        lineTo(9 * k, 60 * k); quadraticTo(4 * k, 60 * k, 4 * k, 55 * k); close() }, Color.White)
    drawPath(Path().apply { moveTo(34 * k, 0f); lineTo(34 * k, 10 * k); quadraticTo(34 * k, 14 * k, 38 * k, 14 * k); lineTo(48 * k, 14 * k); close() }, Color(0xFFCFCAC0))
    val grey = Color(0xFFBDB8AE)
    when (f) {
        ScanSaveFormat.PDF -> { bar(10f, 13f, 16f, colour); bar(10f, 18f, 28f, grey); bar(10f, 23f, 24f, grey); bar(10f, 28f, 28f, grey) }
        ScanSaveFormat.JPG -> { drawCircle(Color(0xFFF2B233), 4 * k, o(17f, 17f)); path(colour, 9f, 32f, 18f, 22f, 24f, 28f, 30f, 20f, 39f, 32f) }
        // the squares stand for "see-through"
        ScanSaveFormat.PNG -> { for ((x, y) in listOf(10f to 13f, 17f to 20f, 10f to 27f, 24f to 27f)) drawRect(Color(0xFFCFD3D6), o(x, y), Size(7 * k, minOf(7f, 32f - y) * k)); path(colour, 14f, 32f, 23f, 21f, 33f, 32f) }
        ScanSaveFormat.DOCX -> { bar(10f, 13f, 16f, colour); bar(10f, 18f, 28f, colour); bar(10f, 23f, 24f, colour); bar(10f, 28f, 28f, colour) }
        ScanSaveFormat.PPTX -> { drawCircle(colour.copy(alpha = .2f), 9 * k, o(20f, 22.5f)); drawArc(colour, -90f, 90f, true, o(11f, 13.5f), Size(18 * k, 18 * k)); bar(32f, 22f, 7f, colour, 2.4f); bar(32f, 27f, 7f, colour, 2.4f) }
    }
    drawRoundRect(colour, o(0f, 37f), Size(42 * k, 17 * k), CornerRadius(4 * k))
}

/** everything the save screen shows and changes; the scanner keeps the values and does the writing */
internal class Saving160(val idle: Boolean, val pages: Int, val first: ScanPage?, val name: String, val fileName: String?, val onName: (String) -> Unit, val format: ScanSaveFormat, val onFormat: (ScanSaveFormat) -> Unit,
                         val small: Boolean, val onSmall: (Boolean) -> Unit, val estimate: Long?, val pwOn: Boolean, val onPwOn: (Boolean) -> Unit, val pw: String, val onPw: (String) -> Unit,
                         val canSave: Boolean, val onSave: () -> Unit, val onBack: () -> Unit,
                         /** 1.6.6: saved exactly as it stands; Save comes back only after a change */
                         val saved: Boolean, val onShare: () -> Unit, val tree: String, val onTree: (String) -> Unit,
                         /** 1.7.8: sorted into folders by [kind]; [once] = the place was chosen for this scan only */
                         val sorted: Boolean, val kind: String?, val once: Boolean, val way: io.github.karlagathon.signumpdf.io.SavePlace178.Way,
                         /** 1.6.7: "Add to a document" behind the small sign; null = not offered. [addSub] = the last document */
                         val onAdd: (() -> Unit)?, val addSub: String?)

/**
 * 1.6.6 (owner 25.12.2026, mockup "SIGNUM_K_Save_novo"): the page, its name, its place, Share and Save. Simple enough for
 * anybody. File type, size and password wait behind the small sign at the top.
 */
@Composable
internal fun SaveScreen160(s: Saving160) {
    val c = LocalSignum.current; val low = fit157().low; val ctx = LocalContext.current
    var options by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    BackHandler { if (options) options = false else if (editing) editing = false else s.onBack() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) runCatching {
            ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            s.onTree(tree.toString())
        }.onFailure { App.fail(it) }
    }
    val types: @Composable () -> Unit = {
        Head160(stringResource(R.string.d160_type))
        Row(Modifier.fillMaxWidth().testTag("scan_save_formats"), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ScanSaveFormat.entries.forEach { f -> val on = f == s.format; val label = stringResource(when (f) { ScanSaveFormat.JPG -> R.string.fmtt_jpg1; ScanSaveFormat.PNG -> R.string.fmtt_png1; else -> f.label }).let { if (f == ScanSaveFormat.JPG) "JPG" else if (f == ScanSaveFormat.PNG) "PNG" else if (f == ScanSaveFormat.PPTX) "PPT" else it }
                Box(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) soft160 else c.surface).border(if (on) 2.4.dp else 1.dp, if (on) c.homeIcon else c.cardOutline, RoundedCornerShape(16.dp))
                        .clickable(enabled = s.idle, role = Role.RadioButton) { s.onFormat(f) }.semantics { selected = on; contentDescription = label }.padding(vertical = 10.dp).testTag("scan_fmt_${f.ext}"), horizontalAlignment = Alignment.CenterHorizontally) {
                        FileIcon160(f)
                        AdaptiveLabel(label, if (on) c.homeIcon else c.text, Modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp, end = 2.dp), maxSp = 14f, minSp = 10f, lines = 1)
                    }
                    if (on) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-5).dp).size(22.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(15.dp)) }
                } }
        }
        if (s.format.image && s.pages > 1) Small160(stringResource(R.string.scan_save_images_note))
        if (s.format == ScanSaveFormat.DOCX || s.format == ScanSaveFormat.PPTX) Small160(stringResource(R.string.scan_save_office_note))
        Head160(stringResource(R.string.scan_save_size) + (s.estimate?.let { " · " + stringResource(R.string.scan_size_estimate, FileIO.human(it)) } ?: ""))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple(false, Icons.Outlined.Hd, R.string.scan_size_full), Triple(true, Icons.Outlined.Compress, R.string.scan_size_small)).forEach { (v, i, l) -> val on = s.small == v
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) soft160 else c.surface).border(if (on) 2.4.dp else 1.dp, if (on) c.homeIcon else c.cardOutline, RoundedCornerShape(16.dp))
                    .clickable(enabled = s.idle, role = Role.RadioButton) { s.onSmall(v) }.semantics { selected = on }.padding(vertical = 9.dp).testTag(if (v) "scan_size_small" else "scan_size_full"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(i, null, tint = c.homeIcon, modifier = Modifier.size(25.dp))
                    AdaptiveLabel(stringResource(l), if (on) c.homeIcon else c.text, Modifier.fillMaxWidth().padding(top = 3.dp, start = 4.dp, end = 4.dp), maxSp = 15f, minSp = 10f, lines = 1) } }
        }
    }
    val rest: @Composable () -> Unit = {
        if (s.format == ScanSaveFormat.PDF) {
            Line160s(Icons.Outlined.Lock, stringResource(R.string.password), stringResource(R.string.scan_save_pw_sub), "scan_save_pw", onClick = { if (s.idle) s.onPwOn(!s.pwOn) }) { Switch160(s.pwOn) }
            if (s.pwOn) STextField(s.pw, s.onPw, stringResource(R.string.password), password = true)
        }
        s.onAdd?.let { add -> Line160s(Icons.Outlined.NoteAdd, stringResource(R.string.n167_add), s.addSub ?: stringResource(R.string.d159_other_doc), "scan167_add", onClick = { if (s.idle) add() }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.homeIcon, modifier = Modifier.size(22.dp)) } }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date())
            listOf(R.string.scan_kind_doc, R.string.scan_kind_card, R.string.scan_kind_passport, R.string.scan_kind_book, R.string.scan_kind_whiteboard).forEach { l -> val label = stringResource(l)
                SaveChip(label, s.name.startsWith(label), s.idle) { s.onName("$label $date") } }
        }
    }
    val name: @Composable () -> Unit = {
        val focus = remember { FocusRequester() }
        var had by remember { mutableStateOf(false) }
        var field by remember { mutableStateOf(TextFieldValue(s.name)) }
        fun edit() { if (s.idle) { field = TextFieldValue(s.name, TextRange(0, s.name.length)); editing = true } }
        Row166(Icons.Outlined.Description, stringResource(R.string.n166_name), "scan160_name_card", ::edit, if (editing) Icons.Outlined.Close else Icons.Outlined.Edit,
            onEnd = { if (editing) { field = TextFieldValue(""); s.onName("") } else edit() }) {
            if (editing) {
                LaunchedEffect(Unit) { had = false; focus.requestFocus() }
                BasicTextField(if (field.text == s.name) field else TextFieldValue(s.name, TextRange(s.name.length)), { field = it; s.onName(it.text) },
                    Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { if (it.isFocused) had = true else if (had) editing = false }.testTag("scan160_name"),
                    singleLine = true, textStyle = TextStyle(color = c.text, fontSize = 17.sp), cursorBrush = SolidColor(c.homeIcon),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { editing = false }))
                Box(Modifier.fillMaxWidth().height(2.dp).background(c.homeIcon))
            } else Text(s.name, color = c.text, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("scan160_name"))
        }
    }
    val phone = stringResource(R.string.n166_phone); val card = stringResource(R.string.n166_card); val choose = stringResource(R.string.n166_choose)
    val places = io.github.karlagathon.signumpdf.io.SavePlace178
    val at = remember(s.tree, s.way) { if (s.way.folders != null) null else Place166.of(ctx, Uri.parse(s.tree)) }
    val place: @Composable () -> Unit = {
        val storage = when (at?.store) { Place166.Store.CARD -> card; Place166.Store.OTHER -> at.provider.orEmpty(); else -> phone }
        val folders = when { at != null -> (at.folders + places.below(at.folders, s.sorted, s.kind)).joinToString(" › ").ifEmpty { storage }; SaveHere160.possible(ctx) -> s.way.folders.orEmpty().joinToString(" › "); else -> choose }
        Row166(Icons.Outlined.Folder, stringResource(R.string.info_location), "scan160_folder", { if (s.idle) runCatching { pick.launch(io.github.karlagathon.signumpdf.io.SavePlace178.start(s.tree)) }.onFailure { App.fail(it) } }, Icons.AutoMirrored.Outlined.KeyboardArrowRight) {
            Text(folders, color = c.text, fontSize = 17.sp, lineHeight = 21.sp, modifier = Modifier.testTag("scan160_path"))
            if (storage.isNotEmpty() && storage != folders) Text(storage, color = c.text2, fontSize = 13.sp)
            if (s.way.lost) Text(stringResource(R.string.save178_lost), color = c.homeIcon, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.testTag("scan178_lost"))
            else if (s.once) Text(stringResource(R.string.save178_once), color = c.homeIcon, fontSize = 13.sp, modifier = Modifier.testTag("scan178_once"))
        }
    }
    val done: @Composable () -> Unit = {
        if (s.saved) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("scan166_saved"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Icon(Icons.Outlined.CheckCircle, null, tint = c.homeIcon, modifier = Modifier.size(22.dp))
            Text(stringResource(R.string.saved), color = c.homeIcon, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
    val buttons: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button166(Icons.Outlined.Share, stringResource(R.string.share), false, s.canSave, "scan166_share", s.onShare)
                if (!s.saved) Button166(Icons.Outlined.Save, stringResource(R.string.save), true, s.canSave, "scan_ready_save") { editing = false; s.onSave() }
                else Button166(Icons.Outlined.Check, stringResource(R.string.done), true, s.idle, "scan167_done", s.onBack)
            }
        }
    }
    val picture: @Composable (Modifier) -> Unit = { m -> Box(m, contentAlignment = Alignment.Center) {
        s.first?.let { pageThumb(it, 700) }?.let { b -> Image(b.asImageBitmap(), null, Modifier.fillMaxHeight().aspectRatio(b.width / b.height.coerceAtLeast(1).toFloat(), matchHeightConstraintsFirst = true).clip(RoundedCornerShape(8.dp)).background(Color.White).border(1.5.dp, c.homeIcon, RoundedCornerShape(8.dp)), contentScale = ContentScale.Fit) } } }
    val count = pluralStringResource(R.plurals.p159_pages, s.pages, s.pages)
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_save_sheet")) {
        SignumTopBar(stringResource(R.string.save), onBack = { if (options) options = false else s.onBack() }) {
            val label = stringResource(R.string.d160_more)
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { editing = false; options = !options }.semantics { contentDescription = label }.testTag("scan160_more"), contentAlignment = Alignment.Center) {
                Icon(if (options) Icons.Outlined.Check else Icons.Outlined.Tune, null, tint = c.homeIcon, modifier = Modifier.size(24.dp)) }
        }
        if (options) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 620.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) { Column { types() }; rest() }
        } else {
            // 1.6.7 (owner 25.12.2026, mockup "SIGNUM_K_Save"): the page, and below it (lying: beside it) one sheet with name,
            // place, Share and Save. While the name is typed only the name and the buttons stay, so nothing hides under the keyboard.
            val fields: @Composable () -> Unit = {
                done(); name()
                if (!editing) { Box(Modifier.fillMaxWidth().padding(start = 46.dp).height(1.dp).background(c.cardOutline)); place() }
            }
            if (low) Row(Modifier.weight(1f).fillMaxWidth()) {
                if (!editing) picture(Modifier.weight(.6f).fillMaxHeight().padding(14.dp))
                Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topStart = 24.dp)).background(c.surface).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { fields() }
                    Box(Modifier.padding(top = 6.dp)) { buttons() }
                }
            } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val most = maxHeight * .55f
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    picture(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp))
                    if (s.pages > 1 && !editing) Text(count, color = c.text2, fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(c.surface).padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Column(Modifier.heightIn(max = most).verticalScroll(rememberScrollState())) { fields() }
                        Box(Modifier.padding(top = 8.dp)) { buttons() }
                    }
                }
            }
        }
    }
}

/** a line of the save screen: gold sign, small name of the line, what stands in it, and what a touch does */
@Composable
private fun Row166(icon: ImageVector, title: String, tag: String, onClick: () -> Unit, end: ImageVector, onEnd: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) { Text(title, color = c.text2, fontSize = 13.sp); content() }
        Box(Modifier.size(40.dp).clip(CircleShape).then(if (onEnd != null) Modifier.clickable(role = Role.Button, onClick = onEnd) else Modifier), contentAlignment = Alignment.Center) {
            Icon(end, null, tint = c.text2, modifier = Modifier.size(22.dp)) }
    }
}

/** Share and Save are one size */
@Composable
private fun Button166(icon: ImageVector, label: String, gold: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(16.dp)
    Row(Modifier.width(148.dp).heightIn(min = 54.dp).clip(shape).then(if (gold) Modifier.champagne(enabled, c.muted.copy(alpha = .35f)) else Modifier.background(c.surface).border(1.dp, c.homeIcon, shape))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (gold) Champagne.Ink else c.homeIcon, modifier = Modifier.size(20.dp))
        Text(label, color = if (gold) Champagne.Ink else c.homeIcon, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable private fun Head160(t: String) = Text(t, color = LocalSignum.current.text2, fontSize = 15.sp, modifier = Modifier.padding(start = 2.dp, top = 10.dp, bottom = 7.dp).testTag("scan160_head"))
@Composable private fun Small160(t: String) = Text(t, color = LocalSignum.current.text2, fontSize = 14.sp, modifier = Modifier.padding(start = 2.dp, top = 6.dp))

/** the gold switch of the other settings, without the green of Android */
@Composable
internal fun Switch160(on: Boolean) = Box(Modifier.size(50.dp, 29.dp).clip(RoundedCornerShape(15.dp)).then(if (on) Modifier.champagne() else Modifier.border(2.dp, LocalSignum.current.muted, RoundedCornerShape(15.dp))).padding(4.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
    Box(Modifier.size(20.dp).clip(CircleShape).background(if (on) Champagne.Ink else LocalSignum.current.muted)) }

/** a line with picture, name and what is chosen */
@Composable
internal fun Line160s(icon: ImageVector, title: String, sub: String, tag: String, gold: Boolean = false, onClick: () -> Unit, end: @Composable () -> Unit) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(if (gold) 1.4.dp else 1.dp, if (gold) c.homeIcon.copy(alpha = .55f) else c.cardOutline, shape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Medium); Text(sub, color = c.text2, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        end()
    }
}

// ------------------------------------------------------------------------------------------------ after saving

/** what was just saved; [path] = the real place, null when Android does not tell it */
class Saved160(val uri: Uri, val name: String, val path: String?, val provider: String?, val size: Long, val pages: Int, val mime: String)

/** 1.6.0 (mockup "SIGNUM_Ideja_2d_Sacuvano"): the document, below it the exact place as a button of its own, then Send · Done (Home) · Open */
@Composable
fun SavedScreen160() {
    val s = App.saved160
    if (s == null) { LaunchedEffect(Unit) { App.home() }; return }
    val c = LocalSignum.current; val low = fit157().low; val ctx = LocalContext.current
    fun done() { App.fresh160 = s.uri.toString(); App.home() }
    BackHandler { done() }
    val format = ScanSaveFormat.entries.firstOrNull { it.mime == s.mime } ?: ScanSaveFormat.PDF
    var thumb by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(s) { if (format == ScanSaveFormat.PDF && s.path != null) thumb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { io.github.karlagathon.signumpdf.ui.home.DeviceFiles.thumb(s.path, 260) } }
    val tick: @Composable (Dp) -> Unit = { z -> Box(Modifier.size(z).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(z * .6f)) } }
    val document: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).padding(16.dp).testTag("saved160_doc"), verticalAlignment = Alignment.CenterVertically) {
            val b = thumb
            if (b != null) Image(b.asImageBitmap(), null, Modifier.width(58.dp).aspectRatio(.77f).clip(RoundedCornerShape(6.dp)).background(Color.White), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter) else FileIcon160(format, 56.dp)
            Column(Modifier.weight(1f).padding(start = 15.dp)) {
                Text(s.name, color = c.text, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOf(pluralStringResource(R.plurals.p159_pages, s.pages, s.pages), format.badge.removeSuffix("X"), FileIO.human(s.size)).filter { it.isNotEmpty() }.joinToString(" · "), color = c.text2, fontSize = 15.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
    val place: @Composable () -> Unit = {
        val folders = s.path?.let(SaveHere160::folders).orEmpty(); val known = s.path != null && java.io.File(s.path).isFile
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(soft160).border(1.8.dp, c.homeIcon, RoundedCornerShape(22.dp)).clickable(enabled = known, role = Role.Button) { s.path?.let { App.fresh160 = s.uri.toString(); App.home(); App.revealInFiles(it) } }
            .padding(13.dp).testTag("saved160_place"), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Folder, null, tint = Champagne.Ink, modifier = Modifier.size(29.dp)) }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(stringResource(R.string.info_location), color = c.homeIcon, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                // the end of a long way is what matters
                Text(when { folders.isNotEmpty() -> (if (folders.size > 3) "… › " else "") + folders.takeLast(3).joinToString(" › "); s.provider != null -> s.provider; else -> stringResource(R.string.d160_chosen) },
                    color = c.text, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp).testTag("saved160_path"))
            }
            if (known) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.homeIcon, modifier = Modifier.size(28.dp))
        }
    }
    val row: @Composable () -> Unit = {
        CameraRow153(Round153(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.d160_send), "saved160_send") { sendSaved160(ctx, s) },
            Round153(Icons.Outlined.Home, stringResource(R.string.done), "saved160_done") { done() },
            Round153(Icons.Outlined.Visibility, stringResource(R.string.open), "saved160_open") { App.home(); openSaved(s.uri, s.mime) }, mainSize = if (low) 76.dp else 90.dp, sideSize = if (low) 64.dp else 76.dp)
    }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).testTag("saved160")) {
        SignumTopBar(stringResource(R.string.saved), onBack = { done() })
        if (low) Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { document(); place() }
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { tick(64.dp) }; row() }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(vertical = 26.dp)) { tick(84.dp) }
                Column(Modifier.widthIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { document(); place() }
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.Center) { Box(Modifier.widthIn(max = 620.dp)) { row() } }
        }
    }
}

private fun sendSaved160(ctx: android.content.Context, s: Saved160) {
    if (s.uri.scheme == "file") runCatching { App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(java.io.File(s.uri.path!!)), s.mime)) }.onFailure { App.fail(it) } else shareSaved(s.uri, s.mime)
}

/** Pure (tested): "Scan.jpg", page 2 of 3 → "Scan-2.jpg"; one page keeps its name */
internal fun numbered160(name: String, n: Int, count: Int): String = if (count <= 1) name else name.substringBeforeLast('.') + "-${n + 1}." + name.substringAfterLast('.')

/** the first page is really written this way and measured; null when that did not work (then nothing is shown) */
internal suspend fun estimate160(ctx: android.content.Context, page: ScanPage, layout: io.github.karlagathon.signumpdf.pdf.PdfTools.PageLayout, f: ScanSaveFormat, small: Boolean, pages: Int): Long? =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val probe = java.io.File.createTempFile("size_", "." + f.ext, ctx.cacheDir)
            try { writeScanAs(listOf(page), layout, f, probe, ctx.cacheDir, small, null); probe.length() * pages } finally { probe.delete() }
        }.getOrNull()
    }

/** after a real, checked save: Recents and Files learn about it. An empty file is an error. */
internal suspend fun record166(ctx: android.content.Context, uri: Uri, f: ScanSaveFormat, fallback: String) {
    val (name, size, place) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val m = runCatching { if (uri.scheme == "file") java.io.File(uri.path!!).let { it.name to it.length() } else FileIO.meta(ctx, uri).let { it.name to it.size } }.getOrDefault("" to -1L)
        Triple(m.first.ifEmpty { fallback }, m.second, runCatching { io.github.karlagathon.signumpdf.io.DocLocations.of(ctx, uri, "") }.getOrNull() to runCatching { FileIO.realPath(ctx, uri) }.getOrNull())
    }
    if (size == 0L) throw java.io.IOException("saved file is empty")
    val path = place.second ?: place.first?.file
    if (f == ScanSaveFormat.PDF) runCatching { Prefs.addRecent(io.github.karlagathon.signumpdf.data.RecentDoc(uri.toString(), name, size.coerceAtLeast(0), f.mime, System.currentTimeMillis(), path)) }
    if (path != null) io.github.karlagathon.signumpdf.ui.home.DeviceFiles.rescan(ctx, path)
}

/** the document that was just saved: gold for a moment and rolled into sight, so nobody has to look for it */
@Composable
internal fun Fresh160(uri: String, row: @Composable () -> Unit) {
    if (App.fresh160 != uri) { row(); return }
    val see = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(uri) { kotlinx.coroutines.delay(300); runCatching { see.bringIntoView() }; kotlinx.coroutines.delay(4000); App.fresh160 = null }
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.bringIntoViewRequester(see).clip(shape).background(soft160).border(1.8.dp, LocalSignum.current.homeIcon, shape).testTag("home_fresh160")) { row() }
}
