package io.github.karlagathon.signumpdf.pdf

import java.text.Normalizer

/**
 * Smart Fill (1.2.2) – detection only, pure and testable. Finds likely form fields in native PDF form fields,
 * the page text and OCR lines, in every shipped language (EN, DE, BS, HR, SR Latin + Cyrillic) independently of
 * the UI language. Nothing here changes a document: the review UI decides, the user confirms, and the existing
 * edit model inserts editable objects. No confidence numbers are invented; unclear labels stay unresolved.
 */
enum class SfType {
    FIRST_NAME, LAST_NAME, FULL_NAME, BIRTH_DATE, BIRTH_PLACE, STREET, HOUSE_NUMBER, ADDRESS, POSTAL_CODE, CITY,
    POSTAL_CITY, COUNTRY, PHONE, EMAIL, DATE, PLACE_DATE, SIGNATURE, MONTH_YEAR, VEHICLE, UNKNOWN,
}

enum class SfSource { FORM_FIELD, PAGE_TEXT, OCR }

/** One text line of a page in display space (points, origin top-left). */
data class SfLine(val text: String, val box: RectF2)

data class SfPage(val index: Int, val width: Float, val height: Float, val lines: List<SfLine>, val ocr: Boolean)

data class SfNativeField(val name: String, val text: Boolean, val signature: Boolean, val value: String, val readOnly: Boolean, val page: Int,
    val bounds: RectF2? = null)

data class SfCandidate(
    val id: String,
    val page: Int,
    val label: String,
    val type: SfType,
    val source: SfSource,
    /** where the value goes (display space); for form fields the widget box (they are filled by name) */
    val target: RectF2?,
    val fieldName: String? = null,
    /** text already in the field / after the label – never overwritten without explicit confirmation */
    val existing: String = "",
    /** label too vague ("Name") – the user picks the meaning */
    val ambiguous: Boolean = false,
    /** belongs to someone else (spouse, child, witness …) – never filled from the user's data */
    val thirdParty: Boolean = false,
    /** consent / declaration – never ticked or filled automatically */
    val consent: Boolean = false,
) {
    /** included by default only when it is clear, empty and about the user; signatures always need their own step */
    val suggested: Boolean get() = !ambiguous && !thirdParty && !consent && existing.isBlank() &&
        type != SfType.UNKNOWN && type != SfType.SIGNATURE
}

