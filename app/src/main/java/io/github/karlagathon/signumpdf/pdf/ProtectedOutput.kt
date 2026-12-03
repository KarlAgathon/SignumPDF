package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.cos.*
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.*
import io.github.karlagathon.signumpdf.data.ProtectionUnavailable
import java.io.File

/**
 * Reuse the authenticated PDFBox AES-256 writer and its original Standard encryption dictionary.
 * Passwords, credential salts, wrapped keys and permission bits are never regenerated.
 * Other crypt-filter configurations require an explicit owner-authorized re-protection operation.
 */
internal object ProtectedOutput {
    fun write(original: File, current: File, out: File, password: String?) {
        PdfEngine.withDoc(original, password) { source ->
            val encryption = source.encryption ?: throw ProtectionUnavailable()
            val std = COSName.getPDFName("StdCF")
            val dict = encryption.cosObject
            if (encryption.filter != "Standard" || encryption.revision !in 5..6 ||
                encryption.length != 256 || !encryption.isEncryptMetaData ||
                dict.getCOSName(COSName.STM_F) != std || dict.getCOSName(COSName.STR_F) != std ||
                encryption.stdCryptFilterDictionary?.cryptFilterMethod?.name != "AESV3" ||
                dict.containsKey(COSName.getPDFName("EFF"))) throw ProtectionUnavailable()
            val id = source.document.documentID ?: throw ProtectionUnavailable()
            val originalHandler = encryption.securityHandler
            PdfEngine.withDoc(current) { destination ->
                val samePolicy = PDEncryption(COSDictionary(dict))
                samePolicy.securityHandler = object : SecurityHandler() {
                    override fun hasProtectionPolicy() = true
                    override fun prepareDocumentForEncryption(document: PDDocument) {
                        document.document.encryptionDictionary = samePolicy.cosObject
                    }
                    override fun prepareForDecryption(e: PDEncryption, id: COSArray, material: DecryptionMaterial) =
                        throw UnsupportedOperationException()
                    override fun encryptStream(stream: COSStream, number: Long, generation: Int) =
                        originalHandler.encryptStream(stream, number, generation)
                    override fun encryptString(string: COSString, number: Long, generation: Int) =
                        originalHandler.encryptString(string, number, generation)
                }
                destination.document.documentID = id
                destination.setEncryptionDictionary(samePolicy)
                PdfEngine.saveVerified(destination, out, password = password)
            }
            PdfEngine.withDoc(out, password) { verified ->
                val result = verified.encryption ?: throw ProtectionUnavailable()
                check(result.permissions == encryption.permissions && result.revision == encryption.revision)
                check(result.ownerKey.contentEquals(encryption.ownerKey) && result.userKey.contentEquals(encryption.userKey))
                check(result.perms.contentEquals(encryption.perms))
            }
        }
    }
}
