package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.MyData
import io.github.karlagathon.signumpdf.pdf.FieldChange
import io.github.karlagathon.signumpdf.pdf.FormWidget
import io.github.karlagathon.signumpdf.pdf.SfType
import io.github.karlagathon.signumpdf.pdf.SmartFill
import io.github.karlagathon.signumpdf.pdf.WidgetKind
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One entry of the Smart Fill run panel: a value the user can apply to the current field. */
internal data class RunChoice(val title: String, val sub: String, val change: FieldChange, val recommended: Boolean, val icon: ImageVector)

/**
 * The profile value that fits a field, or nothing. Fields for someone else (spouse, child, witness) and consent /
 * declaration boxes never get a suggestion; unclear labels get none either – the user types or skips.
 */
internal fun runSuggestion(w: FormWidget, profile: Map<String, String>, today: String, monthYear: String): Pair<SfType, String>? {
    if (w.kind != WidgetKind.TEXT) return null
    if (SmartFill.isThirdParty(w.label) || SmartFill.isConsent(w.label)) return null
    val type = SmartFill.classify(w.label)
    if (type == SfType.UNKNOWN || type == SfType.SIGNATURE || SmartFill.isAmbiguous(w.label, type)) return null
    val v = SmartFill.valueFor(type, profile, today, monthYear)
    return if (v.isBlank()) null else type to v
}

/**
 * Continuous Smart Fill (1.2.3 items 08 + 19): one panel for the whole form. It names the current field, shows its
 * current value, the recommended profile value in matte gold (only when the label is clear), the other saved values,
 * and Custom text / Skip / Done pinned below the scrolling list. A tap on a value is Apply & Next; a filled field is
 * only replaced by that explicit tap. Nothing is written without a tap.
 */