object SmartFill {
    /** normalized synonyms per type; matched as whole words. Longest match wins ("Geburtsdatum" beats "Datum"). */
    val SYNONYMS: Map<SfType, List<String>> = mapOf(
        SfType.FIRST_NAME to listOf("vorname", "rufname", "first name", "firstname", "given name", "forename", "ime"),
        SfType.LAST_NAME to listOf("nachname", "familienname", "zuname", "surname", "last name", "lastname", "family name", "prezime"),
        SfType.FULL_NAME to listOf("name", "full name", "vollstandiger name", "vor und nachname", "name vorname", "nachname vorname",
            "ime i prezime", "ime prezime", "prezime i ime", "naziv i prezime",
            "mitarbeiter", "mitarbeiter in", "mitarbeiterin", "arbeitnehmer", "arbeitnehmer in", "beschaftigte", "employee",
            "employee name", "zaposlenik", "zaposlenica", "zaposleni", "radnik", "radnica", "antragsteller", "antragsteller in", "applicant"),
        SfType.MONTH_YEAR to listOf("monat jahr", "monat und jahr", "monat", "abrechnungsmonat", "month year", "month and year", "month",
            "mjesec godina", "mjesec i godina", "mesec godina", "mesec i godina", "mjesec", "mesec"),
        SfType.VEHICLE to listOf("kennzeichen", "kfz kennzeichen", "amtliches kennzeichen", "license plate", "licence plate",
            "registration number", "registarska oznaka", "registarske tablice", "registracija", "registarski broj"),
        SfType.BIRTH_DATE to listOf("geburtsdatum", "geb datum", "geboren am", "date of birth", "birth date", "birthdate", "dob",
            "datum rodenja", "datum rodjenja", "rodjen", "roden"),
        SfType.BIRTH_PLACE to listOf("geburtsort", "place of birth", "birthplace", "mjesto rodenja", "mjesto rodjenja",
            "mesto rodenja", "mesto rodjenja"),
        SfType.STREET to listOf("strasse", "street", "ulica"),
        SfType.HOUSE_NUMBER to listOf("hausnummer", "hausnr", "house number", "house no", "kucni broj"),
        SfType.ADDRESS to listOf("adresse", "anschrift", "wohnanschrift", "address", "adresa", "adresa stanovanja",
            "strasse und hausnummer", "strasse hausnummer", "strasse nr", "street and number", "ulica i broj", "ulica i kucni broj"),
        SfType.POSTAL_CODE to listOf("plz", "postleitzahl", "postal code", "postcode", "zip", "zip code", "postanski broj"),
        SfType.CITY to listOf("ort", "wohnort", "stadt", "city", "town", "grad", "mjesto", "mesto", "mjesto stanovanja", "mesto stanovanja"),
        SfType.POSTAL_CITY to listOf("plz ort", "plz wohnort", "plz und ort", "postleitzahl ort", "postleitzahl und ort",
            "postal code city", "postal code and city", "zip city", "postanski broj grad", "postanski broj i grad",
            "postanski broj i mjesto", "postanski broj mjesto", "postanski broj i mesto"),
        SfType.COUNTRY to listOf("land", "staat", "country", "drzava"),
        SfType.PHONE to listOf("telefon", "telefonnummer", "tel", "handy", "mobil", "mobilnummer", "phone", "phone number",
            "mobile", "telephone", "mobitel", "broj telefona", "kontakt telefon"),
        SfType.EMAIL to listOf("email", "e mail", "mail", "e mail adresse", "email address", "e mail adresa", "imejl"),
        SfType.DATE to listOf("datum", "date", "dated"),
        SfType.PLACE_DATE to listOf("ort datum", "ort und datum", "datum ort", "place and date", "place date", "date and place",
            "mjesto i datum", "mjesto datum", "mesto i datum", "mesto datum", "datum i mjesto", "datum i mesto"),
        SfType.SIGNATURE to listOf("unterschrift", "signature", "sign here", "potpis", "podpis", "potpis podnosioca", "unterschrift antragsteller"),
    )

    private val GENERIC = setOf("name", "ort", "monat", "month", "mjesec", "mesec", "stadt", "land", "staat", "date", "datum", "dated", "tel", "mail", "zip", "grad",
        "mjesto", "mesto", "city", "town", "country", "drzava", "ime", "street", "ulica", "strasse", "address", "adresa", "adresse")

    private val THIRD_PARTY = listOf(
        "ehepartner", "ehepartners", "ehepartnerin", "ehegatte", "ehegatten", "ehegattin", "kindes", "vaters", "zeugen", "lebenspartner", "kind", "kinder", "sohn", "tochter", "mutter",
        "vater", "zeuge", "zeugin", "bevollmachtigter", "vertreter", "erziehungsberechtigter", "erziehungsberechtigte",
        "spouse", "partner", "child", "children", "son", "daughter", "mother", "father", "witness", "guardian", "representative",
        "supruznik", "supruga", "suprug", "bracni drug", "dijete", "djeteta", "dete", "deteta", "sin", "kci", "kcerka", "majka",
        "majke", "otac", "oca", "svjedok", "svedok", "zastupnik", "staratelj", "punomocnik",
    )
    private val CONSENT = listOf(
        "einwillig", "willige", "ich stimme", "einverstanden", "zustimm", "ich erklare", "ich bestatige", "consent", "i agree", "agree", "i accept",
        "i confirm", "i declare", "pristaj", "suglasan", "saglasan", "izjavljujem", "potvrdjujem", "potvrdujem",
    )

