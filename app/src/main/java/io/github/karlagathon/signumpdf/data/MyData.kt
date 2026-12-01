package io.github.karlagathon.signumpdf.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** "My data" for quick form filling: label/value pairs, stored only on the phone, encrypted with the Keystore key. */
object MyData {
    private lateinit var file: File
    var items by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "mydata.bin")
        items = runCatching {
            val a = JSONArray(String(Crypto.localDecrypt(file.readBytes())))
            (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("k") to o.getString("v") } }
        }.getOrDefault(emptyList())
    }

    fun put(list: List<Pair<String, String>>) {
        items = list.filter { it.first.isNotBlank() || it.second.isNotBlank() }
        val a = JSONArray(); items.forEach { a.put(JSONObject().put("k", it.first).put("v", it.second)) }
        file.writeBytes(Crypto.localEncrypt(a.toString().toByteArray()))
    }

    fun json(): JSONArray = JSONArray().also { a -> items.forEach { a.put(JSONObject().put("k", it.first).put("v", it.second)) } }
}
