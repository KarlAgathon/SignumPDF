package io.github.karlagathon.signumpdf.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Saved form data ("templates") to fill the same form again; encrypted on the phone with the Keystore key. */
object FormTemplates {
    private fun dir(ctx: Context) = File(ctx.filesDir, "formdata").apply { mkdirs() }

    fun list(ctx: Context): List<String> = dir(ctx).listFiles()?.filter { it.name.endsWith(".bin") }?.sortedByDescending { it.lastModified() }?.map { it.name.removeSuffix(".bin") }.orEmpty()

    private fun safe(name: String) = name.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(60).ifEmpty { "form" }

    fun save(ctx: Context, name: String, values: Map<String, String>) {
        val o = JSONObject(); values.forEach { (k, v) -> o.put(k, v) }
        File(dir(ctx), safe(name) + ".bin").writeBytes(Crypto.localEncrypt(o.toString().toByteArray()))
    }

    fun load(ctx: Context, name: String): Map<String, String> = runCatching {
        val o = JSONObject(String(Crypto.localDecrypt(File(dir(ctx), safe(name) + ".bin").readBytes())))
        o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    fun delete(ctx: Context, name: String) { File(dir(ctx), safe(name) + ".bin").delete() }
}

/** Matches "My data" labels to form field names (Name, Vorname, Straße, PLZ, Telefon …). */
object MyDataMatch {
    private val SYN = listOf(
        setOf("name", "vollername", "fullname", "imeiprezime", "nachname", "surname", "lastname", "prezime"),
        setOf("vorname", "firstname", "givenname", "ime"),
        setOf("strasse", "straße", "street", "address", "adresse", "anschrift", "ulica", "hausnummer"),
        setOf("plz", "ort", "plzort", "plzundort", "plzstadt", "zip", "postcode", "city", "stadt", "wohnort", "grad", "postanskibroj"),
        setOf("telefon", "phone", "tel", "mobile", "handy", "mobil"),
        setOf("email", "mail", "emailadresse"),
        setOf("kennzeichen", "licenseplate", "kfz", "registarska", "registracija"),
        setOf("personalnummer", "staffnumber", "persnr", "mitarbeiternummer", "brojzaposlenog"),
        setOf("geburtsdatum", "dateofbirth", "birthdate", "geboren", "datumrodjenja", "datumrođenja"),
    )
    private fun norm(s: String) = s.lowercase().substringAfterLast('.').replace("ß", "ss").replace(Regex("[^\\p{L}\\p{N}]"), "")
    private fun group(s: String): Int {
        val n = norm(s)
        val exact = SYN.indexOfFirst { g -> g.any { n == it.replace("ß", "ss") } }
        if (exact >= 0) return exact
        // longest contained synonym wins ("vorname" contains "name", but "vorname" itself is the better hit)
        var best = -1; var len = 0
        SYN.forEachIndexed { i, g -> g.forEach { w0 -> val w = w0.replace("ß", "ss"); if (w.length >= 4 && n.contains(w) && w.length > len) { best = i; len = w.length } } }
        return best
    }

    fun fill(fieldNames: List<String>, data: List<Pair<String, String>>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (f in fieldNames) {
            val nf = norm(f); if (nf.isEmpty()) continue
            val gf = group(f)
            val hit = data.firstOrNull { (k, _) -> norm(k) == nf }
                ?: data.firstOrNull { (k, _) -> gf >= 0 && group(k) == gf }
                ?: data.firstOrNull { (k, _) -> norm(k).length >= 4 && (nf.contains(norm(k)) || norm(k).contains(nf)) }
            if (hit != null && hit.second.isNotBlank()) out[f] = hit.second
        }
        return out
    }
}
