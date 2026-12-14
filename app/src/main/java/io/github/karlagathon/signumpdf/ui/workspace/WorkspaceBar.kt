package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.HighlightAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.BarItem
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.FormWidget
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.ToolButton
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.io.File

/** What the bottom bar needs from the workspace (1.2.3: the bar is its own composable – smaller, faster methods). */
internal class BarHooks(
    val showEditingTools: Boolean,
    val setShowEditingTools: (Boolean) -> Unit,
    val finishNewText: () -> Unit,
    val cancelNewText: () -> Unit,
    val endFill: () -> Unit,
    val nextField: () -> Unit,
    val startSmartRun: (FormWidget?) -> Unit,
    val formOp: (Int, ((String) -> String?)?, (File, File) -> String) -> Unit,
    val pickImage: () -> Unit,
    val replaceImage: () -> Unit,
    val openSymbolPanel: (String) -> Unit,
)

/** The workspace bottom bar: one relevant set of tools for the current state (selection, text, fill, Edit Form …). */
@Composable
internal fun WorkspaceBottomBar(st: WsState, actions: DocActions, listState: LazyListState, barScroll: ScrollState, h: BarHooks) {
    val s = st.s
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var shapeMenu by remember { mutableStateOf(false) }
    var opacityMenu by remember { mutableStateOf(false) }
    fun placeShapeVariant(kind: OverlayKind, width: Float, height: Float, filled: Boolean = false, rounded: Boolean = false) {
        st.pendingPlace = Overlay(newId(), kind, 0, 0f, 0f, width, height, color = st.shapeColor,
            strokeWidth = st.shapeWidth, lockAspect = true, filled = filled, rounded = rounded)
    }
    /** graphical tick / cross for forms (1.2.2): a drawn mark, not a typed X; movable, resizable, colour, delete */
    fun placeMark(points: List<Float>) {
        st.pendingPlace = Overlay(newId(), OverlayKind.INK, 0, 0f, 0f, 16f, 16f, color = 0xFF000000.toInt(),
            strokeWidth = 2f, points = points, lockAspect = true)
        App.toast(App.str(R.string.tap_to_place))
    }

    // Uredi v2: while editing, the floating tool card (EditDock) replaces this bar
    if (dockVisible(st, h.showEditingTools)) return
    Column(Modifier.fillMaxWidth().background(c.background)) {
        val sel = st.selectedOverlay()
        val primaryBar = !h.showEditingTools && st.tool == Tool.SELECT && st.mode != WsMode.REDACT &&
            st.inlineEdit == null && !st.placingText && st.pendingField == null && st.pendingPlace == null &&
            st.nativeSel == null && st.annotSel == null && st.textSel == null && sel == null && st.nativeEdit == null &&
            !st.fillSession && st.sfRun == null && !st.formEditMode && st.fieldEdit == null && !st.smartTap
        if (primaryBar) {
            // next update: one bar with bigger icons — Edit, Sign, Save, Share, More (the rest lives under More)
            HorizontalDivider(color = c.separator)
            val editable = s.info?.canModify == true
            Row(Modifier.fillMaxWidth().testTag("document_speed_dial"), verticalAlignment = Alignment.Top) {
                SpeedDialButton(Icons.Outlined.Edit, stringResource(R.string.document_edit), Modifier.weight(1f).testTag("doc_bar_edit"), editable) {
                    st.mode = WsMode.EDIT
                    h.setShowEditingTools(true)
                }
                SpeedDialButton(Icons.Outlined.Draw, stringResource(R.string.bar_sign), Modifier.weight(1f).testTag("doc_bar_sign"), editable) { st.dialog = Dlg.SigChooser }
                SpeedDialButton(Icons.Outlined.Save, stringResource(R.string.save), Modifier.weight(1f).testTag("doc_bar_save")) { actions.saveChecked() }
                SpeedDialButton(Icons.Outlined.Share, stringResource(R.string.share), Modifier.weight(1f).testTag("doc_bar_share")) { actions.shareChecked() }
                SpeedDialButton(Icons.Outlined.MoreHoriz, stringResource(R.string.more), Modifier.weight(1f).testTag("viewer_document_options")) { st.sheet = true }
            }
        } else if (paletteKind(st) == null) Row(verticalAlignment = Alignment.CenterVertically) {
            // 1.3.7 beta: selections and edits use the floating menu (FloatingPalette) instead of this bar
            if (st.formEditMode) {
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                    st.formEditMode = false; st.formSel = null; st.formLive = null; st.formAdd = null; st.precisionOpen = false
                }, selected = true, modifier = Modifier.testTag("form_edit_done"))
            } else if (st.fillSession || st.sfRun != null) {
                // one Done for the whole fill session (item 22)
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { h.endFill() }, selected = true, modifier = Modifier.testTag("fill_done"))
            } else if (st.newTextDraft != null) {
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { h.finishNewText() }, selected = true)
            } else if (st.nativeEdit != null) {
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { actions.saveNativeEdit() }, selected = true)
            } else if (st.inlineEdit != null) {
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { actions.applyInline() }, selected = true)
            } else if (st.nativeSel != null) {
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                    st.nativeSel?.let { actions.applyNativeImage(it, delete = false) }
                }, selected = true)
            } else if (sel != null && sel.kind != OverlayKind.REDACT && st.pendingPlace == null && st.inlineEdit == null) {
                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                    if (sel.kind == OverlayKind.WHITEOUT) actions.flattenCover(sel) else {
                        st.selected = null
                        st.tool = Tool.SELECT
                        h.setShowEditingTools(false)
                    }
                }, selected = true)
            }
            Row(
            Modifier.weight(1f).horizontalScroll(barScroll).padding(horizontal = 6.dp, vertical = 4.dp).heightIn(min = 60.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                st.formEditMode -> {
                    var addMenu by remember { mutableStateOf(false) }
                    var askOpts by remember { mutableStateOf<io.github.karlagathon.signumpdf.pdf.NewFormField?>(null) }
                    Box {
                        ToolButton(Icons.Outlined.AddBox, stringResource(R.string.add_field), { addMenu = true }, selected = st.formAdd != null,
                            modifier = Modifier.testTag("form_add_field"))
                        SMenu(addMenu, { addMenu = false }, listOf(
                            io.github.karlagathon.signumpdf.pdf.NewFormField.TEXT to R.string.add_text_field,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.MULTILINE to R.string.add_multiline_field,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.CHECKBOX to R.string.add_checkbox,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.RADIO_GROUP to R.string.add_radio_group,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.DROPDOWN to R.string.add_dropdown,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.LIST to R.string.add_list_field,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.DATE to R.string.add_date_field,
                            io.github.karlagathon.signumpdf.pdf.NewFormField.NUMBER to R.string.add_number_field,
                        ).map { (t, label) -> MenuEntry(ctx.getString(label)) {
                            if (t == io.github.karlagathon.signumpdf.pdf.NewFormField.DROPDOWN || t == io.github.karlagathon.signumpdf.pdf.NewFormField.LIST ||
                                t == io.github.karlagathon.signumpdf.pdf.NewFormField.RADIO_GROUP) askOpts = t
                            else { st.formAddOptions = emptyList(); st.formAdd = t; st.formSel = null; App.toast(App.str(R.string.tap_to_place_field)) }
                        } })
                    }
                    askOpts?.let { t ->
                        var opts by remember { mutableStateOf("") }
                        io.github.karlagathon.signumpdf.ui.components.SignumDialog(stringResource(R.string.field_options), { askOpts = null }, stringResource(R.string.ok), {
                            askOpts = null
                            st.formAddOptions = opts.split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
                            st.formAdd = t; st.formSel = null; App.toast(App.str(R.string.tap_to_place_field))
                        }, confirmEnabled = opts.isNotBlank() || t == io.github.karlagathon.signumpdf.pdf.NewFormField.RADIO_GROUP) {
                            io.github.karlagathon.signumpdf.ui.components.STextField(opts, { opts = it }, stringResource(R.string.dropdown_options), singleLine = false)
                            io.github.karlagathon.signumpdf.ui.components.Hint(stringResource(R.string.field_options_hint))
                        }
                    }
                    val fs = st.formSel
                    if (fs != null) {
                        ToolButton(Icons.Outlined.Tune, stringResource(R.string.properties), { st.dialog = Dlg.FieldProps(fs) }, modifier = Modifier.testTag("form_props"))
                        ToolButton(Icons.Outlined.FilterNone, stringResource(R.string.duplicate), {
                            h.formOp(R.string.history_field_added, { name ->
                                if (fs.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO) "${fs.field}#${fs.widgetCount}" else "$name#0"
                            }) { a, b ->
                                val dx = if (fs.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO) fs.bounds.width * 2.5f else 0f
                                val dy = if (fs.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO) 0f else fs.bounds.height + 8f
                                io.github.karlagathon.signumpdf.pdf.FormEngine.duplicate(a, b, fs.field, fs.widget, dx, dy)
                            }
                        }, modifier = Modifier.testTag("form_duplicate"))
                        ToolButton(Icons.Outlined.OpenWith, stringResource(R.string.precision), { st.precisionOpen = !st.precisionOpen }, selected = st.precisionOpen)
                        ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { st.dialog = Dlg.FieldRemove(fs) }, modifier = Modifier.testTag("form_delete"))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.formSel = null; st.formLive = null })
                        Text(stringResource(R.string.form_edit_selected_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                    } else if (st.formAdd != null) {
                        Text(stringResource(R.string.tap_to_place_field), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.formAdd = null })
                    } else Text(stringResource(R.string.form_edit_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                }
                st.fillSession || st.sfRun != null -> {
                    val fe = st.fieldEdit
                    if (fe != null && !fe.w.multiline) ToolButton(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.next), { h.nextField() },
                        modifier = Modifier.testTag("fill_next"))
                    if (st.sfRun == null && Prefs.smartFill) ToolButton(Icons.Outlined.AutoFixHigh, stringResource(R.string.sf_menu_title), {
                        h.startSmartRun(fe?.w)
                    }, modifier = Modifier.testTag("fill_smart_run"))
                    Text(stringResource(if (st.sfRun != null) R.string.sf_run_hint else R.string.fill_hint), color = c.muted,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                }
                st.smartTap -> {
                    Text(stringResource(R.string.sf_tap_hint), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.smartTap = false })
                }
                st.nativeEdit != null -> {
                    val e = st.nativeEdit!!
                    // font status: Original (engine keeps the document font; a similar one only if glyphs are missing –
                    // reported after saving) or the chosen font
                    Text(stringResource(if (e.family == null) R.string.te_font_original else R.string.te_font_custom),
                        color = MatteGoldWs, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
                    if (e.canStyle) {
                        SButton(stringResource(R.string.te_match_original), {
                            st.nativeEdit = if (e.family == null) e.copy(family = DocumentFonts.DEFAULT_ID) else e.copy(family = null, size = null, color = null)
                        }, selected = e.family == null, modifier = Modifier.testTag("te_match_original"))
                        if (e.family != null) {
                            Box(Modifier.width(170.dp)) { DocumentFontSelect(e.family) { f -> f?.let { st.nativeEdit = e.copy(family = it) } } }
                            ToolButton(Icons.Outlined.FormatBold, stringResource(R.string.bold), { st.nativeEdit = e.copy(bold = !e.bold) }, selected = e.bold)
                            SButton(stringResource(R.string.text_italic), { st.nativeEdit = e.copy(italic = !e.italic) }, selected = e.italic)
                            val size = e.size ?: e.baseSize ?: 12f
                            ToolButton(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), { st.nativeEdit = e.copy(size = (size - 1f).coerceAtLeast(4f)) })
                            Text(stringResource(R.string.te_pt, formatPt(size)), color = c.text, modifier = Modifier.padding(horizontal = 4.dp))
                            ToolButton(Icons.Outlined.TextIncrease, stringResource(R.string.larger), { st.nativeEdit = e.copy(size = (size + 1f).coerceAtMost(200f)) })
                            PaletteRow(e.color ?: 0xFF000000.toInt()) { st.nativeEdit = e.copy(color = it) }
                        }
                    } else Text(stringResource(R.string.native_style_limited), color = c.muted, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 6.dp))
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { actions.cancelNativeEdit() })
                }
                st.newTextDraft != null -> {
                    val draft = st.newTextDraft!!
                    val style = draft.style
                    ToolButton(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), {
                        st.newTextDraft = draft.copy(style = style.copy(underline = !style.underline))
                    }, selected = style.underline)
                    Text(stringResource(R.string.te_pt, formatPt(style.size)), color = c.text, modifier = Modifier.padding(horizontal = 4.dp))
                    Box(Modifier.width(170.dp)) {
                        DocumentFontSelect(style.familyId) { f -> f?.let { st.newTextDraft = draft.copy(style = style.copy(familyId = it)) } }
                    }
                    ToolButton(Icons.Outlined.FormatBold, stringResource(R.string.bold), {
                        st.newTextDraft = draft.copy(style = style.copy(bold = !style.bold))
                    }, selected = style.bold)
                    SButton(stringResource(R.string.text_italic), {
                        st.newTextDraft = draft.copy(style = style.copy(italic = !style.italic))
                    }, selected = style.italic)
                    ToolButton(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), {
                        st.newTextDraft = draft.copy(style = style.copy(size = (style.size-1f).coerceAtLeast(6f)))
                    })
                    ToolButton(Icons.Outlined.TextIncrease, stringResource(R.string.larger), {
                        st.newTextDraft = draft.copy(style = style.copy(size = (style.size+1f).coerceAtMost(48f)))
                    })
                    PaletteRow(style.color) { st.newTextDraft = draft.copy(style = style.copy(color = it)) }
                    CasePicker(androidx.compose.ui.text.input.TextFieldValue(draft.text), {
                        st.newTextDraft = draft.copy(text = it.text)
                    })
                    draft.dateHint?.let { hint ->
                        val (date,time,both) = hint.suggestions(java.util.Date(), androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language)
                        SButton(date, { st.newTextDraft = draft.copy(text = date) })
                        SButton(time, { st.newTextDraft = draft.copy(text = time) })
                        SButton(both, { st.newTextDraft = draft.copy(text = both) })
                    }
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { h.cancelNewText() })
                }
                st.newTextStyle != null -> {
                    Text(stringResource(R.string.tap_to_add_text), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { h.cancelNewText() })
                }
                st.inlineEdit != null -> {
                    val e = st.inlineEdit!!
                    ToolButton(Icons.Outlined.FormatBold, stringResource(R.string.bold), { st.inlineEdit = e.copy(bold = !e.bold) }, selected = e.bold)
                    ToolButton(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), { st.inlineEdit = e.copy(sizeFactor = (e.sizeFactor - 0.1f).coerceAtLeast(0.4f)) })
                    ToolButton(Icons.Outlined.TextIncrease, stringResource(R.string.larger), { st.inlineEdit = e.copy(sizeFactor = (e.sizeFactor + 0.1f).coerceAtMost(4f)) })
                    PaletteRow(e.color ?: 0xFF000000.toInt()) { st.inlineEdit = e.copy(color = it) }
                    ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { st.inlineEdit = e.copy(text = ""); actions.applyInline() })
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.inlineEdit = null })
                }
                st.pendingField != null -> {
                    Text(stringResource(R.string.tap_to_place_field), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.pendingField = null })
                }
                st.pendingPlace != null -> {
                    Text(stringResource(R.string.tap_to_place), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.pendingPlace = null; st.tool = Tool.SELECT })
                }
                st.annotSel != null -> {
                    val (pg, an) = st.annotSel!!
                    if (s.info?.canAnnotate == true) ToolButton(Icons.Outlined.Delete, stringResource(R.string.remove), { actions.deleteAnnotation(pg, an) })
                    if (s.info?.canAnnotate == true && an.subtype in setOf("Text", "FreeText", "Highlight", "Underline", "StrikeOut", "Squiggly", "Square", "Circle", "Ink", "Stamp"))
                        ToolButton(Icons.Outlined.Edit, stringResource(R.string.note_edit), { st.dialog = Dlg.NoteView(pg, an) })
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.annotSel = null })
                    Text(stringResource(R.string.annot_selected, annotName(an.subtype)), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                }
                st.nativeSel != null -> {
                    val n = st.nativeSel!!
                    ToolButton(Icons.Outlined.Print, stringResource(R.string.print_selection), { actions.printSelection(n.page, n.bounds) })
                    ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { actions.applyNativeImage(n, delete = true) })
                    if (n.graphic == null && s.info?.canModify == true) ToolButton(Icons.Outlined.FindReplace, stringResource(R.string.replace_image), {
                        actions.replaceNative = n; actions.replaceTarget = null; h.replaceImage()
                    })
                    if (n.graphic == null && s.info?.canModify == true) {
                        ToolButton(Icons.Outlined.Flip, stringResource(R.string.flip_horizontal), { actions.editNativeImage(n, flipH = true) })
                        ToolButton(Icons.Outlined.SwapVert, stringResource(R.string.flip_vertical), { actions.editNativeImage(n, flipV = true) })
                        Box {
                            ToolButton(Icons.Outlined.Opacity, stringResource(R.string.opacity), { opacityMenu = true })
                            SMenu(opacityMenu, { opacityMenu = false }, listOf(75, 50, 25).map { pct ->
                                MenuEntry("$pct %") { opacityMenu = false; actions.editNativeImage(n, opacity = pct / 100f) }
                            })
                        }
                    }
                    ToolButton(Icons.Outlined.AutoFixNormal, stringResource(R.string.cover_white), {
                        val b = n.bounds; st.nativeSel = null
                        st.add(Overlay(newId(), OverlayKind.WHITEOUT, n.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f, color = 0xFFFFFFFF.toInt(), lockAspect = false))
                    })
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.nativeSel = null })
                    Text(stringResource(R.string.native_image_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                }
                sel != null -> {
                    if (sel.kind in SYMBOL_KINDS) ToolButton(Icons.Outlined.Tune, stringResource(R.string.properties), { h.openSymbolPanel(sel.id) })
                    else if (sel.kind != OverlayKind.REDACT) ToolButton(Icons.Outlined.Tune, stringResource(R.string.properties), { st.dialog = Dlg.Props(sel) })
                    ToolButton(Icons.Outlined.FilterNone, stringResource(R.string.duplicate), {
                        // the copy stays on the page (item 21): shifted back inside when the offset would leave it
                        val g = s.geoms.getOrNull(sel.page)
                        val copy = sel.copy(id = newId(), cx = sel.cx + 12, cy = sel.cy + 12, points = sel.points.mapIndexed { i, v -> v + 12f })
                        st.add(if (g == null) copy else PageBounds.keepInside(copy, null, g))
                    })
                    if (sel.kind != OverlayKind.REDACT) ToolButton(Icons.Outlined.Pages, stringResource(R.string.copy_to_pages), { st.dialog = Dlg.CopyPages(sel) })
                    if (sel.kind != OverlayKind.REDACT) ToolButton(Icons.Outlined.OpenWith, stringResource(R.string.precision), { st.precisionOpen = !st.precisionOpen },
                        selected = st.precisionOpen, modifier = Modifier.testTag("precision_toggle"))
                    ToolButton(Icons.Outlined.ContentCopy, stringResource(R.string.copy), { OverlayClipboard.item = sel; App.toast(App.str(R.string.copied)) })
                    ToolButton(Icons.Outlined.FlipToFront, stringResource(R.string.bring_front), {
                        s.setOverlays(s.current.overlays.filter { it.id != sel.id } + sel)
                    })
                    ToolButton(Icons.Outlined.FlipToBack, stringResource(R.string.send_back), {
                        s.setOverlays(listOf(sel) + s.current.overlays.filter { it.id != sel.id })
                    })
                    if (sel.kind == OverlayKind.IMAGE) {
                        ToolButton(Icons.Outlined.FindReplace, stringResource(R.string.replace_image), {
                            actions.replaceTarget = sel; actions.replaceNative = null; h.replaceImage()
                        })
                        ToolButton(Icons.Outlined.Flip, stringResource(R.string.flip_horizontal), { actions.flipImage(sel, true) })
                        ToolButton(Icons.Outlined.SwapVert, stringResource(R.string.flip_vertical), { actions.flipImage(sel, false) })
                    }
                    if (sel.kind == OverlayKind.WHITEOUT) ToolButton(Icons.Outlined.DeleteForever, stringResource(R.string.erase_real), { actions.eraseArea(sel) })
                    ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { st.remove(sel.id) })

                    if (sel.kind in setOf(OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE, OverlayKind.INK, OverlayKind.TEXT)) {
                        PaletteRow((sel.color and 0x00FFFFFF) or (0xFF shl 24)) { col ->
                            val keepAlpha = sel.color and 0xFF000000.toInt()
                            st.update(sel.copy(color = (col and 0x00FFFFFF) or keepAlpha))
                        }
                        if (sel.kind != OverlayKind.TEXT) listOf(1f, 2f, 4f, 8f).forEach { w ->
                            SButton("${w.toInt()}", { st.update(sel.copy(strokeWidth = w)) }, selected = sel.strokeWidth == w); Spacer(Modifier.width(4.dp))
                        }
                    }
                }
                st.tool == Tool.INK -> {
                    // item 07: the settings live in the floating draw panel; here only open / close it and Done
                    ToolButton(Icons.Outlined.Tune, stringResource(R.string.draw_settings), { st.drawPanel = !st.drawPanel },
                        selected = st.drawPanel, modifier = Modifier.testTag("draw_settings"))
                    Box(Modifier.size(28.dp).clip(CircleShape).background(Color(st.penColor())))
                    Text(stringResource(R.string.draw_finger_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                    ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { st.tool = Tool.SELECT; st.drawPanel = true })
                }
                st.tool in setOf(Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE) -> {
                    Text(stringResource(R.string.tap_to_place), color = c.text, modifier = Modifier.padding(horizontal = 8.dp))
                    listOf(1f, 2f, 4f, 8f).forEach { w -> SButton("${w.toInt()}", { st.shapeWidth = w }, selected = st.shapeWidth == w); Spacer(Modifier.width(4.dp)) }
                    PaletteRow(st.shapeColor) { st.shapeColor = it }
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.tool = Tool.SELECT })
                }
                else -> {
                    val more = @Composable { ToolButton(Icons.Outlined.MoreHoriz, stringResource(R.string.more), { st.sheet = true }) }
                    val paste = @Composable {
                        OverlayClipboard.item?.let { clip ->
                            ToolButton(Icons.Outlined.ContentPaste, stringResource(R.string.paste), {
                                val page = listState.firstVisibleItemIndex.coerceIn(0, s.geoms.size - 1)
                                val g = s.geoms[page]
                                val copy = clip.copy(id = newId(), page = page, cx = g.width / 2, cy = g.height / 2, points = emptyList())
                                // a copy from a larger page is never cut off silently (item 21)
                                if (clip.kind != OverlayKind.INK) {
                                    if (PageBounds.fits(copy, g)) st.add(PageBounds.keepInside(copy, null, g))
                                    else st.dialog = Dlg.NoFit(copy)
                                }
                            })
                        }
                    }
                    when (st.mode) {
                        WsMode.VIEW -> {
                            // file does not allow changes
                            ToolButton(Icons.Outlined.Search, stringResource(R.string.search), { st.dialog = Dlg.Search })
                            ToolButton(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.t_smart_read), { App.go(Screen.SmartRead(s.id)) })
                            ToolButton(Icons.Outlined.Print, stringResource(R.string.t_print), { actions.print() })
                            more()
                        }
                        WsMode.EDIT, WsMode.ANNOTATE, WsMode.SIGN -> {
                            // 1.3.7 beta.7 (redesign 1.6): the editing tools live in the floating left rail (EditToolRail);
                            // the bottom keeps only paste, More and Done
                            paste(); more()
                            ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                                st.tool = Tool.SELECT
                                h.setShowEditingTools(false)
                            })
                        }
                        WsMode.REDACT -> {
                            ToolButton(Icons.Outlined.Check, stringResource(R.string.redact_apply), { st.dialog = Dlg.RedactConfirm })
                            ToolButton(Icons.Outlined.Close, stringResource(R.string.redact_exit), { st.mode = if (s.info?.canModify == true) WsMode.EDIT else WsMode.VIEW; st.selected = null })
                            Text(stringResource(R.string.redact_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                        }
                    }
                }
            }
        }
        }
        if (st.tool != Tool.SELECT && st.tool != Tool.INK && st.pendingPlace == null && st.selected == null && st.textSel == null) {
            Text(
                stringResource(if (st.tool == Tool.SELECT_TEXT) R.string.select_text_hint else R.string.tool_active_hint), color = c.muted, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Dims.margin, vertical = 2.dp),
            )
        }
    }
}

