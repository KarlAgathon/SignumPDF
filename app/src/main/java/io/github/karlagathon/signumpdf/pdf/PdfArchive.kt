package io.github.karlagathon.signumpdf.pdf

import android.content.Context
import com.tom_roush.pdfbox.pdmodel.common.PDMetadata
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDOutputIntent
import java.io.File

/** Produces an internal candidate for independent validation. No user export calls this method. */
internal object PdfArchive {
    fun prepareCandidate(ctx: Context, source: File, staged: File) {
        require(source.canonicalFile != staged.canonicalFile && !staged.exists())
        try {
            PdfEngine.withDoc(source) { document ->
                val catalog = document.documentCatalog
                require(!document.isEncrypted && document.signatureDictionaries.isEmpty())
                require(catalog.metadata == null && catalog.outputIntents.isEmpty())
                document.version = 1.7f
                val output = ctx.assets.open("color/sRGB.icc").use { PDOutputIntent(document, it) }
                output.outputConditionIdentifier = "sRGB"
                output.registryName = "http://www.color.org"
                output.info = "sRGB"
                catalog.addOutputIntent(output)
                val xmp = """<?xpacket begin="${"\uFEFF"}" id="W5M0MpCehiHzreSzNTczkc9d"?>
                    <x:xmpmeta xmlns:x="adobe:ns:meta/">
                      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                        <rdf:Description rdf:about="" xmlns:pdfaid="http://www.aiim.org/pdfa/ns/id/">
                          <pdfaid:part>2</pdfaid:part><pdfaid:conformance>B</pdfaid:conformance>
                        </rdf:Description>
                      </rdf:RDF>
                    </x:xmpmeta>
                    <?xpacket end="w"?>""".trimIndent()
                catalog.metadata = PDMetadata(document).apply { importXMPMetadata(xmp.toByteArray(Charsets.UTF_8)) }
                PdfEngine.saveVerified(document, staged, document.numberOfPages)
            }
        } catch (failure: Throwable) {
            staged.delete()
            throw failure
        }
    }
}
