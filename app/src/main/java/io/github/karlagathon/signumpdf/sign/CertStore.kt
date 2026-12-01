package io.github.karlagathon.signumpdf.sign

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.data.Crypto
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class StoredCert(val id: String, val name: String, val selfMade: Boolean, val validTo: Long)

/**
 * Signing certificates on this phone: imported .p12/.pfx files or certificates made in Signum. Each file is kept
 * in app storage encrypted with the Keystore key; its password is kept encrypted too, so signing is one tap.
 */
object CertStore {
    private lateinit var dir: File
    var items by mutableStateOf<List<StoredCert>>(emptyList())
        private set

    fun init(ctx: Context) {
        dir = File(ctx.filesDir, "certs").apply { mkdirs() }
        items = runCatching {
            val a = JSONArray(String(Crypto.localDecrypt(File(dir, "index.bin").readBytes())))
            (0 until a.length()).map { a.getJSONObject(it).let { o -> StoredCert(o.getString("id"), o.getString("n"), o.optBoolean("s"), o.optLong("t")) } }
        }.getOrDefault(emptyList())
    }

    private fun save() {
        val a = JSONArray(); items.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("s", it.selfMade).put("t", it.validTo)) }
        File(dir, "index.bin").writeBytes(Crypto.localEncrypt(a.toString().toByteArray()))
    }

    /** Checks the file and password, then stores both. */
    fun add(p12: ByteArray, password: CharArray, selfMade: Boolean): StoredCert {
        val id0 = SigningIdentity.fromP12(p12, password)
        val id = UUID.randomUUID().toString().take(10)
        val payload = JSONObject().put("p12", Base64.encodeToString(p12, Base64.NO_WRAP)).put("pw", String(password))
        File(dir, "$id.bin").writeBytes(Crypto.localEncrypt(payload.toString().toByteArray()))
        val sc = StoredCert(id, id0.commonName, selfMade, id0.cert.notAfter.time)
        items = items + sc; save(); return sc
    }

    fun identity(id: String): SigningIdentity {
        val o = JSONObject(String(Crypto.localDecrypt(File(dir, "$id.bin").readBytes())))
        return SigningIdentity.fromP12(Base64.decode(o.getString("p12"), Base64.NO_WRAP), o.getString("pw").toCharArray())
    }

    /** raw p12 + password for the password-protected backup */
    fun export(id: String): Pair<ByteArray, String> {
        val o = JSONObject(String(Crypto.localDecrypt(File(dir, "$id.bin").readBytes())))
        return Base64.decode(o.getString("p12"), Base64.NO_WRAP) to o.getString("pw")
    }

    fun delete(id: String) { File(dir, "$id.bin").delete(); items = items.filter { it.id != id }; save() }
}
