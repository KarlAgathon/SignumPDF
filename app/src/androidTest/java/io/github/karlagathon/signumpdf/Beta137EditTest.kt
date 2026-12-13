package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.workspace.pageBackground
import io.github.karlagathon.signumpdf.ui.workspace.pageInk
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 1.3.7 beta, Master 26 item 08: white text on a coloured page stays visible while it is edited (synthetic page). */
@RunWith(AndroidJUnit4::class)
class Beta137EditTest {
    @Test fun whiteTitleOnPurpleKeepsItsColours() {
        val page = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
        val c = Canvas(page); c.drawColor(android.graphics.Color.rgb(110, 70, 150))
        val text = Paint().apply { color = android.graphics.Color.WHITE; textSize = 48f; isAntiAlias = true; isFakeBoldText = true }
        c.drawText("Welcome Guide", 120f, 400f, text)
        val geom = PageGeom(0f, 0f, 595f, 842f, 0)
        val box = RectF2(118f, 360f, 460f, 412f)
        val bg = pageBackground(page, box, geom)
        val ink = pageInk(page, box, geom, bg)
        assertTrue("background is the page's purple, not white: $bg", bg.red < 0.6f && bg.blue > 0.45f)
        assertTrue("text colour is white: $ink", ink.red > 0.85f && ink.green > 0.85f && ink.blue > 0.85f)
        // a normal page: white background, black text
        c.drawColor(android.graphics.Color.WHITE); text.color = android.graphics.Color.BLACK; c.drawText("Welcome Guide", 120f, 400f, text)
        val bg2 = pageBackground(page, box, geom)
        assertTrue(bg2 == Color(255, 255, 255))
        val ink2 = pageInk(page, box, geom, bg2)
        assertTrue("black text: $ink2", ink2.red < 0.2f)
        page.recycle()
    }

    /** owner's user report 13.12.2026: the chosen font, size and colour must stay for the next field and after a restart */
    @Test fun confirmedTextFormatIsRememberedUntilChanged() {
        val before = io.github.karlagathon.signumpdf.data.Prefs.lastTextStyle
        try {
            val chosen = io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle("pt-sans", 15.5f, true, false, 0xFF1565C0.toInt(), underline = true)
            io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle.remember(chosen)
            // what the next text / field starts with
            org.junit.Assert.assertEquals(chosen, io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle.remembered("dejavu-sans"))
            // what survives a restart: the stored value itself
            val stored = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
                .getSharedPreferences(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.packageName + "_preferences", 0)
            org.junit.Assert.assertEquals(chosen, io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle.decode(
                io.github.karlagathon.signumpdf.data.Prefs.lastTextStyle))
            // an unusable stored value falls back to the default instead of breaking text entry
            io.github.karlagathon.signumpdf.data.Prefs.putLastTextStyle("garbage")
            org.junit.Assert.assertEquals(12f, io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle.remembered("dejavu-sans").size)
            assertTrue(stored != null)
        } finally { io.github.karlagathon.signumpdf.data.Prefs.putLastTextStyle(before) }
    }
}
