package io.github.karlagathon.signumpdf.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Fixed fields of "My personal data" (1.2.2). Stored with the free label/value rows in the same encrypted file;
 * a structured field is a row whose label is [MyData.FIELD_PREFIX] + [key], so backups and older versions keep
 * working and nothing of the legacy rows is lost.
 */
enum class PersonalField(val key: String, val label: Int) {
    FIRST_NAME("first_name", io.github.karlagathon.signumpdf.R.string.pd_first_name),
    LAST_NAME("last_name", io.github.karlagathon.signumpdf.R.string.pd_last_name),
    BIRTH_DATE("birth_date", io.github.karlagathon.signumpdf.R.string.pd_birth_date),
    BIRTH_PLACE("birth_place", io.github.karlagathon.signumpdf.R.string.pd_birth_place),
    STREET("street", io.github.karlagathon.signumpdf.R.string.pd_street),
    HOUSE_NUMBER("house_number", io.github.karlagathon.signumpdf.R.string.pd_house_number),
    POSTAL_CODE("postal_code", io.github.karlagathon.signumpdf.R.string.pd_postal_code),
    CITY("city", io.github.karlagathon.signumpdf.R.string.pd_city),
    COUNTRY("country", io.github.karlagathon.signumpdf.R.string.pd_country),
    PHONE("phone", io.github.karlagathon.signumpdf.R.string.pd_phone),
    EMAIL("email", io.github.karlagathon.signumpdf.R.string.pd_email),
    VEHICLE("vehicle_plate", io.github.karlagathon.signumpdf.R.string.pd_vehicle);

    companion object {
        fun ofLabel(label: String): PersonalField? =
            if (!label.startsWith(MyData.FIELD_PREFIX)) null
            else entries.firstOrNull { MyData.FIELD_PREFIX + it.key == label }
    }
}

/** "My data" for quick form filling: stored only on the phone, encrypted with the Keystore key. */
object MyData {
    const val FIELD_PREFIX = "@@"
    private lateinit var file: File
    var items by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    /** the saved file exists but could not be decrypted (e.g. the Keystore key was invalidated); it was kept aside */
    var unreadable by mutableStateOf(false)
        private set

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "mydata.bin")
        if (!file.isFile) { items = emptyList(); return }
        val read = runCatching {
            val a = JSONArray(String(Crypto.localDecrypt(file.readBytes())))
            (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("k") to o.getString("v") } }
        }
        items = read.getOrDefault(emptyList())
        if (read.isFailure) {
            // never silently overwrite data we could not read: keep the old file aside
            unreadable = true
            runCatching { file.renameTo(File(ctx.filesDir, "mydata.unreadable.${System.currentTimeMillis()}.bin")) }
        }
    }

    fun put(list: List<Pair<String, String>>) {
        items = list.filter { it.first.isNotBlank() || it.second.isNotBlank() }
        val a = JSONArray(); items.forEach { a.put(JSONObject().put("k", it.first).put("v", it.second)) }
        file.writeBytes(Crypto.localEncrypt(a.toString().toByteArray()))
        unreadable = false
    }

    fun field(f: PersonalField): String = items.firstOrNull { it.first == FIELD_PREFIX + f.key }?.second.orEmpty()

    fun fields(): Map<PersonalField, String> = PersonalField.entries.associateWith { field(it) }

    /** free rows (also the rows of older versions) */
    fun custom(): List<Pair<String, String>> = items.filterNot { it.first.startsWith(FIELD_PREFIX) }

    fun save(fields: Map<PersonalField, String>, custom: List<Pair<String, String>>) {
        put(PersonalField.entries.mapNotNull { f -> fields[f]?.trim()?.takeIf { it.isNotEmpty() }?.let { FIELD_PREFIX + f.key to it } } +
            custom.map { it.first.trim() to it.second.trim() })
    }

    /** removes every value from the phone */
    fun deleteAll() {
        items = emptyList()
        runCatching { file.delete() }
        unreadable = false
    }

    /** rows with readable labels (structured fields get their translated name) for chips and form matching */
    fun displayItems(label: (Int) -> String): List<Pair<String, String>> =
        items.map { (k, v) -> (PersonalField.ofLabel(k)?.let { label(it.label) } ?: k) to v }

    fun json(): JSONArray = JSONArray().also { a -> items.forEach { a.put(JSONObject().put("k", it.first).put("v", it.second)) } }
}
