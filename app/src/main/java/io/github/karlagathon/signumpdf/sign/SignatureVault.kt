package io.github.karlagathon.signumpdf.sign

import io.github.karlagathon.signumpdf.io.replaceDurably
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** [kind]: how it was made (draw / scan / extract / type / import; "" for signatures from before 1.2.4) */
data class SavedSignature(val id: String, val name: String, val w: Int, val h: Int, val isDefault: Boolean, val kind: String = "",
                          /** beta.26 (1.4.5): whose signature it is ("" = the user) */
                          val owner: String = "")

/**
 * Reusable handwritten signatures. PNG bytes (alpha kept, original quality) are stored in app-private storage,
 * encrypted with AES-256-GCM under a key held by Android Keystore. Never backed up, never logged, never synced.
 */
object SignatureVault {
    private const val ALIAS = "signum_signature_vault_v1"
    private lateinit var dir: File
    var items by mutableStateOf<List<SavedSignature>>(emptyList())
        private set
    private val cache = object : android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    private fun encryptedSource(ref: String): File {
        if (!ref.startsWith("placed:")) {
            require(ref.matches(Regex("[A-Za-z0-9-]+")))
            return File(dir, "$ref.bin")
        }
        val parts = ref.split(':')
        require(parts.size == 3 && parts.drop(1).all { it.matches(Regex("[A-Za-z0-9-]+")) })
        return File(dir.parentFile, "drafts/${parts[1]}/sig_${parts[2]}.bin")
    }

    /** Keep the encrypted bytes with the document for its complete undo/recovery lifetime. */
    fun place(ref: String, sessionDir: File): String {
        val token = ref.substringAfterLast(':')
        val targetRef = "placed:${sessionDir.name}:$token"
        val target = encryptedSource(targetRef)
        require(target.parentFile.canonicalFile == sessionDir.canonicalFile)
        if (!target.isFile) {
            val bytes = encryptedSource(ref).readBytes()
            require(decrypt(bytes).isNotEmpty())
            target.replaceDurably(bytes)
        }
        return targetRef
    }

