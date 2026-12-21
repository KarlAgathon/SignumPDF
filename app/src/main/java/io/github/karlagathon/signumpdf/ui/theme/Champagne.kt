package io.github.karlagathon.signumpdf.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * 1.5.2 "New Design" (owner 22.12.2026, mockups SIGNUM_1.5.2_Zlatna_1 / _2): the soft champagne gold of the home
 * screen everywhere instead of the plain strong yellow. The rule: a full gold surface is only for the ONE main button
 * of a screen; what is chosen is dark with a gold outline; everything else stays dark.
 */
object Champagne {
    val Soft = Color(0xFFE2C98F)
    val Line = Color(0xFFC7AA72)
    val Light = Color(0xFFF4E2B8)
    /** the dark, slightly warm surface of a chosen item */
    val Chosen = Color(0xFF2C281E)
    val Edge = Color(0xFF34343A)
    val Card = Color(0xFF161619)
    val Ink = Color(0xFF18140C)
    val Fill: Brush = Brush.verticalGradient(listOf(Light, Line))
}

/** the main button's surface: champagne gradient, or a quiet [off] colour while it cannot be used */
fun Modifier.champagne(on: Boolean = true, off: Color = Color(0xFF3A3A3A)): Modifier =
    if (on) background(Champagne.Fill) else background(off)

/** a choice: chosen = warm dark + gold outline, else [off] with a hairline */
fun Modifier.choice152(on: Boolean, shape: Shape, off: Color = Champagne.Card, edge: Color = Champagne.Edge): Modifier =
    background(if (on) Champagne.Chosen else off, shape).border(if (on) 1.5.dp else 1.dp, if (on) Champagne.Soft else edge, shape)