@Composable
internal fun SmartFillRunPanel(
    w: FormWidget,
    run: SmartFillRun,
    onApply: (FieldChange) -> Unit,
    onCustom: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onHide: () -> Unit = {},
) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val profile = remember { MyData.fields().mapKeys { it.key.key } }
    val uiLang = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val today = remember(uiLang) { sfToday(uiLang) }
    val monthYear = remember { sfMonthYear() }
    val choices: List<RunChoice> = remember(w.key, w.value) {
        when (w.kind) {
            WidgetKind.TEXT -> {
                val rec = runSuggestion(w, profile, today, monthYear)
                val list = ArrayList<RunChoice>()
                if (rec != null) list += RunChoice(ctx.getString(sfTypeLabel(rec.first)), rec.second, FieldChange.Text(rec.second), true, Icons.Outlined.Person)
                // other stored values, each in its own row (never offered as "recommended")
                SF_RUN_TYPES.forEach { t ->
                    val v = SmartFill.valueFor(t, profile, today, monthYear)
                    if (v.isNotBlank() && (rec == null || v != rec.second) && list.none { it.sub == v })
                        list += RunChoice(ctx.getString(sfTypeLabel(t)), v, FieldChange.Text(v), false, Icons.Outlined.Person)
                }
                MyData.custom().filter { it.first.isNotBlank() && it.second.isNotBlank() }.forEach { (label, v) ->
                    if (list.none { it.sub == v }) list += RunChoice(label, v, FieldChange.Text(v), false, Icons.Outlined.StarOutline)
                }
                list.filter { w.maxLen <= 0 || it.sub.length <= w.maxLen }.filter { w.multiline || !it.sub.contains('\n') }
            }
            WidgetKind.CHECKBOX -> listOf(
                RunChoice(ctx.getString(R.string.sf_run_tick), "", FieldChange.Check(w.export ?: w.onValue ?: "Yes", true), false, Icons.Outlined.CheckBox),
                RunChoice(ctx.getString(R.string.sf_run_untick), "", FieldChange.Check(w.export ?: w.onValue ?: "Yes", false), false, Icons.Outlined.CheckBoxOutlineBlank),
            )
            WidgetKind.RADIO -> w.options.distinct().map { opt ->
                RunChoice(opt, "", FieldChange.Radio(opt), false, if (opt == w.value || opt == w.groupValueExport) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked)
            }
            WidgetKind.COMBO, WidgetKind.LIST -> w.options.map { opt -> RunChoice(opt.ifBlank { "—" }, "", FieldChange.Choice(listOf(opt)), false, Icons.AutoMirrored.Outlined.List) }
            else -> emptyList()
        }
    }
    // 15.12.2026 (owner: "lakše, modernije, da se vidi šta se unosi, da ne smeta"): a low card at the bottom in the
    // Uredi v2 look — the form stays visible above it. The recommended value is one big gold tile (one tap fills the
    // field and goes on), the other values are a row of tiles to swipe; ‹ goes to the previous field, ✕ ends.
    val rec = choices.firstOrNull { it.recommended }
    val others = choices.filter { it !== rec }
    MkCard(Modifier.fillMaxWidth().testTag("smart_fill_run")) {
        MkHeader(w.label.ifBlank { w.field }, stringResource(R.string.sf_run_progress, run.index + 1, run.order.size),
            onBack = if (run.index > 0) onBack else null, onClose = onDone, closeTag = "sf_run_done",
            extra = { MkHidePill("sf_run_hide", onHide) })
        if (w.value.isNotBlank() && w.kind != WidgetKind.RADIO && w.kind != WidgetKind.CHECKBOX)
            MkHint(stringResource(R.string.sf_run_current, w.value))
        if (rec != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
                .background(MkGold.copy(alpha = .14f)).border(1.5.dp, MkGold, RoundedCornerShape(16.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { onApply(rec.change) }.testTag("sf_run_recommended")
                .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sf_menu_recommended) + " · " + rec.title, color = MkGoldLight, style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(rec.sub, color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Outlined.Check, null, tint = MkGoldLight)
            }
        } else if (w.kind == WidgetKind.TEXT) MkHint(stringResource(R.string.sf_menu_unclear))
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (w.kind == WidgetKind.TEXT || w.kind == WidgetKind.COMBO || w.kind == WidgetKind.LIST)
                ValueTile(stringResource(R.string.sf_menu_custom), stringResource(R.string.sf_menu_custom_sub), Icons.Outlined.Keyboard, gold = true,
                    modifier = Modifier.testTag("sf_run_custom")) { onCustom() }
            others.forEach { ch -> ValueTile(ch.title, ch.sub, ch.icon) { onApply(ch.change) } }
            ValueTile(stringResource(R.string.sf_run_skip), "", Icons.AutoMirrored.Outlined.ArrowForward, modifier = Modifier.testTag("sf_run_skip")) { onSkip() }
        }
    }
}

