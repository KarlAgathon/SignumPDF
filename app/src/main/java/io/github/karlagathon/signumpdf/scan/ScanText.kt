package io.github.karlagathon.signumpdf.scan

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Contact details read from a business card. */
data class CardContact(
    val name: String = "", val company: String = "", val title: String = "",
    val phones: List<String> = emptyList(), val emails: List<String> = emptyList(),
    val website: String = "", val address: String = "",
) {
    fun isEmpty() = name.isBlank() && company.isBlank() && phones.isEmpty() && emails.isEmpty() && website.isBlank()

    /** vCard 3.0 text (for "Save as contact" and sharing). */
    fun vcard(): String = buildString {
        append("BEGIN:VCARD\nVERSION:3.0\n")
        if (name.isNotBlank()) {
            val parts = name.trim().split(Regex("\\s+"))
            append("N:${parts.drop(1).joinToString(" ").ifEmpty { "" }};${parts.first()};;;\nFN:$name\n")
        }
        if (company.isNotBlank()) append("ORG:$company\n")
        if (title.isNotBlank()) append("TITLE:$title\n")
        phones.forEach { append("TEL;TYPE=WORK,VOICE:$it\n") }
        emails.forEach { append("EMAIL;TYPE=WORK:$it\n") }
        if (website.isNotBlank()) append("URL:$website\n")
        if (address.isNotBlank()) append("ADR;TYPE=WORK:;;$address;;;;\n")
        append("END:VCARD\n")
    }
}

/** Text-based helpers for scans: a sensible file name and business-card fields. Pure Kotlin, unit-tested. */
object ScanText {
    private val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val web = Regex("(?i)\\b((?:https?://)?(?:www\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.(?:de|com|ba|at|ch|org|net|eu|info|io|hr|rs|co\\.uk)(?:/\\S*)?)\\b")
    private val phone = Regex("(?:(?:tel|telefon|phone|mobil|mobile|handy|fax|t|m|f)\\.?:?\\s*)?(\\+?\\d[\\d\\s()/.-]{6,}\\d)", RegexOption.IGNORE_CASE)
    private val companyHint = Regex("(?i)\\b(gmbh|ag|kg|ug|e\\.?v\\.?|ltd|inc|llc|d\\.o\\.o\\.?|gbr|ohg|care|pflege|klinik|praxis|services?|group|consulting)\\b")
    private val titleHint = Regex("(?i)\\b(manager|leiter(in)?|geschäftsführer(in)?|ceo|cto|direktor|director|berater(in)?|engineer|pflege\\w*|fachkraft|assistent(in)?|inhaber(in)?|dr\\.|prof\\.)\\b")
    private val plzCity = Regex("\\b\\d{4,5}\\s+[A-ZÄÖÜ][\\p{L}-]+")

    /**
     * File name from the date and the most prominent short line on the first page (e.g. "03.10.2026 - ST NICOLAI KIEL").
     * [lines] are (text, height) in reading order; the tallest meaningful line near the top wins.
     */
    fun suggestName(lines: List<Pair<String, Float>>, date: Date = Date()): String {
        val d = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(date)
        val cand = lines.take(12).map { it.first.trim() to it.second }
            .filter { (t, _) -> t.length in 3..48 && t.count { it.isLetter() } >= 3 && !email.containsMatchIn(t) && !t.contains("www.", true) && !Regex("^[\\d\\s.,:/-]+$").matches(t) }
        val best = cand.maxByOrNull { (t, h) -> h * (if (t.uppercase() == t) 1.15f else 1f) } ?: return d
        val title = best.first.replace(Regex("[\\\\/:*?\"<>|]"), " ").replace(Regex("\\s+"), " ").trim()
        return "$d - $title"
    }

    fun parseCard(lines0: List<String>): CardContact {
        val lines = lines0.map { it.trim() }.filter { it.isNotEmpty() }
        val emails = lines.flatMap { l -> email.findAll(l).map { it.value } }.distinct()
        val site = lines.firstNotNullOfOrNull { l -> if (email.containsMatchIn(l)) null else web.find(l)?.value }.orEmpty()
        val phones = lines.flatMap { l -> if (email.containsMatchIn(l)) emptyList() else phone.findAll(l).map { it.groupValues[1].trim() }.filter { p -> p.count { it.isDigit() } >= 7 }.toList() }.distinct()
        val used = HashSet<String>()
        lines.filter { l -> email.containsMatchIn(l) || phone.containsMatchIn(l) && l.count { it.isDigit() } >= 7 || (site.isNotEmpty() && l.contains(site)) }.forEach { used += it }
        val company = lines.firstOrNull { it !in used && companyHint.containsMatchIn(it) }.orEmpty().also { if (it.isNotEmpty()) used += it }
        val title = lines.firstOrNull { it !in used && titleHint.containsMatchIn(it) }.orEmpty().also { if (it.isNotEmpty()) used += it }
        val address = lines.filter { it !in used && (plzCity.containsMatchIn(it) || Regex("(?i)(str\\.|straße|strasse|weg|platz|allee|ulica)\\s*\\d").containsMatchIn(it)) }
            .also { used.addAll(it) }.joinToString(", ")
        // the name: 2–4 words made of letters, not company/title/address
        val name = lines.firstOrNull { l ->
            l !in used && l.split(Regex("\\s+")).size in 2..4 && l.all { it.isLetter() || it == ' ' || it == '-' || it == '.' || it == '\'' } && l.any { it.isUpperCase() }
        }.orEmpty()
        return CardContact(name, company, title, phones, emails, site, address)
    }
}
