package io.github.karlagathon.signumpdf.scan

/** 1.5.9 (owner: "QR kod sa papira"): what a code says, read into something that can be shown. Pure (tested), offline; nothing is opened here. */
sealed interface Qr159 {
    val raw: String
    data class Web(override val raw: String, val url: String, val host: String, val rest: String) : Qr159
    /** the European payment code ("GiroCode", BCD) and the Serbian / Croatian ones are different; only the European one is taken apart */
    data class Pay(override val raw: String, val name: String, val iban: String, val amount: String?, val purpose: String?) : Qr159
    data class Wifi(override val raw: String, val name: String, val key: String?) : Qr159
    data class Mail(override val raw: String, val address: String) : Qr159
    data class Phone(override val raw: String, val number: String) : Qr159
    data class Contact(override val raw: String, val name: String, val lines: List<String>) : Qr159
    data class Words(override val raw: String) : Qr159

    companion object {
        fun of(text: String): Qr159 {
            val raw = text.trim('\uFEFF', '\u0000'); val t = raw.trim()
            pay(t)?.let { return it }
            when {
                Regex("""(?i)^https?://\S+$""").matches(t) -> return web(raw, t)
                Regex("""(?i)^www\.\S+\.\S+$""").matches(t) -> return web(raw, "https://$t")
                t.startsWith("mailto:", true) -> return Mail(raw, t.substring(7).substringBefore('?'))
                t.startsWith("MATMSG:", true) -> field(t, "TO")?.let { return Mail(raw, it) }
                t.startsWith("tel:", true) -> return Phone(raw, t.substring(4))
                t.startsWith("WIFI:", true) -> field(t.substring(5), "S")?.let { return Wifi(raw, it, field(t.substring(5), "P")?.takeIf(String::isNotEmpty)) }
                t.startsWith("BEGIN:VCARD", true) -> return card(raw, t)
                t.startsWith("MECARD:", true) -> field(t.substring(7), "N")?.let { n -> return Contact(raw, n.replace(',', ' ').trim(), listOfNotNull(field(t.substring(7), "TEL"), field(t.substring(7), "EMAIL"))) }
            }
            return Words(raw)
        }

        private fun web(raw: String, url: String): Web {
            val after = url.substringAfter("://"); val end = after.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) after.length else it }
            // "bank@evil" after the two slashes: what stands before the @ is not where it leads
            val host = after.substring(0, end).substringAfterLast('@').substringBefore(':')
            return Web(raw, url, host, after.substring(end))
        }

        private fun pay(t: String): Pay? {
            val l = t.split(Regex("\r\n|\n|\r"))
            if (l.size < 7 || l[0].trim() != "BCD" || l[3].trim() != "SCT") return null
            val iban = l[6].replace(" ", "")
            if (!io.github.karlagathon.signumpdf.pdf.Touch159.ibanValid(iban)) return null
            val amount = l.getOrNull(7)?.trim()?.takeIf { Regex("""^[A-Z]{3}\d+(\.\d{1,2})?$""").matches(it) }?.let { it.substring(3) + " " + it.take(3) }
            val why = (l.getOrNull(9)?.trim().orEmpty()).ifEmpty { l.getOrNull(10)?.trim().orEmpty() }.takeIf(String::isNotEmpty)
            return Pay(t, l[5].trim(), iban.chunked(4).joinToString(" "), amount, why)
        }

        /** "S:name;P:key;;" with \; \, \: \\ kept as signs */
        private fun field(t: String, key: String): String? {
            var i = 0
            while (i < t.length) {
                val sb = StringBuilder(); var colon = -1
                while (i < t.length && t[i] != ';') {
                    if (t[i] == '\\' && i + 1 < t.length) { sb.append(t[i + 1]); i += 2; continue }
                    if (t[i] == ':' && colon < 0) colon = sb.length
                    sb.append(t[i]); i++
                }
                i++
                if (colon > 0 && sb.substring(0, colon).equals(key, true)) return sb.substring(colon + 1)
            }
            return null
        }

        private fun card(raw: String, t: String): Contact {
            val l = t.split(Regex("\r\n|\n|\r"))
            fun all(k: String) = l.filter { it.substringBefore(':').substringBefore(';').equals(k, true) }.map { it.substringAfter(':').replace("\\,", ",").trim() }.filter(String::isNotEmpty)
            val name = all("FN").firstOrNull() ?: all("N").firstOrNull()?.split(';')?.filter(String::isNotBlank)?.reversed()?.joinToString(" ") ?: "?"
            return Contact(raw, name, all("ORG").map { it.trim(';') } + all("TEL") + all("EMAIL"))
        }
    }
}