/** one value to put into the field: its name small, the value itself big */
@Composable
private fun ValueTile(title: String, value: String, icon: ImageVector, gold: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(modifier.heightIn(min = 56.dp).widthIn(max = 240.dp).clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color(0xFF222225))
        .border(1.dp, MkGold.copy(alpha = if (gold) .7f else .22f), RoundedCornerShape(14.dp))
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MkGoldLight, modifier = Modifier.size(20.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(title, color = c.text2, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (value.isNotBlank()) Text(value, color = c.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val SF_RUN_TYPES = listOf(SfType.FULL_NAME, SfType.FIRST_NAME, SfType.LAST_NAME, SfType.BIRTH_DATE, SfType.BIRTH_PLACE,
    SfType.STREET, SfType.HOUSE_NUMBER, SfType.ADDRESS, SfType.POSTAL_CODE, SfType.CITY, SfType.POSTAL_CITY, SfType.COUNTRY,
    SfType.PHONE, SfType.EMAIL, SfType.DATE, SfType.VEHICLE)

@Composable
private fun RunRow(ch: RunChoice, replacing: Boolean, pinned: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(c.surface2)
            .border(1.dp, if (ch.recommended || pinned) MatteGoldWs else c.separator, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)
            .then(if (!pinned) Modifier.testTag(if (ch.recommended) "sf_run_recommended" else "sf_run_choice") else Modifier),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(ch.icon, null, tint = MatteGoldWs, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            if (ch.recommended) Text(stringResource(R.string.sf_menu_recommended), color = MatteGoldWs, style = MaterialTheme.typography.labelSmall)
            Text(ch.title, color = c.text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ch.sub.isNotBlank()) Text(if (replacing && !pinned) stringResource(R.string.sf_run_replace_with, ch.sub) else ch.sub,
                color = if (ch.recommended) MatteGoldWs else c.text2, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PanelButton(label: String, modifier: Modifier, enabled: Boolean = true, gold: Boolean = false, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.heightIn(min = 48.dp).clip(shape).border(1.dp, if (gold) MatteGoldWs else c.separator, shape)
        .clickable(enabled = enabled, onClick = onClick).semantics { role = Role.Button }.padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (!enabled) c.muted else if (gold) MatteGoldWs else c.text, style = MaterialTheme.typography.labelLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Precision D-pad (1.2.3 item 21): tap = one step, hold = repeated steps; the step (0.1 / 1 / 5 mm) is chosen in the
 * middle; ±1° rotation for objects that can rotate. The change is shown live and stored once on release (one undo
 * step). It floats inset from the screen edge and can be closed so it never covers writing.
 */
@Composable
internal fun PrecisionPad(
    stepMm: Float,
    onStepMm: (Float) -> Unit,
    rotate: Boolean,
    onMove: (Float, Float) -> Unit,
    onRotate: (Float) -> Unit,
    onRelease: () -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalSignum.current
    val step = rememberUpdatedState(stepMm)
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(c.surface.copy(alpha = 0.96f)).border(1.dp, MatteGoldWs, RoundedCornerShape(16.dp))
            .padding(6.dp).testTag("precision_pad"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (rotate) RepeatKey(Icons.Outlined.RotateLeft, stringResource(R.string.rotate_left_1), { onRotate(-PageBounds.ROTATE_STEP) }, onRelease)
            else Spacer(Modifier.size(48.dp))
            RepeatKey(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up), { onMove(0f, -step.value) }, onRelease, "pad_up")
            if (rotate) RepeatKey(Icons.Outlined.RotateRight, stringResource(R.string.rotate_right_1), { onRotate(PageBounds.ROTATE_STEP) }, onRelease)
            else Box(Modifier.size(48.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RepeatKey(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.move_left), { onMove(-step.value, 0f) }, onRelease, "pad_left")
            val next = PageBounds.STEPS_MM.let { l -> l[(l.indexOf(stepMm) + 1).mod(l.size)] }
            Box(Modifier.size(56.dp, 48.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, MatteGoldWs, RoundedCornerShape(10.dp))
                .clickable { onStepMm(next) }.testTag("pad_step"), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.step_mm, if (stepMm < 1f) "0.1" else stepMm.toInt().toString()), color = MatteGoldWs,
                    style = MaterialTheme.typography.labelMedium)
            }
            RepeatKey(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.move_right), { onMove(step.value, 0f) }, onRelease, "pad_right")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(48.dp))
            RepeatKey(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down), { onMove(0f, step.value) }, onRelease, "pad_down")
            if (rotate) Box(Modifier.size(48.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text) }
            else Spacer(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun RepeatKey(icon: ImageVector, label: String, onStep: () -> Unit, onRelease: () -> Unit, tag: String? = null) {
    val c = LocalSignum.current
    val scope = rememberCoroutineScope()
    val stepNow = rememberUpdatedState(onStep)
    val releaseNow = rememberUpdatedState(onRelease)
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .semantics { contentDescription = label; role = Role.Button }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    stepNow.value()
                    val job = scope.launch { delay(420); while (true) { stepNow.value(); delay(70) } }
                    tryAwaitRelease()
                    job.cancel()
                    releaseNow.value()
                })
            }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = c.text, modifier = Modifier.size(28.dp)) }
}
