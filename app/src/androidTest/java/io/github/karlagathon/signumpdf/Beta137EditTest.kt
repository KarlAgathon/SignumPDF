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
}
