package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import io.github.karlagathon.signumpdf.R

/** 1.8.5 (owner 29.12.2026: "one constant look everywhere"): every window has the picture of what it does beside its name; the scanner keeps its own */
internal object Heads185 {
    val ALL: List<Pair<Int, ImageVector>> = listOf(
        R.string.rename to Icons.Outlined.Edit,
        R.string.duplicate to Icons.Outlined.ContentCopy,
        R.string.delete_signature to Icons.Outlined.DeleteOutline,
        R.string.import_signature to Icons.Outlined.FileDownload,
        R.string.sig_edit to Icons.Outlined.Tune,
        R.string.draw_signature to Icons.Outlined.Draw,
        R.string.clear to Icons.Outlined.DeleteOutline,
        R.string.sig_issues_title to Icons.Outlined.Info,
        R.string.sig_add_person to Icons.Outlined.PersonAdd,
        R.string.stamp_own to Icons.Outlined.Verified,
        R.string.lock_forgot to Icons.Outlined.Lock,
        R.string.edit_text to Icons.Outlined.TextFields,
        R.string.add_text to Icons.Outlined.TextFields,
        R.string.crop to Icons.Outlined.Crop,
        R.string.properties to Icons.Outlined.Tune,
        R.string.copy_to_pages to Icons.Outlined.Pages,
        R.string.paste to Icons.Outlined.ContentPaste,
        R.string.field_remove_title to Icons.Outlined.DeleteOutline,
        R.string.search to Icons.Outlined.Search,
        R.string.save to Icons.Outlined.Save,
        R.string.add_dropdown to Icons.Outlined.ExpandMore,
        R.string.tpl_save to Icons.Outlined.Save,
        R.string.text_change_case to Icons.Outlined.TextFields,
        R.string.field_properties to Icons.Outlined.Tune,
        R.string.field_options to Icons.Outlined.Tune,
        R.string.t_summary to Icons.Outlined.Description,
        R.string.t_stamps to Icons.Outlined.Verified,
        R.string.page_thumbs to Icons.Outlined.GridView,
        R.string.c145_colour_opacity to Icons.Outlined.Palette,
        R.string.colour_custom to Icons.Outlined.Palette,
        R.string.doc_info to Icons.Outlined.Info,
        R.string.r146_edit_text to Icons.Outlined.TextFields,
        R.string.r146_ask_title to Icons.Outlined.Tune,
        R.string.sf_title to Icons.Outlined.AutoFixHigh,
        R.string.i145_ink_title to Icons.Outlined.Draw,
        R.string.profile_sf_hint_title to Icons.Outlined.AutoFixHigh,
        R.string.profile_delete to Icons.Outlined.DeleteOutline,
        R.string.backup_restore to Icons.Outlined.Restore,
        R.string.cert_import to Icons.Outlined.FileDownload,
        R.string.cert_make to Icons.Outlined.AddCircleOutline,
        R.string.pd_delete_all to Icons.Outlined.DeleteOutline,
        R.string.pd_unsaved to Icons.Outlined.Info,
        R.string.profile_photo to Icons.Outlined.Image,
        R.string.clear_temp to Icons.Outlined.CleaningServices,
        R.string.lock_turn_off to Icons.Outlined.LockOpen,
        R.string.language to Icons.Outlined.Language,
        R.string.licenses to Icons.Outlined.Description,
        R.string.files_new_folder to Icons.Outlined.CreateNewFolder,
        R.string.delete to Icons.Outlined.DeleteOutline,
        R.string.files_move to Icons.Outlined.Folder,
        R.string.trash_confirm_title to Icons.Outlined.DeleteOutline,
        R.string.trash_empty_title to Icons.Outlined.DeleteOutline,
        R.string.trash_delete_forever to Icons.Outlined.DeleteOutline,
        R.string.perm_title to Icons.Outlined.Lock,
        R.string.discard to Icons.Outlined.DeleteOutline,
        R.string.note to Icons.Outlined.ChatBubbleOutline,
        R.string.note_title to Icons.Outlined.ChatBubbleOutline,
        R.string.delete_pages to Icons.Outlined.DeleteOutline,
        R.string.pages_add to Icons.Outlined.AddCircleOutline,
        R.string.split to Icons.AutoMirrored.Outlined.CallSplit,
        R.string.not_available to Icons.Outlined.Info,
        R.string.cv_pdf_images to Icons.Outlined.Image,
        R.string.cv_html_pdf to Icons.Outlined.Language,
    )
}

@Composable
internal fun head185(title: String): ImageVector? { val ctx = LocalContext.current; return remember(title, ctx) { Heads185.ALL.firstOrNull { ctx.getString(it.first) == title }?.second } }