    fun init(ctx: Context) {
        dir = File(ctx.filesDir, "signatures").apply { mkdirs() }
        items = readIndex()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return g.generateKey()
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key())
        val iv = c.iv; val body = c.doFinal(plain)
        return byteArrayOf(iv.size.toByte()) + iv + body
    }

    private fun decrypt(data: ByteArray): ByteArray {
        val n = data[0].toInt()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 1, n))
        return c.doFinal(data, 1 + n, data.size - 1 - n)
    }

    private fun readIndex(): List<SavedSignature> = runCatching {
        val a = JSONArray(File(dir, "index.json").readText())
        (0 until a.length()).map { val o = a.getJSONObject(it); SavedSignature(o.getString("id"), o.getString("n"), o.getInt("w"), o.getInt("h"), o.optBoolean("d"), o.optString("k"), o.optString("o")) }
    }.getOrDefault(emptyList())

    private fun writeIndex(list: List<SavedSignature>) {
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("w", it.w).put("h", it.h).put("d", it.isDefault).put("k", it.kind).put("o", it.owner)) }
        File(dir, "index.json").replaceDurably(a.toString().toByteArray())
        items = list
    }

    /** Stores PNG bytes as they are (an existing transparent PNG is never altered). Written atomically. */
    fun addPng(name: String, png: ByteArray, kind: String = "import", vector: String? = null): SavedSignature {
        val bmp = BitmapFactory.decodeByteArray(png, 0, png.size) ?: error("not an image")
        val id = UUID.randomUUID().toString().take(10)
        File(dir, "$id.bin").replaceDurably(encrypt(png))
        if (vector != null) File(dir, "$id.vec").replaceDurably(encrypt(vector.toByteArray()))
        val s = SavedSignature(id, name, bmp.width, bmp.height, items.none { it.owner == owner }, kind, owner)
        writeIndex(items + s)
        return s
    }

    fun addBitmap(name: String, bmp: Bitmap, kind: String = "import", vector: String? = null): SavedSignature =
        addPng(name, png(bmp), kind, vector)

    private fun png(bmp: Bitmap): ByteArray { val bos = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.PNG, 100, bos); return bos.toByteArray() }

    /** 1.2.4: the editable strokes of a drawn signature (encrypted like the picture), null for other kinds */
    fun vector(id: String): String? = runCatching { String(decrypt(File(dir, "$id.vec").readBytes())) }.getOrNull()

    /** Replaces the picture (and strokes) of an existing signature after editing; name and default stay. */
    fun replace(id: String, bmp: Bitmap, vector: String? = null) {
        val old = items.firstOrNull { it.id == id } ?: error("no signature")
        File(dir, "$id.bin").replaceDurably(encrypt(png(bmp)))
        if (vector != null) File(dir, "$id.vec").replaceDurably(encrypt(vector.toByteArray())) else File(dir, "$id.vec").delete()
        cache.remove(id)
        writeIndex(items.map { if (it.id == id) old.copy(w = bmp.width, h = bmp.height) else it })
    }

    fun duplicate(id: String, name: String): SavedSignature? {
        val s = items.firstOrNull { it.id == id } ?: return null
        val bytes = pngBytes(id) ?: return null
        return addPng(name, bytes, s.kind, vector(id))
    }

    fun loadBitmap(id: String): Bitmap? = cache.get(id) ?: runCatching {
        val bytes = decrypt(encryptedSource(id).readBytes())
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()?.also { cache.put(id, it) }

    /** beta.26 (1.4.5): new signatures are made for this person ("" = the user) */
    var owner by mutableStateOf("")
    fun setOwner(id: String, person: String) = writeIndex(items.map { if (it.id == id) it.copy(owner = person) else it })

    fun rename(id: String, name: String) = writeIndex(items.map { if (it.id == id) it.copy(name = name) else it })
    /** one default signature per person (beta.26) */
    fun setDefault(id: String) {
        val who = items.firstOrNull { it.id == id }?.owner ?: return
        writeIndex(items.map { if (it.owner == who) it.copy(isDefault = it.id == id) else it })
    }
    fun delete(id: String) {
        File(dir, "$id.bin").delete(); File(dir, "$id.vec").delete(); cache.remove(id)
        val rest = items.filter { it.id != id }
        writeIndex(if (rest.isNotEmpty() && rest.none { it.isDefault }) rest.mapIndexed { i, s -> s.copy(isDefault = i == 0) } else rest)
    }
    fun clearCache() = cache.evictAll()

    /** decrypted PNG of a saved signature (for the password-encrypted backup) */
    fun pngBytes(id: String): ByteArray? = runCatching { decrypt(File(dir, "$id.bin").readBytes()) }.getOrNull()

    // -------------------------------------------------- optional helpers for photos of a signature (explicit opt-in)

    /** Makes near-white pixels transparent (soft edge) and keeps ink colour. Returns a new bitmap; input untouched. */
    fun removeBackground(src: Bitmap, threshold: Int): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]
            val lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
            val a = when {
                lum >= threshold -> 0
                lum <= threshold - 60 -> 255
                else -> ((threshold - lum) * 255 / 60)
            }
            px[i] = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Crops to the non-transparent content with a small margin. */
    fun trim(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        var l = w; var t = h; var r = -1; var b = -1
        for (y in 0 until h) for (x in 0 until w) if (Color.alpha(px[y * w + x]) > 16) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y }
        if (r < l || b < t) return src
        val m = 6
        l = (l - m).coerceAtLeast(0); t = (t - m).coerceAtLeast(0); r = (r + m).coerceAtMost(w - 1); b = (b + m).coerceAtMost(h - 1)
        return Bitmap.createBitmap(src, l, t, r - l + 1, b - t + 1)
    }
}
