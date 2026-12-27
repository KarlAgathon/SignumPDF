package io.github.karlagathon.signumpdf.ui.home

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.RecentDoc
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.DocRow
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Pure (tested): letters without their marks and small, so "potpis", "Čitaj" and "citaj" find the same thing; every word of the question has to be there */
internal object Find180 {
    private val marks = Regex("\\p{M}+")
    fun fold(s: String): String = marks.replace(java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD), "").lowercase(Locale.ROOT).replace('đ', 'd').replace("ß", "ss").replace('ı', 'i')
    fun hit(text: String, question: String): Boolean { val q = fold(question).split(' ', '_', '-').filter { it.isNotEmpty() }; if (q.isEmpty()) return false; val t = fold(text); return q.all { it in t } }
    /** what begins with the question stands first, then what has it in its name, then the rest */
    fun rank(name: String, question: String): Int { val n = fold(name); val q = fold(question).trim(); return if (n.startsWith(q)) 0 else if (n.split(' ', '_', '-', '.', '(').any { it.startsWith(q) }) 1 else if (q in n) 2 else 3 }
}

private val groups180 = mapOf(1 to R.string.cat_create_edit, 3 to R.string.cat_pages_organise, 4 to R.string.t_convert, 5 to R.string.cat_read_translate, 6 to R.string.g_security, 7 to R.string.cat_advanced)

/** the name, what it does and its group, in the language of the app and in English (many know the English word) */
internal fun found180(tools: List<ToolEntry>, question: String): List<ToolEntry> {
    val en = App.appCtx.createConfigurationContext(Configuration(App.appCtx.resources.configuration).apply { setLocale(Locale.ENGLISH) })
    fun text(id: Int) = App.str(id) + " " + en.getString(id)
    return tools.filter { e -> Find180.hit(text(e.title) + " " + text(e.sub) + " " + (groups180[e.cat]?.let { text(it) } ?: ""), question) }
        .sortedBy { e -> minOf(Find180.rank(App.str(e.title), question), Find180.rank(en.getString(e.title), question)) }
}

/** 1.8.0 (owner 27.12.2026): one question finds every tool and every PDF on the phone, at once and in one list */
@Composable
internal fun Results180(question: String, open: (RecentDoc) -> Unit, menu: @Composable (RecentDoc) -> List<MenuEntry>) {
    val c = LocalSignum.current; val ctx = LocalContext.current
    val tools = tools180(); val found = remember(question, tools.size) { found180(tools, question) }
    var allowed by remember { mutableStateOf(FileIO.allFiles()) }; var turn by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { allowed = FileIO.allFiles(); turn++; onPauseOrDispose { } }
    var files by remember { mutableStateOf<List<DevFile>?>(null) }
    LaunchedEffect(allowed, turn) { files = withContext(Dispatchers.IO) { DeviceFiles.pdfs(ctx) } }
    val recents = Prefs.recents
    val docs = remember(question, files, recents) {
        val own = recents.filter { Find180.hit(it.name, question) }; val paths = own.mapNotNull { it.path }.toSet()
        own + files.orEmpty().filter { it.path !in paths && Find180.hit(it.name, question) }.sortedWith(compareBy<DevFile> { Find180.rank(it.name, question) }.thenByDescending { it.modified })
            .map { RecentDoc(Uri.fromFile(java.io.File(it.path)).toString(), it.name, it.size, "application/pdf", it.modified, it.path, true) }
    }
    Column(Modifier.fillMaxWidth().testTag("home_results180")) {
        if (found.isNotEmpty()) Head180(stringResource(R.string.nav_tools), found.size)
        found.forEach { e -> val two = toolColours(e)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = e.run).heightIn(min = 62.dp).testTag("home_tool_${e.title}").padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(two.first, two.second))), contentAlignment = Alignment.Center) { Icon(e.icon, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                    Text(stringResource(e.title), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(e.sub), color = c.text2, fontSize = 13.5.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.homeIcon, modifier = Modifier.size(24.dp)) }
        }
        if (docs.isNotEmpty()) Head180("PDF · " + stringResource(R.string.files_device), docs.size)
        docs.take(SHOWN).forEach { r ->
            val folder = r.path?.let { java.io.File(it).parentFile?.name }.orEmpty()
            DocRow(r.name, listOf(folder, DateFormat.getDateInstance(DateFormat.SHORT).format(Date(r.lastOpened)), FileIO.human(r.size)).filter { it.isNotEmpty() }.joinToString(" · "), onClick = { open(r) },
                menu = menu(r), starred = Prefs.isFavoriteDoc(r), onStar = { Prefs.setFavoriteDoc(r, !Prefs.isFavoriteDoc(r)) })
            HorizontalDivider(color = c.separator)
        }
        // without the permission Android shows only a part of the files
        if (!allowed) Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).clickable(role = Role.Button) { runCatching { ctx.startActivity(Perms.allFilesIntent(ctx)) } }.testTag("home_allow180").padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FolderOpen, null, tint = c.homeIcon, modifier = Modifier.size(26.dp))
            Text(stringResource(R.string.files_need_access), color = c.text, fontSize = 15.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f).padding(start = 12.dp)) }
        if (found.isEmpty() && docs.isEmpty() && files != null) Text(stringResource(R.string.m180_nothing, question), color = c.muted, fontSize = 16.sp, modifier = Modifier.padding(vertical = 22.dp).testTag("home_nothing180"))
    }
}
/** more than this is no search any more; the next letters make the list shorter */
private const val SHOWN = 80

@Composable
private fun Head180(text: String, n: Int) = Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(text, color = LocalSignum.current.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text("$n", color = LocalSignum.current.muted, fontSize = 15.sp) }
