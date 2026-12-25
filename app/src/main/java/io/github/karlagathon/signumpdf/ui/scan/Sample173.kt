package io.github.karlagathon.signumpdf.ui.scan

import android.content.Context
import android.content.Intent
import io.github.karlagathon.signumpdf.io.FileIO
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 1.7.3 (owner 25.12.2026: "so that you see what the problem is"): the photo of one page, where its corners were, which look it had and
 * what came out, in one ZIP that the person sends by hand. Nothing is sent by itself; identity documents are never offered.
 */
internal object Sample173 {
    fun allowed(page: ScanPage) = !page.kind.idDocument && page.back == null

    /** a JPEG without its labels (place, time, telephone): the picture itself is not touched. Pure (tested). */
    fun bare(jpeg: ByteArray): ByteArray {
        if (jpeg.size < 4 || jpeg[0] != 0xFF.toByte() || jpeg[1] != 0xD8.toByte()) return ByteArray(0)
        val out = ByteArrayOutputStream(jpeg.size); out.write(jpeg, 0, 2)
        var i = 2
        while (i + 4 <= jpeg.size && jpeg[i] == 0xFF.toByte()) {
            val marker = jpeg[i + 1].toInt() and 255
            if (marker == 0xDA) { out.write(jpeg, i, jpeg.size - i); return out.toByteArray() }
            val length = ((jpeg[i + 2].toInt() and 255) shl 8) or (jpeg[i + 3].toInt() and 255)
            if (length < 2 || i + 2 + length > jpeg.size) break
            // APP1..APP15 and comments carry the labels; APP0 and APP2 (colour) are part of how the picture looks
            if (marker != 0xFE && !(marker in 0xE1..0xEF && marker != 0xE2)) out.write(jpeg, i, length + 2)
            i += length + 2
        }
        return ByteArray(0)
    }

    /** blocking: call away from the main thread */
    fun write(ctx: Context, page: ScanPage): File {
        check(allowed(page))
        val dir = File(ctx.cacheDir, "diagnostic-reports").apply { mkdirs() }
        dir.listFiles { f -> f.name.startsWith("SIGNUM-SAMPLE") }?.forEach { it.delete() }
        val zip = File(dir, "SIGNUM-SAMPLE_${System.currentTimeMillis()}.zip")
        val photo = bare(page.file.readBytes()); check(photo.isNotEmpty())
        val turned = runCatching { android.media.ExifInterface(page.file.absolutePath).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
        val result = checkNotNull(renderScanPage(page, 2600))
        ZipOutputStream(zip.outputStream()).use { z ->
            fun entry(name: String, write: () -> Unit) { z.putNextEntry(ZipEntry(name)); write(); z.closeEntry() }
            entry("original.jpg") { z.write(photo) }
            entry("result.jpg") { result.bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, z) }
            entry("page.txt") { z.write(("filter=${page.filter.name}\nkind=${page.kind.name}\ncrop=${page.crop.joinToString(",")}\n" +
                "rotation=${page.rotation}\nrecipe=${page.recipe}\nexif_orientation=$turned\nversion=${io.github.karlagathon.signumpdf.BuildConfig.VERSION_NAME}\n").toByteArray()) }
        }
        result.bitmap.recycle()
        return zip
    }

    fun share(ctx: Context, zip: File) {
        val send = Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, FileIO.shareUri(ctx, zip))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
