package io.github.karlagathon.signumpdf.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.ui.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Copies a picked document into the app cache (the user's original is never modified). */
suspend fun copyTemp(uri: Uri, prefix: String = "in"): Pair<File, String> = withContext(Dispatchers.IO) {
    val ctx = App.appCtx
    val m = FileIO.meta(ctx, uri)
    val f = File(ctx.cacheDir, "tmp/${prefix}_${System.nanoTime()}_${FileIO.sanitize(m.name)}")
    FileIO.copyToFile(ctx, uri, f)
    f to m.name
}

/** Creates [name] inside a user-chosen folder (Storage Access Framework tree) and writes [file] there. */
fun writeIntoTree(tree: Uri, name: String, file: File, mime: String = "application/pdf"): Boolean = runCatching {
    val ctx = App.appCtx
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val doc = DocumentsContract.createDocument(ctx.contentResolver, parent, mime, name) ?: return false
    FileIO.writeToUri(ctx, file, doc)
    true
}.getOrDefault(false)

@Composable
fun PageThumb(renderer: PageRenderer?, page: Int, geom: PageGeom, widthPx: Int, modifier: Modifier = Modifier) {
    var bmp by remember(renderer, page) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(renderer, page) {
        val r = renderer ?: return@LaunchedEffect
        bmp = r.render(page, widthPx, (widthPx * geom.height / geom.width).roundToInt())
    }
    Box(modifier.background(Color.White)) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}
