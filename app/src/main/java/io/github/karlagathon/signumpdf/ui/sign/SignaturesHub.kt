package io.github.karlagathon.signumpdf.ui.sign

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.sign.CertStore
import io.github.karlagathon.signumpdf.sign.SavedSignature
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.workspace.Stamps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Gold = Color(0xFFC7AA72)
private val Paper = Color(0xFFFAF8F3)

/** Redesign 1.4.5 (sketches "Potpisi 1–3"): Signatures · Stamps · Certificates as one segmented control. */
@Composable
internal fun HubTabs(tab: Int, onTab: (Int) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).padding(5.dp)) {
        listOf(R.string.sig_tab_signatures, R.string.sig_tab_stamps, R.string.sig_tab_certs).forEachIndexed { i, l ->
            val on = tab == i
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(18.dp))
                .background(if (on) Color.White else Color.Transparent)
                .clickable(role = Role.Tab) { onTab(i) }.semantics { selected = on }.testTag("sig_tab_$i"),
                contentAlignment = Alignment.Center) {
                Text(stringResource(l), color = if (on) Color(0xFF111111) else c.text2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HubCard(content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).goldTopLine().padding(16.dp)) { content() }
}

private fun initialsOf(name: String) = Stamps.initials(name).ifEmpty { name.take(1).uppercase() }.take(2)

/**
 * Signatures tab: people (Me, Wife, Son …) as chips with counts, "New signature for: X" with five sources, the
 * person's signatures as a grid (default badge, ⋮ menu) and "Protect signatures".
 */
@Composable
internal fun SignaturesTab(
    pickMode: Boolean,
    onPicked: (SavedSignature) -> Unit,
    onCreate: (SigSource) -> Unit,
    onImport: () -> Unit,
    onEdit: (SavedSignature) -> Unit,
    onDuplicate: (SavedSignature) -> Unit,
    onRename: (SavedSignature) -> Unit,
    onDelete: (SavedSignature) -> Unit,
) {
    val c = LocalSignum.current
    var people by remember { mutableStateOf(Prefs.signaturePeople) }
    val owners = (listOf("") + people + SignatureVault.items.map { it.owner }.filter { it.isNotEmpty() }).distinct()
    val owner = SignatureVault.owner.takeIf { it in owners } ?: ""
    var addPerson by remember { mutableStateOf(false) }
    val me = stringResource(R.string.sig_me)
    fun label(o: String) = o.ifEmpty { me }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        owners.forEach { o ->
            val on = o == owner
            val count = SignatureVault.items.count { it.owner == o }
            Row(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Color.White else c.surface)
                .clickable(role = Role.Tab) { SignatureVault.owner = o }.semantics { selected = on }
                .testTag("sig_person_${owners.indexOf(o)}").padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(if (o.isEmpty()) Gold else c.surface2), contentAlignment = Alignment.Center) {
                    Text(initialsOf(if (o.isEmpty()) Prefs.profileName.ifBlank { me } else o), color = if (o.isEmpty()) Color(0xFF1A1408) else c.text,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Text("  ${label(o)} · $count", color = if (on) Color(0xFF111111) else c.text, fontSize = 16.sp, maxLines = 1)
            }
        }
        Box(Modifier.size(48.dp).clip(CircleShape).background(c.surface).clickable(role = Role.Button) { addPerson = true }
            .testTag("sig_person_add"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, stringResource(R.string.sig_add_person), tint = Gold)
        }
    }

    HubCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Add, null, tint = Gold)
            }
            Text(stringResource(R.string.sig_new_for, label(owner)), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 14.dp), maxLines = 2)
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data class Src(val icon: ImageVector, val label: Int, val a: Color, val b: Color, val tag: String, val go: () -> Unit)
            listOf(
                Src(Icons.Outlined.Draw, R.string.sig_src_draw, Color(0xFFC9A464), Color(0xFF8E6E33), "sig_new_draw") { onCreate(SigSource.DRAW) },
                Src(Icons.Outlined.Keyboard, R.string.sig_src_type, Color(0xFF3B82F6), Color(0xFF1E40AF), "sig_new_type") { onCreate(SigSource.TYPE) },
                Src(Icons.Outlined.Image, R.string.sig_src_import, Color(0xFFA855F7), Color(0xFF6D28D9), "sig_new_import") { onImport() },
                Src(Icons.Outlined.DocumentScanner, R.string.sig_src_scan, Color(0xFF22C55E), Color(0xFF15803D), "sig_new_scan") { onCreate(SigSource.SCAN) },
                Src(Icons.Outlined.Description, R.string.sig_src_extract, Color(0xFFF97316), Color(0xFFB91C1C), "sig_new_extract") { onCreate(SigSource.EXTRACT) },
            ).forEach { s ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = s.go).testTag(s.tag),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(s.a, s.b))), contentAlignment = Alignment.Center) {
                        Icon(s.icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Text(stringResource(s.label), color = c.text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }

    val mine = SignatureVault.items.filter { it.owner == owner }.sortedByDescending { it.isDefault }
    val cells: List<SavedSignature?> = mine + listOf(null)
    cells.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { sig ->
                Box(Modifier.weight(1f)) {
                    if (sig == null) {
                        Column(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(22.dp))
                            .border(1.5.dp, c.separator, RoundedCornerShape(22.dp))
                            .clickable(role = Role.Button) { onCreate(SigSource.DRAW) }.testTag("sig_add_tile"),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(Icons.Outlined.Add, null, tint = Gold, modifier = Modifier.size(34.dp))
                            Text(stringResource(R.string.sig_add), color = c.text2, fontSize = 16.sp)
                        }
                    } else SignatureCell(sig, pickMode, onPicked, onEdit, onDuplicate, onRename, onDelete)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }

    if (!pickMode) HubCard {
        var lock by remember { mutableStateOf(Prefs.signatureLock) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.Switch) { lock = !lock; Prefs.setSignatureLock(lock) }.testTag("sig_protect")) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Fingerprint, null, tint = c.text)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(stringResource(R.string.sig_protect), color = c.text, fontSize = 17.sp)
                Text(stringResource(R.string.sig_protect_sub), color = c.text2, fontSize = 13.sp)
            }
            Switch(lock, { lock = it; Prefs.setSignatureLock(it) }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Gold))
        }
    }

    if (addPerson) {
        var n by remember { mutableStateOf("") }
        SignumDialog(stringResource(R.string.sig_add_person), { addPerson = false }, stringResource(R.string.ok), {
            val name = n.trim()
            if (name.isNotEmpty()) { people = (people + name).distinct(); Prefs.signaturePeople = people; SignatureVault.owner = name }
            addPerson = false
        }, confirmEnabled = n.isNotBlank()) { STextField(n, { n = it }, stringResource(R.string.sig_person_name)) }
    }
}

