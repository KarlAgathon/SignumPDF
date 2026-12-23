package io.github.karlagathon.signumpdf.pdf

import java.util.Calendar
import java.util.GregorianCalendar

/**
 * 1.5.9 (owner 23.12.2026, "Dodirni i uradi"): telephone numbers, e-mail addresses, web addresses, dates, IBANs and
 * postal addresses in the text of a page. Pure (tested), offline. Only what is really written there is offered:
 * an IBAN must pass its own check digits, a date must exist, a number must look like a telephone number.
 */
object Touch159 {
    enum class Kind { PHONE, MAIL, WEB, DATE, IBAN, ADDRESS }

    /** [value] = as it is written; [use] = what is handed on (digits, address, yyyy-mm-dd); [parts] = line to its character range */
    data class Found(val kind: Kind, val value: String, val use: String, val parts: List<Pair<Int, IntRange>>)

    private val mail = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,24}""")
    private val iban = Regex("""(?<![A-Za-z0-9])[A-Z]{2}\d{2}(?: ?[A-Z0-9]{4}){2,7}(?: ?[A-Z0-9]{1,3})?(?![A-Za-z0-9])""")
    private val dayFirst = Regex("""(?<![\d.,/-])(\d{1,2})([./-]) ?(\d{1,2})\2 ?(\d{4}|\d{2})(?![\d/-]|\.\d)""")
    private val yearFirst = Regex("""(?<![\d.,/-])((?:19|20)\d{2})-(\d{1,2})-(\d{1,2})(?![\d-])""")
    private val named = Regex("""(?<![\d.,])(\d{1,2})\.? (?:de )?(\p{L}{3,12})\.?(?: de)? (\d{4})(?!\d)""")
    private val phone = Regex("""(?<![\p{L}\d.,/+-])(\+|0|\(0|\(\+)[\d ()/.-]{5,20}\d(?![\d]|[.,]\d)""")
    private val phoneWord = Regex("""(?i)(tel|fon|phone|mobil|handy|cell|call|fax|gsm|hotline|kontakt|тел|факс|моб|tlf|puh|هاتف)""")
    private val town = """(?:[A-Z]{1,3}-)?\d{4,5} \p{Lu}[\p{L}.'-]+(?: (?:\p{Lu}|am |an |bei |im |ob |der |na |pri |u )[\p{L}.'-]*){0,3}"""
    private val street = """\p{Lu}[\p{L}.'-]+(?: [\p{L}.'-]+){0,4} \d{1,3} ?[a-zA-Z]?"""
    private val oneLine = Regex("""(?<![\p{L}\d])($street)\s*[,·|•-]\s*($town)""")
    private val streetOnly = Regex("""^\s*($street)\s*,?\s*$""")
    private val townOnly = Regex("""^\s*($town)\s*,?\s*$""")

    private val months: Map<String, Int> = HashMap<String, Int>().apply {
        listOf(
            "januar january januara siječnja sijecnja janvier enero gennaio ianuarie stycznia января януари januari ocak jänner tammikuuta јануар јануара januarja",
            "februar february februara veljače veljace février febrero febbraio februarie lutego февраля февруари februari şubat helmikuuta фебруар фебруара februarja",
            "märz march mart marta ožujka ozujka mars marzo martie marca марта март maaliskuuta marts",
            "april aprila travnja avril abril aprile aprilie kwietnia апреля април nisan huhtikuuta априла",
            "mai may maj maja svibnja mayo maggio мая май mayıs toukokuuta мај маја",
            "juni june jun juna lipnja juin junio giugno iunie czerwca июня юни haziran kesäkuuta јун јуна junija",
            "juli july jul jula srpnja juillet julio luglio iulie lipca июля юли temmuz heinäkuuta јул јула julija",
            "august avgust avgusta augusta kolovoza août agosto sierpnia августа август augusti ağustos elokuuta",
            "september septembar septembra rujna septembre septiembre settembre septembrie września сентября септември eylül syyskuuta септембар септембра",
            "oktober october oktobar oktobra listopada octobre octubre ottobre octombrie października октября октомври ekim lokakuuta октобар октобра",
            "november novembar novembra studenog studenoga novembre noviembre noiembrie listopada_pl ноября ноември kasım marraskuuta новембар новембра",
            "dezember december decembar decembra prosinca décembre diciembre dicembre decembrie grudnia декабря декември aralık joulukuuta децембар децембра",
        ).forEachIndexed { i, names -> names.split(' ').forEach { put(it, i + 1) } }
    }
    private fun month(word: String): Int? { val w = word.lowercase(); months[w]?.let { return it }
        // "Dez", "Sep" … only when exactly one month begins like that
        return if (w.length < 3) null else months.entries.filter { it.key.startsWith(w) }.map { it.value }.distinct().singleOrNull() }

    /** the check digits of ISO 13616 — a mistyped or wrongly recognised number is not offered */
    fun ibanValid(raw: String): Boolean {
        val s = raw.replace(" ", "").uppercase()
        if (s.length !in 15..34 || !s.take(2).all { it in 'A'..'Z' } || !s.substring(2, 4).all(Char::isDigit)) return false
        lengths[s.take(2)]?.let { if (s.length != it) return false }
        var rest = 0
        for (ch in s.drop(4) + s.take(4)) {
            val v = if (ch.isDigit()) ch - '0' else if (ch in 'A'..'Z') ch - 'A' + 10 else return false
            rest = (if (v > 9) rest * 100 + v else rest * 10 + v) % 97
        }
        return rest == 1
    }
    private val lengths = mapOf("DE" to 22, "AT" to 20, "CH" to 21, "BA" to 20, "HR" to 21, "RS" to 22, "SI" to 19, "ME" to 22, "MK" to 19, "XK" to 20, "FR" to 27, "IT" to 27, "ES" to 24,
        "NL" to 18, "BE" to 16, "LU" to 20, "PL" to 28, "CZ" to 24, "SK" to 24, "HU" to 28, "RO" to 24, "BG" to 22, "GR" to 27, "DK" to 18, "SE" to 24, "NO" to 15, "FI" to 18, "GB" to 22, "IE" to 22, "PT" to 25, "TR" to 26)

    private fun day(y: Int, m: Int, d: Int): String? {
        val year = if (y < 100) (if (y < 70) 2000 + y else 1900 + y) else y
        if (year !in 1900..2199 || m !in 1..12 || d !in 1..31) return null
        val c = GregorianCalendar(year, m - 1, 1)
        if (d > c.getActualMaximum(Calendar.DAY_OF_MONTH)) return null
        return String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", year, m, d)
    }

    fun find(lines: List<String>, monthFirst: Boolean = false): List<Found> {
        val out = ArrayList<Found>()
        lines.forEachIndexed { i, line ->
            val taken = ArrayList<IntRange>()
            fun free(r: IntRange) = taken.none { it.first <= r.last && r.first <= it.last }
            fun put(kind: Kind, r: IntRange, use: String) { if (free(r)) { taken += r; out += Found(kind, line.substring(r), use, listOf(i to r)) } }
            iban.findAll(line).forEach { m ->
                // the group may have swallowed a following word: the longest beginning that is right counts
                var end = m.range.last
                while (end - m.range.first >= 14) {
                    val part = line.substring(m.range.first, end + 1)
                    if (!part.endsWith(" ") && ibanValid(part)) { put(Kind.IBAN, m.range.first..end, part.replace(" ", "")); break }
                    end--
                }
            }
            mail.findAll(line).forEach { m -> put(Kind.MAIL, m.range, m.value) }
            TextLinks145.find(line).filter { !it.uri.startsWith("mailto:") }.forEach { f -> put(Kind.WEB, f.start until f.end, f.uri) }
            yearFirst.findAll(line).forEach { m -> val (y, mo, d) = m.destructured; day(y.toInt(), mo.toInt(), d.toInt())?.let { put(Kind.DATE, m.range, it) } }
            dayFirst.findAll(line).forEach { m ->
                val a = m.groupValues[1].toInt(); val b = m.groupValues[3].toInt(); val y = m.groupValues[4].toInt()
                val swap = m.groupValues[2] == "/" && ((monthFirst && a <= 12) || (b > 12 && a <= 12))
                (if (swap) day(y, a, b) else day(y, b, a))?.let { put(Kind.DATE, m.range, it) }
            }
            named.findAll(line).forEach { m -> month(m.groupValues[2])?.let { mo -> day(m.groupValues[3].toInt(), mo, m.groupValues[1].toInt()) }?.let { put(Kind.DATE, m.range, it) } }
            oneLine.findAll(line).forEach { m -> put(Kind.ADDRESS, m.range, m.value.replace(Regex("""\s+"""), " ").trim()) }
            phone.findAll(line).forEach { m ->
                val digits = m.value.count(Char::isDigit)
                val said = phoneWord.containsMatchIn(line.substring((m.range.first - 24).coerceAtLeast(0), m.range.first))
                val shaped = m.value.startsWith("+") || m.value.startsWith("(") || Regex("""^00[1-9]""").containsMatchIn(m.value) || Regex("""^0\d{2,4}[ /()-]""").containsMatchIn(m.value)
                if (digits in 7..15 && (said || shaped) && m.value.count { it == '.' } <= 4) {
                    // "+49 (0) 4321 …": the zero in brackets is not dialled from abroad
                    val clean = if (m.value.trimStart('(').startsWith("+")) m.value.replace("(0)", "") else m.value
                    put(Kind.PHONE, m.range, (if ('+' in clean.take(2)) "+" else "") + clean.filter(Char::isDigit))
                }
            }
            // street on one line, postcode and town on the next
            streetOnly.find(line)?.let { a -> lines.getOrNull(i + 1)?.let { townOnly.find(it) }?.let { b ->
                val ra = a.groups[1]!!.range; val rb = b.groups[1]!!.range
                if (free(ra)) { taken += ra; val v = a.groupValues[1] + ", " + b.groupValues[1]; out += Found(Kind.ADDRESS, v, v, listOf(i to ra, i + 1 to rb)) }
            } }
        }
        return out
    }

    /** [first] and [last]: its characters in the scan of the page */
    class Spot(val found: Found, val boxes: List<RectF2>, val first: Int, val last: Int)

    /** the places on a scanned page (its characters know their line and where they stand) */
    fun spots(scan: PageScan, monthFirst: Boolean = false): List<Spot> {
        if (scan.chars.isEmpty()) return emptyList()
        val lines = ArrayList<String>(); val map = ArrayList<IntArray>()
        var i = 0
        while (i < scan.chars.size) {
            val run = scan.chars[i].run; val sb = StringBuilder(); val at = ArrayList<Int>(); val start = i
            while (i < scan.chars.size && scan.chars[i].run == run) {
                val c = scan.chars[i]
                if (c.spaceBefore && i > start) { sb.append(' '); at += i }
                sb.append(c.text); repeat(c.text.length) { _ -> at += i }
                i++
            }
            lines += sb.toString(); map += at.toIntArray()
        }
        return find(lines, monthFirst).mapNotNull { f ->
            val ids = f.parts.map { (l, r) -> r.mapNotNull { map[l].getOrNull(it) }.distinct() }
            val boxes = ids.mapNotNull { one ->
                val cs = one.map { scan.chars[it].box }
                if (cs.isEmpty()) null else RectF2(cs.minOf { it.left }, cs.minOf { it.top }, cs.maxOf { it.right }, cs.maxOf { it.bottom })
            }
            if (boxes.isEmpty()) null else Spot(f, boxes, ids.flatten().min(), ids.flatten().max())
        }
    }
}
