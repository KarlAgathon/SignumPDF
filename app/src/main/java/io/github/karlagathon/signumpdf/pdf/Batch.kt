package io.github.karlagathon.signumpdf.pdf

import java.io.File

/** Runs one operation over many files. A failure on one file never stops the others. */
object Batch {
    data class Item(val name: String, val file: File)
    data class Result(val name: String, val out: File?, val error: String?) { val ok get() = out != null }

    suspend fun run(
        items: List<Item>, outDir: File, suffix: String,
        progress: suspend (Int, Int, String) -> Unit = { _, _, _ -> },
        op: suspend (src: File, out: File) -> Unit,
    ): List<Result> {
        outDir.mkdirs()
        val res = ArrayList<Result>()
        items.forEachIndexed { i, it ->
            progress(i, items.size, it.name)
            val base = it.name.substringBeforeLast('.')
            val out = File(outDir, "$base-$suffix.pdf")
            res += try {
                op(it.file, out)
                // every result must open again with the engine and keep its pages
                PdfEngine.withDoc(out) { d -> require(d.numberOfPages > 0) }
                Result(it.name, out, null)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                out.delete()
                Result(it.name, null, when (e) { is PdfPasswordException -> "password"; else -> e.message ?: e.javaClass.simpleName })
            }
        }
        return res
    }
}
