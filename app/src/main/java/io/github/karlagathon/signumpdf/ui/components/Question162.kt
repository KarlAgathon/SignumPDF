package io.github.karlagathon.signumpdf.ui.components

import io.github.karlagathon.signumpdf.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.champagne

internal enum class Kind162 { MAIN, PLAIN, DANGER }
internal class Answer162(val icon: ImageVector, val title: String, val sub: String, val tag: String, val kind: Kind162 = Kind162.PLAIN, val run: () -> Unit)

/**
 * 1.6.2 (owner 24.12.2026: "u jednom jeziku modernizovane"): one look for the questions before something is left. Every answer has its own
 * frame, picture and name: the main one gold, the one that deletes thin red and last. Lying down the question stands beside the answers.
 */
@Composable
internal fun Question162(icon: ImageVector, title: String, sub: String, answers: List<Answer162>, tag: String, onDismiss: () -> Unit) = Ask185(icon, title, sub, answers, tag, false, onDismiss)

/** the window itself; [long] = the text below the title may have as many lines as it needs */
@Composable
private fun Ask185(icon: ImageVector, title: String, sub: String, answers: List<Answer162>, tag: String, long: Boolean, onDismiss: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val c = LocalSignum.current; val lying = fit157().lying; val shape = RoundedCornerShape(28.dp)
        val head: @Composable (Modifier) -> Unit = { m ->
            Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(60.dp).clip(CircleShape).background(Champagne.Chosen).border(1.5.dp, Color(0xFF6B5F45), CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(31.dp)) }
                Text(title, color = c.text, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 11.dp))
                Text(sub, color = c.text2, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, maxLines = if (long) 40 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = if (lying) Alignment.Center else Alignment.BottomCenter) {
            val card = Modifier.widthIn(max = if (lying) 720.dp else 480.dp).fillMaxWidth().clip(shape).background(c.surface).border(1.dp, Color(0xFF57492F), shape).goldTopLine().pointerInput(Unit) { detectTapGestures { } }.testTag(tag)
            if (lying) Row(card.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                head(Modifier.weight(.6f).verticalScroll(rememberScrollState()))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { answers.forEach { Row162(it, 56) } }
            } else Column(card.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                head(Modifier.fillMaxWidth().padding(bottom = 6.dp)); answers.forEach { Row162(it, 66) }
            }
        }
    }
}

@Composable
private fun Row162(a: Answer162, least: Int) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(20.dp)
    val ink = when (a.kind) { Kind162.MAIN -> Champagne.Ink; Kind162.PLAIN -> c.text; Kind162.DANGER -> if (c.dark) Color(0xFFFF7B80) else Color(0xFFB3261E) }
    val soft = when (a.kind) { Kind162.MAIN -> Color(0xFF3C3220); Kind162.PLAIN -> c.text2; Kind162.DANGER -> if (c.dark) Color(0xFFD9A0A3) else Color(0xFF9C4A45) }
    Row(Modifier.fillMaxWidth().heightIn(min = least.dp).clip(shape).then(when (a.kind) {
        Kind162.MAIN -> Modifier.champagne()
        Kind162.PLAIN -> Modifier.background(c.surface2).border(1.dp, Color(0xFF4A4333), shape)
        Kind162.DANGER -> Modifier.background(if (c.dark) Color(0xFF241416) else Color(0xFFFBEDEC)).border(1.dp, Color(0xFF8A3036), shape) })
        .clickable(role = Role.Button, onClick = a.run).testTag(a.tag).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(a.icon, null, tint = if (a.kind == Kind162.PLAIN) c.accent else ink, modifier = Modifier.size(27.dp))
        Column(Modifier.padding(start = 15.dp)) {
            Text(a.title, color = ink, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            if (a.sub.isNotEmpty()) Text(a.sub, color = soft, fontSize = 14.sp, lineHeight = 18.sp)
        }
    }
}

/** 1.8.5: every small message looks like "Unsaved changes": a picture on top, what it is about, large answers one below the other; the last one leads back */
@Composable
internal fun Say185(icon: ImageVector, title: String, text: String, onDismiss: () -> Unit, tag: String = "say185", back: Int? = R.string.cancel, answers: List<Answer162> = emptyList()) =
    Ask185(icon, title, text, answers + listOfNotNull(back?.let { Answer162(if (answers.isEmpty()) Icons.Outlined.Check else Icons.Outlined.Close, stringResource(it), "", "${tag}_back", if (answers.isEmpty()) Kind162.MAIN else Kind162.PLAIN, onDismiss) }), tag, true, onDismiss)