@Composable
private fun SignatureCell(sig: SavedSignature, pickMode: Boolean, onPicked: (SavedSignature) -> Unit, onEdit: (SavedSignature) -> Unit,
                          onDuplicate: (SavedSignature) -> Unit, onRename: (SavedSignature) -> Unit, onDelete: (SavedSignature) -> Unit) {
    val c = LocalSignum.current
    var bmp by remember(sig.id) { mutableStateOf<Bitmap?>(null) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(sig.id, sig.w, sig.h) { bmp = withContext(Dispatchers.IO) { SignatureVault.loadBitmap(sig.id) } }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface)
        .border(if (sig.isDefault) 1.5.dp else 1.dp, if (sig.isDefault) Gold else c.cardOutline, RoundedCornerShape(22.dp))
        .clickable { if (pickMode) onPicked(sig) else menu = true }.testTag("sig_cell").padding(10.dp)) {
        Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(16.dp)).background(Paper)) {
            bmp?.let { Image(it.asImageBitmap(), sig.name, Modifier.fillMaxSize().padding(10.dp), contentScale = ContentScale.Fit) }
            if (sig.isDefault) Box(Modifier.padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Gold).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text(stringResource(R.string.default_label).uppercase(), color = Color(0xFF1A1408), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(sig.name, color = c.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.MoreVert, stringResource(R.string.more), tint = c.text2)
                }
                SMenu(menu, { menu = false }, listOfNotNull(
                    if (pickMode) MenuEntry(App.str(R.string.use)) { onPicked(sig) } else null,
                    MenuEntry(App.str(R.string.sig_edit)) { onEdit(sig) },
                    MenuEntry(App.str(R.string.duplicate)) { onDuplicate(sig) },
                    MenuEntry(App.str(R.string.rename)) { onRename(sig) },
                    MenuEntry(App.str(R.string.set_default)) { SignatureVault.setDefault(sig.id) },
                    MenuEntry(App.str(R.string.delete)) { onDelete(sig) },
                ))
            }
        }
    }
}

