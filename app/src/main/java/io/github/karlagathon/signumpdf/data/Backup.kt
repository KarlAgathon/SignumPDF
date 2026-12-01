package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.util.Base64
import io.github.karlagathon.signumpdf.sign.CertStore
import io.github.karlagathon.signumpdf.sign.SignatureVault
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * A backup file with everything personal (settings, bottom bar, profile and photo, my data, signatures,
 * signing certificates). The whole file is encrypted with the user's backup password (see [Crypto.withPassword]);
 * without the right password nothing in it can be read. Recent-document links are device specific and not included.
 */
object Backup {
    private val skip = listOf("recents", "pos_", "perms_asked", "ai_key", "draft_")

    fun create(ctx: Context, password: CharArray): ByteArray {
        val root = JSONObject().put("app", "Signum PDF").put("v", 1).put("time", System.currentTimeMillis())
        val sp = ctx.getSharedPreferences("signum", Context.MODE_PRIVATE)
        val prefs = JSONObject()
        sp.all.forEach { (k, v) ->
            if (skip.any { k.startsWith(it) }) return@forEach
            val e = JSONObject()
            when (v) {
                is Boolean -> e.put("t", "b").put("v", v)
                is Int -> e.put("t", "i").put("v", v)
                is Long -> e.put("t", "l").put("v", v)
                is Float -> e.put("t", "f").put("v", v.toDouble())
                is String -> e.put("t", "s").put("v", v)
                is Set<*> -> e.put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                else -> return@forEach
            }
            prefs.put(k, e)
        }
        root.put("prefs", prefs)
        Prefs.profilePhoto?.let { p -> runCatching { root.put("photo", Base64.encodeToString(File(p).readBytes(), Base64.NO_WRAP)) } }
        root.put("mydata", MyData.json())
        root.put("signatures", JSONArray().also { a ->
            SignatureVault.items.forEach { s -> SignatureVault.pngBytes(s.id)?.let { png -> a.put(JSONObject().put("n", s.name).put("d", s.isDefault).put("png", Base64.encodeToString(png, Base64.NO_WRAP))) } }
        })
        root.put("certs", JSONArray().also { a ->
            CertStore.items.forEach { c -> runCatching { CertStore.export(c.id) }.getOrNull()?.let { (p12, pw) -> a.put(JSONObject().put("p12", Base64.encodeToString(p12, Base64.NO_WRAP)).put("pw", pw).put("s", c.selfMade)) } }
        })
        return Crypto.withPassword(root.toString().toByteArray(), password)
    }

    data class Restored(val settings: Int, val signatures: Int, val certificates: Int, val myData: Int)

    /** Throws [Crypto.WrongPassword] for a wrong password or a damaged file; nothing is changed then. */
    fun restore(ctx: Context, data: ByteArray, password: CharArray): Restored {
        val root = JSONObject(String(Crypto.openWithPassword(data, password)))
        require(root.optString("app") == "Signum PDF") { "not a Signum backup" }
        val prefs = root.getJSONObject("prefs")
        val ed = ctx.getSharedPreferences("signum", Context.MODE_PRIVATE).edit()
        prefs.keys().forEach { k ->
            val e = prefs.getJSONObject(k)
            when (e.getString("t")) {
                "b" -> ed.putBoolean(k, e.getBoolean("v")); "i" -> ed.putInt(k, e.getInt("v")); "l" -> ed.putLong(k, e.getLong("v"))
                "f" -> ed.putFloat(k, e.getDouble("v").toFloat()); "s" -> ed.putString(k, e.getString("v"))
                "set" -> ed.putStringSet(k, e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
            }
        }
        if (root.has("photo")) {
            val f = File(ctx.filesDir, "profile.jpg"); f.writeBytes(Base64.decode(root.getString("photo"), Base64.NO_WRAP))
            ed.putString("p_photo", f.absolutePath)
        }
        ed.commit()
        Prefs.init(ctx)
        val md = root.optJSONArray("mydata") ?: JSONArray()
        MyData.put((0 until md.length()).map { md.getJSONObject(it).let { o -> o.getString("k") to o.getString("v") } })
        var sigs = 0
        root.optJSONArray("signatures")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                if (SignatureVault.items.any { it.name == o.getString("n") }) continue
                val s = SignatureVault.addPng(o.getString("n"), Base64.decode(o.getString("png"), Base64.NO_WRAP)); sigs++
                if (o.optBoolean("d")) SignatureVault.setDefault(s.id)
            }
        }
        var certs = 0
        root.optJSONArray("certs")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                runCatching { CertStore.add(Base64.decode(o.getString("p12"), Base64.NO_WRAP), o.getString("pw").toCharArray(), o.optBoolean("s")) }.onSuccess { certs++ }
            }
        }
        return Restored(prefs.length(), sigs, certs, md.length())
    }
}
