package io.github.karlagathon.signumpdf.office

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.TextRun
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Layout-faithful conversion ("Exact look"):
 *  - PPTX, one slide per page. EXACT: the page as a picture (looks 1:1, text not editable).
 *    EDITABLE: the page picture with the text areas cleared + every text line as an editable text box at the same
 *    place and size (looks very close, text editable; fonts are replaced by the system font).
 *  - DOCX exact: every page as a full-page picture in its own section with the page size of the PDF.
 * [render] draws a page (index, width px, height px) of [src].
 */
object PdfToLayout {
    private const val EMU = 12700L   // per point
    private const val DPI = 150f

    data class Result(val pages: Int, val textBoxes: Int)

    private fun z(z: ZipOutputStream, name: String, text: String) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray(Charsets.UTF_8)); z.closeEntry() }
    private fun zb(z: ZipOutputStream, name: String, b: ByteArray) { z.putNextEntry(ZipEntry(name)); z.write(b); z.closeEntry() }

    private fun jpeg(b: Bitmap): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()

    /** page picture; with [clear] the text areas are painted over with the colour around them */
    private fun pagePicture(bmp: Bitmap, runs: List<TextRun>, k: Float, clear: Boolean): Bitmap {
        if (!clear) return bmp
        val out = bmp.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out); val p = Paint()
        for (r in runs) {
            val b = r.bounds
            val l = (b.left * k).roundToInt() - 1; val t = (b.top * k).roundToInt() - 1
            val rr = (b.right * k).roundToInt() + 1; val bb = (b.bottom * k).roundToInt() + 1
            // background colour = the pixel just left of the line (usually paper or table cell colour)
            val sx = (l - 2).coerceIn(0, out.width - 1); val sy = ((t + bb) / 2).coerceIn(0, out.height - 1)
            p.color = bmp.getPixel(sx, sy) or 0xFF000000.toInt()
            c.drawRect(l.toFloat(), t.toFloat(), rr.toFloat(), bb.toFloat(), p)
        }
        return out
    }

    fun toPptx(src: File, out: File, exact: Boolean, render: (Int, Int, Int) -> Bitmap?): Result {
        val geoms = PdfEngine.geoms(src)
        require(geoms.isNotEmpty())
        val sw = geoms[0].width; val sh = geoms[0].height
        val cx = (sw * EMU).roundToLong().coerceIn(914400, 51206400); val cy = (sh * EMU).roundToLong().coerceIn(914400, 51206400)
        var boxes = 0
        ZipOutputStream(out.outputStream().buffered()).use { zo ->
            val slides = geoms.size
            val ct = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Default Extension=\"jpeg\" ContentType=\"image/jpeg\"/>" +
                "<Override PartName=\"/ppt/presentation.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml\"/>" +
                "<Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml\"/>" +
                "<Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml\"/>" +
                "<Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.theme+xml\"/>" +
                "<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>")
            for (i in 1..slides) ct.append("<Override PartName=\"/ppt/slides/slide$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
            ct.append("</Types>")
            z(zo, "[Content_Types].xml", ct.toString())
            z(zo, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"ppt/presentation.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties\" Target=\"docProps/app.xml\"/></Relationships>")
            z(zo, "docProps/app.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\"><Application>Signum PDF</Application><Slides>$slides</Slides></Properties>")
            val pres = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:presentation xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\" saveSubsetFonts=\"1\">" +
                "<p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst><p:sldIdLst>")
            val presRels = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"$RT/slideMaster\" Target=\"slideMasters/slideMaster1.xml\"/>" +
                "<Relationship Id=\"rIdTheme\" Type=\"$RT/theme\" Target=\"theme/theme1.xml\"/>")
            for (i in 1..slides) {
                pres.append("<p:sldId id=\"${255 + i}\" r:id=\"rIdS$i\"/>")
                presRels.append("<Relationship Id=\"rIdS$i\" Type=\"$RT/slide\" Target=\"slides/slide$i.xml\"/>")
            }
            pres.append("</p:sldIdLst><p:sldSz cx=\"$cx\" cy=\"$cy\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/></p:presentation>")
            presRels.append("</Relationships>")
            z(zo, "ppt/presentation.xml", pres.toString()); z(zo, "ppt/_rels/presentation.xml.rels", presRels.toString())
            z(zo, "ppt/slideMasters/slideMaster1.xml", MASTER); z(zo, "ppt/slideMasters/_rels/slideMaster1.xml.rels", rels("$RT/slideLayout" to "../slideLayouts/slideLayout1.xml", "$RT/theme" to "../theme/theme1.xml"))
            z(zo, "ppt/slideLayouts/slideLayout1.xml", LAYOUT); z(zo, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", rels("$RT/slideMaster" to "../slideMasters/slideMaster1.xml"))
            z(zo, "ppt/theme/theme1.xml", THEME)

            geoms.forEachIndexed { pi, g ->
                // fit page into slide, keep aspect, centre
                val s = minOf(sw / g.width, sh / g.height)
                val ox = (sw - g.width * s) / 2; val oy = (sh - g.height * s) / 2
                val k = DPI / 72f
                val bmp = render(pi, (g.width * k).roundToInt(), (g.height * k).roundToInt())
                val runs = if (exact) emptyList() else runCatching { PdfEngine.scanPage(src, pi).runs.filter { !it.invisible && it.text.isNotBlank() } }.getOrDefault(emptyList())
                val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:sld xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\"><p:cSld><p:spTree>" +
                    "<p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>")
                var id = 2
                val rel = ArrayList<Pair<String, String>>(); rel += "$RT/slideLayout" to "../slideLayouts/slideLayout1.xml"
                if (bmp != null) {
                    val pic = pagePicture(bmp, runs, k, clear = !exact)
                    zb(zo, "ppt/media/page${pi + 1}.jpeg", jpeg(pic))
                    rel += "$RT/image" to "../media/page${pi + 1}.jpeg"
                    sb.append("<p:pic><p:nvPicPr><p:cNvPr id=\"${id++}\" name=\"Page ${pi + 1}\"/><p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>" +
                        "<p:blipFill><a:blip r:embed=\"rId2\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill><p:spPr><a:xfrm><a:off x=\"${(ox * EMU).roundToLong()}\" y=\"${(oy * EMU).roundToLong()}\"/>" +
                        "<a:ext cx=\"${(g.width * s * EMU).roundToLong()}\" cy=\"${(g.height * s * EMU).roundToLong()}\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>")
                }
                for (r in runs) {
                    val b = r.bounds
                    val fs = (r.fontSize * s).coerceIn(3f, 200f)
                    val bold = r.fontName.contains("bold", true) || r.fontName.contains("black", true) || r.fontName.contains("heavy", true)
                    val w = ((b.right - b.left) * s * 1.06f + 2f); val h = (b.bottom - b.top) * s + 1f
                    sb.append("<p:sp><p:nvSpPr><p:cNvPr id=\"${id++}\" name=\"Text $id\"/><p:cNvSpPr txBox=\"1\"/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm>" +
                        "<a:off x=\"${((ox + b.left * s) * EMU).roundToLong()}\" y=\"${((oy + b.top * s) * EMU).roundToLong()}\"/><a:ext cx=\"${(w * EMU).roundToLong()}\" cy=\"${(h * EMU).roundToLong()}\"/></a:xfrm>" +
                        "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:noFill/></p:spPr><p:txBody><a:bodyPr wrap=\"none\" lIns=\"0\" tIns=\"0\" rIns=\"0\" bIns=\"0\" anchor=\"ctr\"><a:noAutofit/></a:bodyPr><a:lstStyle/>" +
                        "<a:p><a:r><a:rPr lang=\"de-DE\" sz=\"${(fs * 100).roundToInt()}\"${if (bold) " b=\"1\"" else ""} dirty=\"0\"><a:solidFill><a:srgbClr val=\"${"000000"}\"/></a:solidFill><a:latin typeface=\"Arial\"/></a:rPr>" +
                        "<a:t>${xmlEsc(r.text)}</a:t></a:r></a:p></p:txBody></p:sp>")
                    boxes++
                }
                sb.append("</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>")
                z(zo, "ppt/slides/slide${pi + 1}.xml", sb.toString())
                z(zo, "ppt/slides/_rels/slide${pi + 1}.xml.rels", rels(*rel.toTypedArray()))
            }
        }
        return Result(geoms.size, boxes)
    }

    fun toDocxExact(src: File, out: File, render: (Int, Int, Int) -> Bitmap?): Result {
        val geoms = PdfEngine.geoms(src)
        val body = StringBuilder(); val docRels = StringBuilder()
        ZipOutputStream(out.outputStream().buffered()).use { zo ->
            geoms.forEachIndexed { pi, g ->
                val k = DPI / 72f
                val bmp = render(pi, (g.width * k).roundToInt(), (g.height * k).roundToInt()) ?: return@forEachIndexed
                zb(zo, "word/media/page${pi + 1}.jpeg", jpeg(bmp))
                docRels.append("<Relationship Id=\"rIdP${pi + 1}\" Type=\"$RT/image\" Target=\"media/page${pi + 1}.jpeg\"/>")
                val cxE = (g.width * EMU).roundToLong(); val cyE = (g.height * EMU).roundToLong()
                // twips: 20 per point; zero margins, picture fills the page
                val wTw = (g.width * 20).roundToInt(); val hTw = (g.height * 20).roundToInt()
                body.append("<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\"/>")
                if (pi < geoms.size - 1) body.append("<w:sectPr><w:pgSz w:w=\"$wTw\" w:h=\"$hTw\"${if (g.width > g.height) " w:orient=\"landscape\"" else ""}/><w:pgMar w:top=\"0\" w:right=\"0\" w:bottom=\"0\" w:left=\"0\" w:header=\"0\" w:footer=\"0\" w:gutter=\"0\"/></w:sectPr>")
                body.append("</w:pPr><w:r><w:drawing><wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\"><wp:extent cx=\"$cxE\" cy=\"${cyE - 12700}\"/><wp:docPr id=\"${pi + 1}\" name=\"Page ${pi + 1}\"/><wp:cNvGraphicFramePr/>" +
                    "<a:graphic xmlns:a=\"$A\"><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"><pic:pic xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
                    "<pic:nvPicPr><pic:cNvPr id=\"${pi + 1}\" name=\"page${pi + 1}.jpeg\"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed=\"rIdP${pi + 1}\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>" +
                    "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cxE\" cy=\"${cyE - 12700}\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>")
            }
            val last = geoms.lastOrNull()
            val lastSect = if (last != null) "<w:sectPr><w:pgSz w:w=\"${(last.width * 20).roundToInt()}\" w:h=\"${(last.height * 20).roundToInt()}\"${if (last.width > last.height) " w:orient=\"landscape\"" else ""}/><w:pgMar w:top=\"0\" w:right=\"0\" w:bottom=\"0\" w:left=\"0\" w:header=\"0\" w:footer=\"0\" w:gutter=\"0\"/></w:sectPr>" else ""
            z(zo, "word/document.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" xmlns:r=\"$R\" " +
                "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\"><w:body>$body$lastSect</w:body></w:document>")
            z(zo, "word/_rels/document.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">$docRels</Relationships>")
            z(zo, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Default Extension=\"jpeg\" ContentType=\"image/jpeg\"/>" +
                "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>")
            z(zo, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"$RT/officeDocument\" Target=\"word/document.xml\"/></Relationships>")
        }
        return Result(geoms.size, 0)
    }

    private fun rels(vararg r: Pair<String, String>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        r.forEachIndexed { i, (t, target) -> append("<Relationship Id=\"rId${i + 1}\" Type=\"$t\" Target=\"$target\"/>") }
        append("</Relationships>")
    }

    private const val A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val P = "http://schemas.openxmlformats.org/presentationml/2006/main"
    private const val RT = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val TREE = "<p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree>"

    private val MASTER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:sldMaster xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\">" +
        "<p:cSld><p:bg><p:bgPr><a:solidFill><a:srgbClr val=\"FFFFFF\"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>$TREE</p:cSld>" +
        "<p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/>" +
        "<p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst><p:txStyles><p:titleStyle/><p:bodyStyle/><p:otherStyle/></p:txStyles></p:sldMaster>"

    private val LAYOUT = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><p:sldLayout xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\" type=\"blank\" preserve=\"1\">" +
        "<p:cSld name=\"Blank\">$TREE</p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"

    private fun clr(n: String, v: String) = "<a:$n><a:srgbClr val=\"$v\"/></a:$n>"
    private val FILL = "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>"
    private val LN = "<a:ln w=\"9525\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln>"
    private val THEME = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><a:theme xmlns:a=\"$A\" name=\"Signum\"><a:themeElements>" +
        "<a:clrScheme name=\"Signum\"><a:dk1><a:sysClr val=\"windowText\" lastClr=\"000000\"/></a:dk1><a:lt1><a:sysClr val=\"window\" lastClr=\"FFFFFF\"/></a:lt1>" +
        clr("dk2", "1F2A44") + clr("lt2", "EEECE1") + clr("accent1", "C9A227") + clr("accent2", "4F81BD") + clr("accent3", "9BBB59") + clr("accent4", "8064A2") +
        clr("accent5", "4BACC6") + clr("accent6", "F79646") + clr("hlink", "0563C1") + clr("folHlink", "954F72") + "</a:clrScheme>" +
        "<a:fontScheme name=\"Signum\"><a:majorFont><a:latin typeface=\"Arial\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:majorFont><a:minorFont><a:latin typeface=\"Arial\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:minorFont></a:fontScheme>" +
        "<a:fmtScheme name=\"Signum\"><a:fillStyleLst>$FILL$FILL$FILL</a:fillStyleLst><a:lnStyleLst>$LN$LN$LN</a:lnStyleLst>" +
        "<a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>" +
        "<a:bgFillStyleLst>$FILL$FILL$FILL</a:bgFillStyleLst></a:fmtScheme></a:themeElements><a:objectDefaults/><a:extraClrSchemeLst/></a:theme>"
}
