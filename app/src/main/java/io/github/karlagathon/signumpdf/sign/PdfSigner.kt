package io.github.karlagathon.signumpdf.sign

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.PDSignature
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.cms.CMSProcessableByteArray
import org.bouncycastle.cms.CMSSignedData
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Calendar
import java.util.Date

/** A certificate with its private key, as kept in a PKCS#12 (.p12/.pfx) file. */
class SigningIdentity(val key: PrivateKey, val chain: List<X509Certificate>) {
    val cert get() = chain.first()
    val commonName: String get() = runCatching {
        X500Name(cert.subjectX500Principal.name).getRDNs(org.bouncycastle.asn1.x500.style.BCStyle.CN).firstOrNull()?.first?.value?.toString()
    }.getOrNull() ?: cert.subjectX500Principal.name

    companion object {
        fun fromP12(bytes: ByteArray, password: CharArray): SigningIdentity {
            val ks = KeyStore.getInstance("PKCS12"); ks.load(ByteArrayInputStream(bytes), password)
            val alias = ks.aliases().toList().first { ks.isKeyEntry(it) }
            val key = ks.getKey(alias, password) as PrivateKey
            val chain = ks.getCertificateChain(alias).map { it as X509Certificate }
            return SigningIdentity(key, chain)
        }
    }
}

data class SigCheck(
    val signer: String, val date: Date?, val reason: String?, val valid: Boolean, val coversWholeFile: Boolean,
    val selfSigned: Boolean, val certValidNow: Boolean, val error: String? = null,
)

/**
 * Certificate signatures (adbe.pkcs7.detached, SHA-256 with RSA): the file is signed as a whole and any later
 * change shows up when the signature is verified. Trust in the person behind a certificate comes from the
 * certificate issuer; a certificate made in Signum is self-signed.
 */
object PdfSigner {
    /** A new self-signed certificate (RSA 2048, 5 years) as PKCS#12 bytes protected by [password]. */
    fun createSelfSigned(name: String, email: String?, org: String?, password: CharArray, years: Int = 5): ByteArray {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048, SecureRandom()) }.generateKeyPair()
        val dn = buildString {
            append("CN=").append(name.replace(",", " "))
            if (!org.isNullOrBlank()) append(", O=").append(org.replace(",", " "))
            if (!email.isNullOrBlank()) append(", E=").append(email)
        }
        val now = Date()
        val until = Calendar.getInstance().apply { add(Calendar.YEAR, years) }.time
        val b = JcaX509v3CertificateBuilder(X500Name(dn), BigInteger(64, SecureRandom()), now, until, X500Name(dn), kp.public)
            .addExtension(Extension.basicConstraints, true, BasicConstraints(false))
            .addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.digitalSignature or KeyUsage.nonRepudiation))
        val cert = JcaX509CertificateConverter().getCertificate(b.build(JcaContentSignerBuilder("SHA256withRSA").build(kp.private)))
        val ks = KeyStore.getInstance("PKCS12"); ks.load(null, null)
        ks.setKeyEntry("signum", kp.private, password, arrayOf(cert))
        return ByteArrayOutputStream().also { ks.store(it, password) }.toByteArray()
    }

    private fun cms(content: ByteArray, id: SigningIdentity): ByteArray {
        val gen = CMSSignedDataGenerator()
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(id.key)
        gen.addSignerInfoGenerator(JcaSignerInfoGeneratorBuilder(JcaDigestCalculatorProviderBuilder().build()).build(signer, id.cert))
        gen.addCertificates(JcaCertStore(id.chain))
        return gen.generate(CMSProcessableByteArray(content), false).encoded
    }

    fun sign(src: File, out: File, id: SigningIdentity, reason: String?, location: String?, contact: String?) {
        PDDocument.load(src).use { doc ->
            require(!doc.isEncrypted) { "encrypted" }
            val sig = PDSignature().apply {
                setFilter(PDSignature.FILTER_ADOBE_PPKLITE)
                setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED)
                name = id.commonName
                if (!reason.isNullOrBlank()) this.reason = reason
                if (!location.isNullOrBlank()) this.location = location
                if (!contact.isNullOrBlank()) contactInfo = contact
                signDate = Calendar.getInstance()
            }
            val iface = SignatureInterface { input -> cms(input.readBytes(), id) }
            SignatureOptions().use { o ->
                o.preferredSignatureSize = 24_000
                doc.addSignature(sig, iface, o)
                out.outputStream().use { doc.saveIncremental(it) }
            }
        }
    }

    fun verify(file: File, password: String? = null): List<SigCheck> {
        val bytes = file.readBytes()
        return PDDocument.load(file, password.orEmpty()).use { doc ->
            doc.signatureDictionaries.map { sig ->
                runCatching {
                    val contents = sig.getContents(bytes)
                    val signed = sig.getSignedContent(bytes)
                    val cms = CMSSignedData(CMSProcessableByteArray(signed), contents)
                    val si = cms.signerInfos.signers.first()
                    @Suppress("UNCHECKED_CAST")
                    val holder = cms.certificates.getMatches(null).first { si.sid.match(it) } as X509CertificateHolder
                    val cert = JcaX509CertificateConverter().getCertificate(holder)
                    val ok = si.verify(JcaSimpleSignerInfoVerifierBuilder().build(holder))
                    val br = sig.byteRange
                    val whole = br.size == 4 && br[0] == 0 && (br[2].toLong() + br[3].toLong()) == bytes.size.toLong()
                    val now = Date()
                    SigCheck(sig.name ?: holder.subject.toString(),
                        sig.signDate?.time, sig.reason, ok, whole, cert.subjectX500Principal == cert.issuerX500Principal,
                        now.after(cert.notBefore) && now.before(cert.notAfter))
                }.getOrElse { e -> SigCheck(sig.name ?: "?", sig.signDate?.time, sig.reason, false, false, false, false, e.message) }
            }
        }
    }
}