    private val CYR = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ђ' to "dj", 'е' to "e", 'ж' to "z", 'з' to "z",
        'и' to "i", 'ј' to "j", 'к' to "k", 'л' to "l", 'љ' to "lj", 'м' to "m", 'н' to "n", 'њ' to "nj", 'о' to "o",
        'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'ћ' to "c", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "c",
        'ч' to "c", 'џ' to "dz", 'ш' to "s",
    )

    /** lower case, Cyrillic → Latin, diacritics and ß folded, punctuation → spaces, single spaces */
    fun norm(s: String): String {
        val lower = s.lowercase()
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            when {
                CYR.containsKey(ch) -> sb.append(CYR.getValue(ch))
                ch == 'ß' -> sb.append("ss")
                ch == 'đ' -> sb.append("dj")
                else -> sb.append(ch)
            }
        }
        val folded = Normalizer.normalize(sb.toString(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return folded.replace(Regex("[^a-z0-9]+"), " ").trim()
    }

    private fun containsWords(text: String, phrase: String): Boolean =
        (" $text ").contains(" $phrase ")

    /** compact form ("geburts datum" → "geburtsdatum") so split labels still match */
    private fun compact(s: String) = s.replace(" ", "")

    /** Semantic type of a label (normalized matching, longest synonym wins), or UNKNOWN. */
    fun classify(label: String, strict: Boolean = true): SfType {
        val n = norm(label)
        if (n.isEmpty()) return SfType.UNKNOWN
        var best = SfType.UNKNOWN
        var len = 0
        val wordCount = n.split(' ').size
        for ((type, words) in SYNONYMS) for (w in words) {
            // one generic word ("Name", "Ort", "Datum") is only a field label when the label itself is that short;
            // "Name der Bank" or "Ort der Tätigkeit" are not the user's name or city
            if (strict && w in GENERIC && wordCount > 2) continue
            val hit = containsWords(n, w) || (w.length >= 6 && compact(n) == compact(w))
            if (hit && w.length > len) { best = type; len = w.length }
        }
        // "Unterschrift Mitarbeiter:in" is a signature, not the employee's name
        if (best != SfType.SIGNATURE && best != SfType.UNKNOWN &&
            SYNONYMS.getValue(SfType.SIGNATURE).any { containsWords(n, it) }) best = SfType.SIGNATURE
        // "Name, Vorname" / "Vorname Nachname" on one label = the whole name
        if (best == SfType.FIRST_NAME || best == SfType.LAST_NAME) {
            val first = SYNONYMS.getValue(SfType.FIRST_NAME).any { containsWords(n, it) }
            val last = SYNONYMS.getValue(SfType.LAST_NAME).any { containsWords(n, it) }
            if (first && last && !containsWords(n, "rufname")) best = SfType.FULL_NAME
        }
        return best
    }

    fun isThirdParty(label: String): Boolean { val n = norm(label); return THIRD_PARTY.any { containsWords(n, it) } }
    fun isConsent(label: String): Boolean { val n = norm(label); return CONSENT.any { n.contains(it) } }

    /** "Name" alone is unclear (full name or surname?) */
    fun isAmbiguous(label: String, type: SfType): Boolean = type == SfType.FULL_NAME && norm(label) == "name"

    private val PLACEHOLDER = Regex("^[\\s_.…:\\-–—|\\[\\]()/]*$")

    /** splits "Label: value" (or "Label ____"); returns label and what follows */
    fun splitLabel(text: String): Pair<String, String> {
        val colon = text.indexOf(':')
        if (colon in 1 until text.length) return text.substring(0, colon).trim() to text.substring(colon + 1).trim()
        val underscores = text.indexOfFirst { it == '_' || it == '…' }
        if (underscores > 0) return text.substring(0, underscores).trim() to text.substring(underscores).trim()
        val dots = Regex("\\.{3,}").find(text)
        if (dots != null && dots.range.first > 0) return text.substring(0, dots.range.first).trim() to text.substring(dots.range.first).trim()
        return text.trim() to ""
    }

    private fun looksLikeLabel(label: String, hadSeparator: Boolean): Boolean {
        val words = norm(label).split(' ').filter { it.isNotEmpty() }
        return words.isNotEmpty() && (words.size <= 5 || (hadSeparator && words.size <= 8))
    }

    /** All candidates of a document. Native form fields win over text/OCR labels of the same meaning on the same page. */
    fun detect(pages: List<SfPage>, fields: List<SfNativeField>): List<SfCandidate> {
        val out = ArrayList<SfCandidate>()
        var n = 0
        val nativeTypes = HashMap<Int, MutableSet<SfType>>()
        for (f in fields) {
            if (f.readOnly || (!f.text && !f.signature)) continue
            val label = f.name.substringAfterLast('.')
            val type = if (f.signature) SfType.SIGNATURE else classify(label.replace(Regex("([a-z])([A-Z])"), "$1 $2"))
            nativeTypes.getOrPut(f.page) { HashSet() } += type
            out += SfCandidate("f${n++}", f.page, label, type, SfSource.FORM_FIELD, f.bounds, f.name, f.value.trim(),
                ambiguous = isAmbiguous(label, type), thirdParty = isThirdParty(label), consent = isConsent(label))
        }
        for (p in pages) {
            val taken = ArrayList<Pair<SfType, RectF2>>()
            for (line in p.lines) {
                val text = line.text.trim()
                if (text.length < 2 || text.length > 120) continue
                val (label, rest) = splitLabel(text)
                val separator = rest.isNotEmpty() || text.endsWith(":")
                if (!looksLikeLabel(label, separator)) continue
                // someone else's data ("Name des Kindes") is listed – excluded – so the user sees it was recognised
                val type = classify(label).takeIf { it != SfType.UNKNOWN }
                    ?: if (isThirdParty(label)) classify(label, strict = false) else SfType.UNKNOWN
                if (type == SfType.UNKNOWN) continue
                if (nativeTypes[p.index]?.contains(type) == true) continue
                // a plain sentence that merely contains "date" is not a field: require a separator or a short label
                if (!separator && norm(label).split(' ').size > 3) continue
                val existing = if (PLACEHOLDER.matches(rest)) "" else rest
                val target = targetFor(line, label, text, p)
                if (taken.any { (t, r) -> t == type && overlaps(r, target) }) continue
                taken += type to target
                out += SfCandidate("t${n++}", p.index, label, type, if (p.ocr) SfSource.OCR else SfSource.PAGE_TEXT, target, null,
                    existing, ambiguous = isAmbiguous(label, type), thirdParty = isThirdParty(label), consent = isConsent(label))
            }
        }
        return out
    }

    private fun overlaps(a: RectF2, b: RectF2) = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    /** Free space right of the label on the same line (up to the next text or the margin), else below the label. */
    fun targetFor(line: SfLine, label: String, text: String, page: SfPage): RectF2 {
        val b = line.box
        val h = (b.bottom - b.top).coerceIn(9f, 28f)
        val labelEnd = if (text.isEmpty()) b.right else {
            val chars = (label.length + if (text.length > label.length && text[label.length.coerceAtMost(text.length - 1)] == ':') 1 else 0)
            b.left + (b.right - b.left) * (chars.toFloat() / text.length).coerceIn(0f, 1f)
        }
        val start = labelEnd + 6f
        val margin = (page.width - 28f).coerceAtLeast(start)
        val next = page.lines.filter { o ->
            o !== line && o.box.left > start && minOf(o.box.bottom, b.bottom) - maxOf(o.box.top, b.top) > 0.5f * h
        }.minOfOrNull { it.box.left }
        val end = minOf(margin, (next ?: margin) - 4f)
        return if (end - start >= 50f) RectF2(start, b.top, end, b.top + h)
        else RectF2(b.left, b.bottom + 3f, minOf(b.left + 240f, page.width - 28f).coerceAtLeast(b.left + 40f), b.bottom + 3f + h)
    }

    /** The value from "My personal data" for a type; empty when the user has not stored it. */
    fun valueFor(type: SfType, data: Map<String, String>, today: String, monthYear: String = ""): String {
        fun v(k: String) = data[k].orEmpty().trim()
        fun join(vararg parts: String, sep: String = " ") = parts.filter { it.isNotBlank() }.joinToString(sep)
        return when (type) {
            SfType.FIRST_NAME -> v("first_name")
            SfType.LAST_NAME -> v("last_name")
            SfType.FULL_NAME -> join(v("first_name"), v("last_name"))
            SfType.BIRTH_DATE -> v("birth_date")
            SfType.BIRTH_PLACE -> v("birth_place")
            SfType.STREET -> v("street")
            SfType.HOUSE_NUMBER -> v("house_number")
            SfType.ADDRESS -> join(v("street"), v("house_number"))
            SfType.POSTAL_CODE -> v("postal_code")
            SfType.CITY -> v("city")
            SfType.POSTAL_CITY -> join(v("postal_code"), v("city"))
            SfType.COUNTRY -> v("country")
            SfType.PHONE -> v("phone")
            SfType.EMAIL -> v("email")
            SfType.DATE -> today
            SfType.PLACE_DATE -> join(v("city"), today, sep = ", ")
            SfType.MONTH_YEAR -> monthYear
            SfType.VEHICLE -> v("vehicle_plate")
            SfType.SIGNATURE, SfType.UNKNOWN -> ""
        }
    }

    /** symbols that are already a box on the page ("☐ Privatwagen") */
    private val BOX_GLYPHS = setOf('☐', '□', '○', '◯', '❏', '▢', '◻')

    /**
     * What a single tap asks for (Smart Fill on tap, 1.2.2): the nearest label left of the tap on the same line,
     * or right above it, ranked by distance and alignment. A tap just left of a short option text (or on a box
     * glyph) is a check box. No guess when nothing fits: type UNKNOWN, the user picks from the full list.
     */
    fun spotAt(page: SfPage, x: Float, y: Float): SfSpot {
        var best: SfLine? = null; var bestType = SfType.UNKNOWN; var bestScore = Float.MAX_VALUE
        for (l in page.lines) {
            val b = l.box
            val h = (b.bottom - b.top).coerceAtLeast(4f)
            val (label, _) = splitLabel(l.text.trim())
            val type = classify(label).takeIf { it != SfType.UNKNOWN } ?: continue
            if (norm(label).split(' ').size > 6) continue
            val cy = (b.top + b.bottom) / 2f
            val score = when {
                // same line, label left of the tap (or the tap on the label's own free part)
                kotlin.math.abs(cy - y) <= h * 0.9f && b.left <= x + 2f -> (x - b.right).coerceAtLeast(0f) + kotlin.math.abs(cy - y)
                // label right above the field
                y > b.bottom && y - b.bottom < 3f * h + 12f && x >= b.left - 12f && x <= b.right + 260f ->
                    (y - b.bottom) * 1.6f + kotlin.math.abs(x - b.left) * 0.25f + 20f
                else -> continue
            }
            if (score < bestScore && score < 260f) { bestScore = score; best = l; bestType = type }
        }
        // a check box: a short option text starting just right of the tap on the same line
        val option = page.lines.firstOrNull { l ->
            val b = l.box; val h = (b.bottom - b.top).coerceAtLeast(4f)
            kotlin.math.abs((b.top + b.bottom) / 2f - y) <= h * 0.8f && b.left - x in -4f..34f &&
                norm(l.text).split(' ').size <= 5 && (l.text.trimStart().firstOrNull()?.let { it in BOX_GLYPHS } == true || b.left - x > 2f)
        }
        val checkbox = option != null && (best == null || (best.box.right < x - 40f && bestType != SfType.SIGNATURE)) &&
            classify(option.text) == SfType.UNKNOWN
        val ref = best
        val h = ref?.let { (it.box.bottom - it.box.top).coerceIn(8f, 24f) } ?: 12f
        val target = when {
            checkbox -> RectF2(x - h / 2f, y - h / 2f, x + h / 2f, y + h / 2f)
            ref != null && kotlin.math.abs((ref.box.top + ref.box.bottom) / 2f - y) <= h -> {
                val t = targetFor(ref, splitLabel(ref.text.trim()).first, ref.text.trim(), page)
                if (x >= t.left - 8f && x <= t.right) RectF2(maxOf(t.left, x - 6f), t.top, t.right, t.bottom) else RectF2(x, ref.box.top, minOf(page.width - 20f, x + 220f), ref.box.top + h)
            }
            else -> RectF2(x, y - h * 0.7f, minOf(page.width - 20f, x + 220f), y + h * 0.3f)
        }
        return SfSpot(if (checkbox) SfType.UNKNOWN else bestType, ref?.takeIf { !checkbox }, target, checkbox, h)
    }
}

/** Result of [SmartFill.spotAt]: meaning of the tapped place, its label, where a value goes, check box or not. */
data class SfSpot(val type: SfType, val label: SfLine?, val target: RectF2, val checkbox: Boolean, val lineHeight: Float)
