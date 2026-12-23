package io.github.karlagathon.signumpdf.ui.v159

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne

/** Pure (tested): a password that can be read out on the phone and is not in any word list, about 45 bits */
internal object Pass159 {
    private const val C = "bdklmnrstvz"; private const val V = "aeiou"
    private val bad = setOf("suka", "kaka", "kuku", "titi", "sisi")
    fun new(r: java.util.Random = java.security.SecureRandom()): String {
        fun word(): String { while (true) { val w = buildString { repeat(2) { append(C[r.nextInt(C.length)]); append(V[r.nextInt(V.length)]) } }; if (w !in bad) return w.replaceFirstChar(Char::uppercaseChar) } }
        return "${word()}-${word()}-${word()}-${100 + r.nextInt(900)}"
    }
}

/** 1.5.9 (mockup "Pošalji zaključano"): two pictures, Normal or Locked. [options] = format, pages and the rest, one touch away */
@Composable
internal fun Share159(summary: String, mayLock: Boolean, ready: Boolean, options: @Composable () -> Unit, onLock: () -> Unit, onSend: (String?) -> Unit, onClose: () -> Unit) {
    var lock by remember { mutableStateOf(false) }; var step by remember { mutableIntStateOf(0) }; var more by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf(Pass159.new()) }; var own by remember { mutableStateOf(false) }; var hidden by remember { mutableStateOf(false) }
    // another format than PDF cannot be locked
    LaunchedEffect(mayLock) { if (!mayLock) lock = false }
    Dialog({ if (step == 1) step = 0 else onClose() }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val fit = fit157(); BackHandler(step == 1) { step = 0 }
        Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("share159")) {
            val wide = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            val gold = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (fit.low) 6.dp else 14.dp)
            if (step == 0) {
                SignumTopBar(stringResource(R.string.share), onBack = onClose)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val h = if (fit.low) 96.dp else 128.dp
                    val a: @Composable (Modifier) -> Unit = { m -> Choice159(Art159.PLAIN, stringResource(R.string.d159_plain), stringResource(R.string.d159_plain_sub), !lock, "share159_plain", m, h) { lock = false } }
                    val b: @Composable (Modifier) -> Unit = { m -> Choice159(Art159.LOCK, stringResource(R.string.d159_locked), stringResource(R.string.d159_locked_sub), lock, "share159_lock", m, h) { if (!mayLock) onLock(); lock = true } }
                    if (fit.one) Row(wide.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) { a(Modifier.weight(1f).fillMaxHeight()); b(Modifier.weight(1f).fillMaxHeight()) } else { a(wide); b(wide) }
                    val s = RoundedCornerShape(20.dp)
                    Column(wide.clip(s).background(Color(0xFF151518)).border(1.dp, Color(0xFF34343A), s)) {
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { more = !more }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp).testTag("share159_more"), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Tune, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Text(stringResource(R.string.d159_share_more), color = Color.White, fontSize = 17.sp); Text(summary, color = Color(0xFFAAA69D), fontSize = 14.sp, maxLines = 1) }
                            Icon(if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Champagne.Soft)
                        }
                        AnimatedVisibility(more) { Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) { options() } }
                    }
                }
                Gold159(stringResource(if (lock) R.string.d159_go_on else R.string.share), "share159_go", gold, ready) { if (lock) step = 1 else onSend(null) }
            } else {
                SignumTopBar(stringResource(R.string.d159_locked), onBack = { step = 0 })
                val card: @Composable (Modifier) -> Unit = { m -> val s = RoundedCornerShape(24.dp)
                    Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (own) STextField(pass, { pass = it }, stringResource(R.string.password), password = hidden)
                        else Row(Modifier.fillMaxWidth().clip(s).background(Color(0xFF17171A)).border(1.dp, Color(0xFF786848), s).padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(stringResource(R.string.password), color = Color(0xFFC9C5BC), fontSize = 14.sp)
                                Text(if (hidden) "•".repeat(12) else pass, color = Color.White, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("share159_pass")) }
                            IconButton({ hidden = !hidden }) { Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, stringResource(R.string.d159_show_pass), tint = Champagne.Soft) }
                        }
                        Bar159(listOf(BarItem157("other", Icons.Outlined.Casino, stringResource(R.string.d159_pass_other)) { own = false; pass = Pass159.new() }, BarItem157("own", Icons.Outlined.Edit, stringResource(R.string.d159_pass_own), own) { if (!own) { own = true; pass = "" } },
                            BarItem157("copy", Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short)) { if (pass.isNotEmpty()) Go159.copy(pass) }), null, "share159_bar", Modifier.fillMaxWidth())
                    } }
                val note: @Composable (Modifier) -> Unit = { m -> Row(m, verticalAlignment = Alignment.Top) { Icon(Icons.Outlined.Info, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
                    Text(stringResource(R.string.d159_pass_note), color = Color(0xFFDEDACF), fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(start = 12.dp)) } }
                if (fit.low) Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) { Picture159(Art159.LOCK, 110.dp); note(Modifier.padding(top = 10.dp)) }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) { card(Modifier.fillMaxWidth()); Gold159(stringResource(R.string.d159_send_locked), "share159_send", Modifier.fillMaxWidth().padding(top = 12.dp), pass.length >= 4) { onSend(pass) } }
                } else {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val m = Modifier.widthIn(max = 620.dp).fillMaxWidth(); Picture159(Art159.LOCK, 160.dp, m); card(m); note(m) }
                    Gold159(stringResource(R.string.d159_send_locked), "share159_send", gold, pass.length >= 4) { onSend(pass) }
                }
            }
        }
    }
}