/**
 * 1.3.7 beta.7 (redesign 1.6, agreed 14.12.2026): the tools of Edit, shown in a floating rail on the left
 * (vertical) — the same tools and actions as the old bottom bar, in the user's own order (Toolbar settings).
 */
@Composable
internal fun EditTools(st: WsState, actions: DocActions, listState: LazyListState, h: BarHooks) {
    val s = st.s
    var shapeMenu by remember { mutableStateOf(false) }
    fun placeShapeVariant(kind: OverlayKind, width: Float, height: Float, filled: Boolean = false, rounded: Boolean = false) {
        st.pendingPlace = Overlay(newId(), kind, 0, 0f, 0f, width, height, color = st.shapeColor,
            strokeWidth = st.shapeWidth, lockAspect = true, filled = filled, rounded = rounded)
    }
    fun placeMark(points: List<Float>) {
        st.pendingPlace = Overlay(newId(), OverlayKind.INK, 0, 0f, 0f, 16f, 16f, color = 0xFF000000.toInt(),
            strokeWidth = 2f, points = points, lockAspect = true)
        App.toast(App.str(R.string.tap_to_place))
    }
            // Smart Fill only on request: this icon, then one tap on the field
            if (Prefs.smartFill && s.info?.canModify == true) ToolButton(Icons.Outlined.AutoFixHigh, stringResource(R.string.sf_menu_title), {
                st.selected = null; st.textSel = null; st.smartTap = true
            }, selected = st.smartTap, modifier = Modifier.testTag("smart_fill_tool"))
            Prefs.toolbar.filter { it.second }.forEach { (item, _) ->
                when (item) {
                    BarItem.SIGNATURE -> ToolButton(Icons.Outlined.Draw, stringResource(R.string.signature), { st.dialog = Dlg.SigChooser })
                    BarItem.TEXT -> ToolButton(Icons.Outlined.TextFields, stringResource(R.string.text), {
                        if (s.info?.canModify == true && actions.redactionGate()) st.dialog = Dlg.NewText(-1,0f,0f,null)
                    }, selected = st.tool == Tool.TEXT)
                    BarItem.DRAW -> ToolButton(Icons.Outlined.Gesture, stringResource(R.string.draw), { st.tool = Tool.INK })
                    BarItem.SHAPE -> {
                        ToolButton(Icons.Outlined.Square, stringResource(R.string.shape), { shapeMenu = true }, selected = st.tool in setOf(Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE))
                        if (shapeMenu) ShapesPanel({ choice ->
                            when (choice) {
                                ShapeChoice.TICK -> placeMark(listOf(0f, 9f, 6f, 16f, 16f, 0f))
                                ShapeChoice.CROSS -> placeMark(listOf(0f, 0f, 16f, 16f, 8f, 8f, 16f, 0f, 0f, 16f))
                                ShapeChoice.DOT_SMALL -> placeShapeVariant(OverlayKind.ELLIPSE, 6f, 6f, filled = true)
                                ShapeChoice.DOT_MEDIUM -> placeShapeVariant(OverlayKind.ELLIPSE, 10f, 10f, filled = true)
                                ShapeChoice.DOT_LARGE -> placeShapeVariant(OverlayKind.ELLIPSE, 16f, 16f, filled = true)
                                ShapeChoice.RECTANGLE -> st.tool = Tool.RECT
                                ShapeChoice.ROUNDED -> placeShapeVariant(OverlayKind.RECT, 140f, 80f, rounded = true)
                                ShapeChoice.ELLIPSE -> st.tool = Tool.ELLIPSE
                                ShapeChoice.CIRCLE -> placeShapeVariant(OverlayKind.ELLIPSE, 80f, 80f)
                                ShapeChoice.TRIANGLE -> st.tool = Tool.TRIANGLE
                                ShapeChoice.LINE -> st.tool = Tool.LINE
                                ShapeChoice.ARROW -> st.tool = Tool.ARROW
                            }
                        }, { shapeMenu = false })
                    }
                    BarItem.NOTE -> ToolButton(Icons.Outlined.StickyNote2, stringResource(R.string.note), { st.tool = Tool.NOTE; App.toast(App.str(R.string.tap_to_place)) }, selected = st.tool == Tool.NOTE)
                    BarItem.IMAGE -> ToolButton(Icons.Outlined.Image, stringResource(R.string.image), { h.pickImage() })
                    BarItem.DATE -> ToolButton(Icons.Outlined.Event, stringResource(R.string.date_time), { st.dialog = Dlg.DateTime })
                    BarItem.ERASER -> ToolButton(Icons.Outlined.AutoFixNormal, stringResource(R.string.eraser), { st.tool = Tool.ERASER; App.helpTip("tool_eraser", App.str(R.string.eraser_hint)) }, selected = st.tool == Tool.ERASER)
                    BarItem.FORMS -> ToolButton(Icons.Outlined.FactCheck, stringResource(R.string.t_forms), { st.dialog = Dlg.Forms })
                    BarItem.SEARCH -> ToolButton(Icons.Outlined.Search, stringResource(R.string.search), { st.dialog = Dlg.Search })
                    BarItem.SMART_READ -> ToolButton(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.t_smart_read), { App.go(Screen.SmartRead(s.id)) })
                    BarItem.PRINT -> ToolButton(Icons.Outlined.Print, stringResource(R.string.t_print), { actions.print() })
                    BarItem.SHARE -> ToolButton(Icons.Outlined.Share, stringResource(R.string.share), { actions.share() })
                    BarItem.SAVE -> ToolButton(Icons.Outlined.Save, stringResource(R.string.save), { actions.requestSave() })
                }
            }
            if (s.info?.canModify == true) ToolButton(Icons.Outlined.Crop, stringResource(R.string.crop), {
                if (actions.redactionGate()) st.dialog = Dlg.PageCrop(listState.firstVisibleItemIndex.coerceIn(0,s.geoms.lastIndex))
            })
            // item 20: explicit alternative to long press – a tap then selects added objects instead of editing them
            ToolButton(Icons.Outlined.HighlightAlt, stringResource(R.string.select_object), { st.selectObjects = !st.selectObjects },
                selected = st.selectObjects, modifier = Modifier.testTag("select_object_tool"))
            ToolButton(Icons.Outlined.Tune, stringResource(R.string.bar_edit), { st.dialog = Dlg.Toolbar })
}
