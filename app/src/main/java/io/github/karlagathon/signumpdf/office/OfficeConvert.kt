package io.github.karlagathon.signumpdf.office

import java.io.File
import java.util.zip.ZipInputStream

/** Detects the real format by content (not by extension) and converts Office Open XML files to PDF. */
object OfficeConvert {
    enum class Kind { DOCX, XLSX, PPTX, LEGACY_BINARY, UNKNOWN }

    fun detect(f: File): Kind {
        val head = ByteArray(8)
        val n = f.inputStream().use { it.read(head) }
        if (n >= 8 && head[0] == 0xD0.toByte() && head[1] == 0xCF.toByte() && head[2] == 0x11.toByte() && head[3] == 0xE0.toByte()) return Kind.LEGACY_BINARY
        if (n < 2 || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) return Kind.UNKNOWN
        return runCatching {
            ZipInputStream(f.inputStream().buffered()).use { z ->
                var i = 0
                while (i++ < 400) {
                    val e = z.nextEntry ?: break
                    when (e.name.trimStart('/')) {
                        "word/document.xml" -> return Kind.DOCX
                        "xl/workbook.xml" -> return Kind.XLSX
                        "ppt/presentation.xml" -> return Kind.PPTX
                    }
                }
                Kind.UNKNOWN
            }
        }.getOrDefault(Kind.UNKNOWN)
    }

    fun toPdf(src: File, out: File): ConversionReport = when (detect(src)) {
        Kind.DOCX -> DocxToPdf.convert(src, out)
        Kind.XLSX -> XlsxToPdf.convert(src, out)
        Kind.PPTX -> PptxToPdf.convert(src, out)
        Kind.LEGACY_BINARY -> throw OfficeFormatException("legacy")
        Kind.UNKNOWN -> throw OfficeFormatException("unknown")
    }
}
