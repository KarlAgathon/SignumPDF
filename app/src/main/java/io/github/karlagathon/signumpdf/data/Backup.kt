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
    // device-only data is never in a backup: recents, positions, API key, drafts and the app lock (PIN verifier, lock state)
    private val skip = listOf("recents", "pos_", "perms_asked", "ai_key", "draft_", "app_lock", "lock_", "onboard_", "bk_last_", "bk_reminder_", "continue_hidden152", "continue_kept159", "lastread_")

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

    class UnsupportedBackup(msg: String) : Exception(msg)

    private class Parsed(
        val prefs: List<Pair<String, Any>>, val photo: ByteArray?, val myData: List<Pair<String, String>>,
        val sigs: List<Triple<String, Boolean, ByteArray>>, val certs: List<Triple<ByteArray, String, Boolean>>,
    )

    /** Decrypts AND fully validates a backup without touching anything. */
    private fun parse(data: ByteArray, password: CharArray): Parsed {
        val root = JSONObject(String(Crypto.openWithPassword(data, password)))
        if (root.optString("app") != "Signum PDF") throw UnsupportedBackup("not a Signum backup")
        if (root.optInt("v", 1) > 1) throw UnsupportedBackup("backup from a newer version")
        val pj = root.getJSONObject("prefs")
        val prefs = pj.keys().asSequence().filter { k -> skip.none { k.startsWith(it) } }.map { k ->
            val e = pj.getJSONObject(k)
            k to when (e.getString("t")) {
                "b" -> e.getBoolean("v"); "i" -> e.getInt("v"); "l" -> e.getLong("v"); "f" -> e.getDouble("v").toFloat(); "s" -> e.getString("v")
                "set" -> e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                else -> throw UnsupportedBackup("type")
            }
        }.toList()
        val photo = if (root.has("photo")) Base64.decode(root.getString("photo"), Base64.NO_WRAP) else null
        val md = root.optJSONArray("mydata") ?: JSONArray()
        val myData = (0 until md.length()).map { md.getJSONObject(it).let { o -> o.getString("k") to o.getString("v") } }
        val sa = root.optJSONArray("signatures") ?: JSONArray()
        val sigs = (0 until sa.length()).map { i -> sa.getJSONObject(i).let { o -> Triple(o.getString("n"), o.optBoolean("d"), Base64.decode(o.getString("png"), Base64.NO_WRAP)) } }
        val ca = root.optJSONArray("certs") ?: JSONArray()
        val certs = (0 until ca.length()).map { i -> ca.getJSONObject(i).let { o -> Triple(Base64.decode(o.getString("p12"), Base64.NO_WRAP), o.getString("pw"), o.optBoolean("s")) } }
        // every certificate must open with its password before anything is applied
        certs.forEach { (p12, pw, _) -> io.github.karlagathon.signumpdf.sign.SigningIdentity.fromP12(p12, pw.toCharArray()) }
        return Parsed(prefs, photo, myData, sigs, certs)
    }

    /** Checks password and file without changing anything (used by tests and before the confirmation). */
    fun check(data: ByteArray, password: CharArray) { parse(data, password) }

    /**
     * Throws [Crypto.WrongPassword] for a wrong password or a damaged file, [UnsupportedBackup] for other files.
     * Atomic: the backup is decrypted and validated completely first; if applying fails half way, the previous
     * settings, profile photo, my data, signatures and certificates are put back.
     */
    /**
     * beta.26 (1.4.7 Restore): [replace] = the backup replaces signatures, certificates and My data; otherwise it
     * is added to what is on the phone. Old items are removed only after everything from the backup was stored.
     */
    fun restore(ctx: Context, data: ByteArray, password: CharArray, replace: Boolean = false): Restored {
        val p = parse(data, password)
        val sp = ctx.getSharedPreferences("signum", Context.MODE_PRIVATE)
        val oldPrefs = HashMap(sp.all)
        val photoFile = File(ctx.filesDir, "profile.jpg")
        val oldPhoto = if (photoFile.exists()) photoFile.readBytes() else null
        val oldMyData = MyData.items.toList()
        val addedSigs = ArrayList<String>(); val addedCerts = ArrayList<String>()
        try {
            val ed = sp.edit()
            p.prefs.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                when (v) { is Boolean -> ed.putBoolean(k, v); is Int -> ed.putInt(k, v); is Long -> ed.putLong(k, v); is Float -> ed.putFloat(k, v); is String -> ed.putString(k, v); is Set<*> -> ed.putStringSet(k, v as Set<String>) }
            }
            if (p.photo != null) { photoFile.writeBytes(p.photo); ed.putString("p_photo", photoFile.absolutePath) }
            if (!ed.commit()) error("prefs")
            Prefs.init(ctx)
            MyData.put(if (replace) p.myData else (oldMyData + p.myData.filter { it !in oldMyData }))
            val oldSigs = SignatureVault.items.map { it.id }
            val oldCerts = CertStore.items.map { it.id }
            for ((n, def, png) in p.sigs) {
                if (!replace && SignatureVault.items.any { it.name == n }) continue
                val sg = SignatureVault.addPng(n, png); addedSigs += sg.id
                if (def) SignatureVault.setDefault(sg.id)
            }
            for ((p12, pw, self) in p.certs) addedCerts += CertStore.add(p12, pw.toCharArray(), self).id
            if (replace) {
                oldSigs.forEach { runCatching { SignatureVault.delete(it) } }
                oldCerts.forEach { runCatching { CertStore.delete(it) } }
            }
        } catch (e: Throwable) {
            // roll back to exactly what was there before
            runCatching {
                val ed = sp.edit().clear()
                oldPrefs.forEach { (k, v) ->
                    @Suppress("UNCHECKED_CAST")
                    when (v) { is Boolean -> ed.putBoolean(k, v); is Int -> ed.putInt(k, v); is Long -> ed.putLong(k, v); is Float -> ed.putFloat(k, v); is String -> ed.putString(k, v); is Set<*> -> ed.putStringSet(k, v as Set<String>) }
                }
                ed.commit(); Prefs.init(ctx)
            }
            runCatching { if (oldPhoto != null) photoFile.writeBytes(oldPhoto) else if (p.photo != null) photoFile.delete() }
            runCatching { MyData.put(oldMyData) }
            addedSigs.forEach { runCatching { SignatureVault.delete(it) } }
            addedCerts.forEach { runCatching { CertStore.delete(it) } }
            throw e
        }
        return Restored(p.prefs.size, addedSigs.size, addedCerts.size, p.myData.size)
    }
}
