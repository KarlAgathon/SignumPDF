package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlin.math.roundToInt

private val Gold = Color(0xFFC7AA72)

/** True when Edit is open and nothing is selected or being placed: then the tool rail is shown. */
internal fun railVisible(st: WsState, showEditingTools: Boolean): Boolean =
    showEditingTools && st.mode in setOf(WsMode.EDIT, WsMode.ANNOTATE, WsMode.SIGN) &&
        !st.formEditMode && !st.fillSession && st.sfRun == null && !st.smartTap && st.nativeEdit == null &&
        st.newTextDraft == null && st.newTextStyle == null && st.inlineEdit == null && st.pendingField == null &&
        st.pendingPlace == null && st.annotSel == null && st.nativeSel == null && st.selectedOverlay() == null &&
        st.tool !in setOf(Tool.INK, Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE)

/**
 * 1.3.7 beta.7 (redesign 1.6, owner 13–14.12.2026): Edit's tools in a floating rail on the left edge.
 * Drag the handle to move it up or down, tap the arrow to tuck it into a small round button at the edge,
 * tap that button to bring the rail back. Its height follows the screen; it scrolls when the tools do not fit.
 */
@Composable
internal fun BoxScope.EditToolRail(st: WsState, actions: DocActions, listState: LazyListState, h: BarHooks, maxHeight: Dp) {
    val c = LocalSignum.current
    var tucked by rememberSaveable { mutableStateOf(false) }
    var dy by rememberSaveable { mutableFloatStateOf(0f) }
    val base = Modifier.align(Alignment.CenterStart).offset { IntOffset(0, dy.roundToInt()) }.padding(start = 6.dp)
    if (tucked) {
        Box(base.size(46.dp).clip(CircleShape).background(c.surface).border(1.5.dp, Gold, CircleShape)
            .clickable(role = Role.Button) { tucked = false }.testTag("edit_rail_restore"),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Edit, stringResource(R.string.document_edit), tint = Gold)
        }
        return
    }
    Column(base.width(78.dp).heightIn(max = maxHeight * .78f).clip(RoundedCornerShape(20.dp))
        .background(c.surface.copy(alpha = .97f)).border(1.dp, Gold.copy(alpha = .55f), RoundedCornerShape(20.dp))
        .testTag("edit_rail"), horizontalAlignment = Alignment.CenterHorizontally) {
        // thin gold line on top, like the cards of the new design
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(min = 2.dp, max = 2.dp).background(Gold))
        Box(Modifier.fillMaxWidth().heightIn(min = 30.dp).pointerInput(Unit) {
            detectDragGestures { change, amount -> change.consume(); dy += amount.y }
        }.testTag("edit_rail_handle"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.DragHandle, null, tint = c.text2, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            EditTools(st, actions, listState, h)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 36.dp).clickable(role = Role.Button) { tucked = true }
            .testTag("edit_rail_tuck"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.close), tint = c.text2)
        }
    }
}
