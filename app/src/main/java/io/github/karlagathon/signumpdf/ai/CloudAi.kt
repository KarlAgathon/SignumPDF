package io.github.karlagathon.signumpdf.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * C: cloud summary with the user's OWN API key (Gemini, Claude or OpenAI). Only called after the user confirmed
 * that the document text is sent to that provider. The key is stored encrypted in the phone's keystore.
 */
object CloudAi {
    enum class Provider(val label: String) { GEMINI("Google Gemini"), CLAUDE("Anthropic Claude"), OPENAI("OpenAI") }

    class AiError(val code: Int, msg: String) : Exception(msg)

    private fun post(url: String, headers: Map<String, String>, body: JSONObject): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = 90000
            c.setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw AiError(code, runCatching { JSONObject(txt).optJSONObject("error")?.optString("message") }.getOrNull() ?: "HTTP $code")
            return JSONObject(txt)
        } finally { c.disconnect() }
    }

    suspend fun ask(p: Provider, key: String, prompt: String, maxTokens: Int = 700): String = withContext(Dispatchers.IO) {
        when (p) {
            Provider.GEMINI -> {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    .put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens))
                val r = post("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent", mapOf("x-goog-api-key" to key), body)
                r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").let { a ->
                    (0 until a.length()).joinToString("") { a.getJSONObject(it).optString("text") }
                }
            }
            Provider.CLAUDE -> {
                val body = JSONObject().put("model", "claude-haiku-4-5").put("max_tokens", maxTokens)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                val r = post("https://api.anthropic.com/v1/messages", mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"), body)
                r.getJSONArray("content").let { a -> (0 until a.length()).joinToString("") { a.getJSONObject(it).optString("text") } }
            }
            Provider.OPENAI -> {
                val body = JSONObject().put("model", "gpt-4o-mini").put("max_tokens", maxTokens)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                val r = post("https://api.openai.com/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body)
                r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
            }
        }.trim()
    }

    /** "Check key": a tiny request; true when the provider accepts the key */
    suspend fun check(p: Provider, key: String): Result<Unit> = runCatching { ask(p, key, "Reply with OK.", 5); Unit }

    fun summaryPrompt(text: String, language: String): String =
        "Summarize the following document in $language as 5-8 short bullet points. Keep names, dates, amounts and deadlines exact. " +
            "Do not add anything that is not in the text.\n\n---\n" + text.take(60000)
}
