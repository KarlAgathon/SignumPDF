package io.github.karlagathon.signumpdf.data

import io.github.karlagathon.signumpdf.io.sha256
import io.github.karlagathon.signumpdf.io.writeDurably
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 1.5.2 (owner 22.12.2026: drafts and Trash must be encrypted): encrypted files at rest. Every file has its own random
 * AES-256 key, and only that small key is locked with the phone's Keystore key ([Crypto]), so large PDFs are written in
 * a stream and never held in memory. Each 1 MB block is AES-GCM with its number and an end mark as authenticated data:
 * a changed, reordered or cut-off file is refused, never opened half.
 *
 * Layout: MAGIC | keyLen(2) | locked key | blocks { length(4) | last(1) | ciphertext+tag }
 */
internal object Sealed {
    const val EXT = ".sealed"
    private val MAGIC = "SGNSEAL1".toByteArray()
    private const val BLOCK = 1 shl 20

    private fun cipher(mode: Int, key: ByteArray, n: Long, last: Boolean): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
        // the key is used for this one file only, so the block number is a safe, never repeated nonce
        init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, ByteBuffer.allocate(12).putInt(0).putLong(n).array()))
        updateAAD(MAGIC); updateAAD(ByteBuffer.allocate(9).putLong(n).put(if (last) 1 else 0).array())
    }

    private fun InputStream.fill(b: ByteArray): Int {
        var at = 0
        while (at < b.size) { val n = read(b, at, b.size - at); if (n < 0) break; at += n }
        return at
    }

    fun seal(src: InputStream, out: OutputStream, lock: (ByteArray) -> ByteArray = Crypto::localEncrypt) {
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val locked = lock(key)
        val o = DataOutputStream(out)
        o.write(MAGIC); o.writeShort(locked.size); o.write(locked)
        var now = ByteArray(BLOCK); var next = ByteArray(BLOCK)
        var n = src.fill(now)
        var i = 0L
        while (true) {
            val m = if (n == BLOCK) src.fill(next) else 0
            val last = m == 0
            val c = cipher(Cipher.ENCRYPT_MODE, key, i++, last).doFinal(now, 0, n)
            o.writeInt(c.size); o.writeByte(if (last) 1 else 0); o.write(c)
            if (last) break
            val t = now; now = next; next = t; n = m
        }
        o.flush(); key.fill(0)
    }

    fun unseal(src: InputStream, out: OutputStream, unlock: (ByteArray) -> ByteArray = Crypto::localDecrypt) {
        val d = DataInputStream(src)
        val magic = ByteArray(MAGIC.size).also { d.readFully(it) }
        if (!magic.contentEquals(MAGIC)) throw IOException("not a sealed file")
        val key = unlock(ByteArray(d.readUnsignedShort()).also { d.readFully(it) })
        var i = 0L
        while (true) {
            val size = d.readInt()
            if (size !in 16..BLOCK + 16) throw IOException("damaged block")
            val last = d.readByte().toInt() == 1
            val c = ByteArray(size).also { d.readFully(it) }
            out.write(cipher(Cipher.DECRYPT_MODE, key, i++, last).doFinal(c))
            if (last) break
        }
        if (d.read() >= 0) throw IOException("data after the end")
        out.flush(); key.fill(0)
    }

    fun isSealed(f: File): Boolean = runCatching {
        f.inputStream().use { s -> ByteArray(MAGIC.size).let { b -> s.fill(b) == b.size && b.contentEquals(MAGIC) } }
    }.getOrDefault(false)

    /**
     * Encrypts [src] into [dst] and then opens the result again and compares it with the original. True only when both
     * are identical; the caller removes the plain file only then. [src] is never changed here.
     */
    fun sealFile(src: File, dst: File, lock: (ByteArray) -> ByteArray = Crypto::localEncrypt, unlock: (ByteArray) -> ByteArray = Crypto::localDecrypt): Boolean {
        val ok = runCatching {
            dst.writeDurably { o -> src.inputStream().buffered().use { seal(it, o, lock) } }
            val md = java.security.MessageDigest.getInstance("SHA-256")
            val sink = object : OutputStream() {
                override fun write(b: Int) { md.update(b.toByte()) }
                override fun write(b: ByteArray, off: Int, len: Int) { md.update(b, off, len) }
            }
            dst.inputStream().buffered().use { unseal(it, sink, unlock) }
            md.digest().contentEquals(src.inputStream().use { it.sha256() })
        }.getOrDefault(false)
        if (!ok) runCatching { dst.delete() }
        return ok
    }

    /** decrypts into [dst] in one step: [dst] exists only when everything was correct */
    fun openFile(src: File, dst: File, unlock: (ByteArray) -> ByteArray = Crypto::localDecrypt) =
        dst.writeDurably { o -> src.inputStream().buffered().use { unseal(it, o, unlock) } }

    /** a small private file (draft list, Trash list); if the phone's Keystore refuses, it is kept readable rather than lost */
    fun writeSmall(f: File, bytes: ByteArray) {
        val data = runCatching { ByteArrayOutputStream().also { seal(ByteArrayInputStream(bytes), it) }.toByteArray() }.getOrDefault(bytes)
        f.writeDurably { it.write(data) }
    }

    /** reads both kinds: sealed by 1.5.2 and plain from older versions */
    fun readSmall(f: File): ByteArray {
        val raw = f.readBytes()
        if (raw.size < MAGIC.size || !raw.copyOf(MAGIC.size).contentEquals(MAGIC)) return raw
        return ByteArrayOutputStream().also { unseal(ByteArrayInputStream(raw), it) }.toByteArray()
    }

    /** encrypts everything in a folder nobody is working in; what cannot be encrypted stays as it is. Safe to repeat. */
    fun sealDir(dir: File, lock: (ByteArray) -> ByteArray = Crypto::localEncrypt, unlock: (ByteArray) -> ByteArray = Crypto::localDecrypt) {
        dir.walkTopDown().filter { it.isFile }.toList().forEach { f ->
            if (f.name.endsWith(EXT) || isSealed(f)) return@forEach
            if (f.name.endsWith(".json")) { runCatching { val b = f.readBytes(); writeSmall(f, b) }; return@forEach }
            if (sealFile(f, File(f.parentFile, f.name + EXT), lock, unlock)) f.delete()
        }
    }

    /** the way back before a draft is opened; throws when a file cannot be decrypted (nothing is removed then) */
    fun openDir(dir: File, unlock: (ByteArray) -> ByteArray = Crypto::localDecrypt) {
        dir.walkTopDown().filter { it.isFile && it.name.endsWith(EXT) }.toList().forEach { f ->
            openFile(f, File(f.parentFile, f.name.removeSuffix(EXT)), unlock)
            f.delete()
        }
    }
}