/** Stamps tab: ready stamps (incl. ORIGINAL and COPY) as previews, initials, own stamps and "date on stamps". */
@Composable
internal fun StampsTab() {
    val c = LocalSignum.current
    var saved by remember { mutableStateOf(Stamps.saved()) }
    var editing by remember { mutableStateOf<Stamps.Spec?>(null) }
    var editIndex by remember { mutableStateOf(-1) }
    val presets = Stamps.PRESET_IDS.map { Stamps.Spec(stringResource(it), Stamps.presetColor(it)) }
    val ini = Stamps.initials(Prefs.profileName)
    val tiles: List<Pair<Stamps.Spec?, String?>> =
        presets.map { it to null } +
            (if (ini.isNotEmpty()) listOf(Stamps.Spec(ini, Stamps.COLORS[1]) to App.str(R.string.stamp_initials)) else emptyList()) +
            saved.map { it to null } + listOf(null to null)
    tiles.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (spec, caption) ->
                Box(Modifier.weight(1f)) {
                    if (spec == null) Column(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(22.dp))
                        .border(1.5.dp, c.separator, RoundedCornerShape(22.dp))
                        .clickable(role = Role.Button) { editIndex = -1; editing = Stamps.Spec("", Stamps.COLORS[1]) }.testTag("stamp_own"),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Outlined.Add, null, tint = Gold, modifier = Modifier.size(34.dp))
                        Text(stringResource(R.string.stamp_own), color = c.text2, fontSize = 15.sp)
                    } else {
                        val savedAt = saved.indexOf(spec)
                        StampTile(spec, caption) { if (savedAt >= 0) { editIndex = savedAt; editing = spec } }
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    HubCard {
        var withDate by remember { mutableStateOf(Prefs.stampDate) }
        val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date())
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.Switch) { withDate = !withDate; Prefs.stampDate = withDate }.testTag("stamp_date_default")) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.CalendarMonth, null, tint = c.text)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(stringResource(R.string.stamp_add_date), color = c.text, fontSize = 17.sp)
                Text(stringResource(R.string.stamp_add_date_sub, date), color = c.text2, fontSize = 13.sp)
            }
            Switch(withDate, { withDate = it; Prefs.stampDate = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Gold))
        }
    }
    editing?.let { start ->
        var text by remember(start) { mutableStateOf(start.text) }
        var color by remember(start) { mutableStateOf(start.color) }
        var round by remember(start) { mutableStateOf(start.round) }
        var middle by remember(start) { mutableStateOf(start.middle) }
        val spec = Stamps.Spec(text.ifBlank { " " }, color, round, middle)
        val preview = remember(text, color, round, middle) { runCatching { Stamps.bitmap(spec).asImageBitmap() }.getOrNull() }
        SignumDialog(stringResource(R.string.stamp_own), { editing = null }, stringResource(R.string.save), {
            val next = Stamps.Spec(text.trim(), color, round, middle.trim())
            saved = if (editIndex >= 0) saved.toMutableList().also { it[editIndex] = next } else saved + next
            Stamps.save(saved); editing = null
        }, confirmEnabled = text.isNotBlank(),
            extraLabel = if (editIndex >= 0) stringResource(R.string.delete) else null,
            onExtra = { saved = saved.filterIndexed { i, _ -> i != editIndex }; Stamps.save(saved); editing = null }) {
            Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(14.dp)).background(Paper).padding(10.dp), contentAlignment = Alignment.Center) {
                preview?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            }
            STextField(text, { text = it }, stringResource(R.string.stamp_text), singleLine = false)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SButton(stringResource(R.string.stamp_shape_rect), { round = false }, Modifier.weight(1f), selected = !round)
                SButton(stringResource(R.string.stamp_shape_round), { round = true }, Modifier.weight(1f), selected = round)
            }
            if (round) STextField(middle, { middle = it }, stringResource(R.string.stamp_center_text))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Stamps.COLORS.forEach { col ->
                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (col == color) Gold else Color.Transparent).padding(3.dp)
                        .clip(CircleShape).background(Color(col)).clickable { color = col })
                }
            }
        }
    }
}

@Composable
private fun StampTile(spec: Stamps.Spec, caption: String?, onClick: () -> Unit) {
    val c = LocalSignum.current
    val img = remember(spec) { runCatching { Stamps.bitmap(spec).asImageBitmap() }.getOrNull() }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).clickable(onClick = onClick).testTag("stamp_tile").padding(10.dp)) {
        Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(16.dp)).background(Paper).padding(12.dp), contentAlignment = Alignment.Center) {
            img?.let { Image(it, spec.text, Modifier.fillMaxSize().rotate(if (spec.round) 0f else -4f), contentScale = ContentScale.Fit) }
        }
        if (caption != null) Text(caption, color = c.text, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Certificates tab: the user's certificates with validity, and the way to import or create one. */
@Composable
internal fun CertsTab() {
    val c = LocalSignum.current
    if (CertStore.items.isEmpty()) Text(stringResource(R.string.cert_none), color = c.text2, modifier = Modifier.padding(vertical = 12.dp))
    CertStore.items.forEach { cert ->
        HubCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF2FA866).copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.VerifiedUser, null, tint = Color(0xFF5FD08F))
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(cert.name, color = c.text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((if (cert.selfMade) stringResource(R.string.cert_self) + " · " else "") +
                        stringResource(R.string.cert_valid_to, java.text.DateFormat.getDateInstance().format(java.util.Date(cert.validTo))),
                        color = c.text2, fontSize = 13.sp)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    SButton(stringResource(R.string.certs_manage), { App.go(Screen.ProfileSection(R.string.certs)) },
        Modifier.fillMaxWidth().testTag("certs_manage"), icon = Icons.Outlined.Add, primary = true)
    Spacer(Modifier.width(1.dp))
}
