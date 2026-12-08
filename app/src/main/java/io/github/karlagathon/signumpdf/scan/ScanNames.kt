package io.github.karlagathon.signumpdf.scan

/** Next update: readable names for scans ("Lična karta 07.12.2026.pdf") instead of "Scan_20261207_101500.pdf". */
object ScanNames {
    /** [kind] e.g. "Lična karta", [date] the locale's date. A second scan of the same day gets "(1)" from the system. */
    fun fileName(kind: String, date: String, @Suppress("UNUSED_PARAMETER") now: java.util.Date): String {
        return pdfName("$kind $date") ?: "Scan.pdf"
    }

    fun pdfName(value: String): String? {
        val stem = value.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it.dropLast(4) else it }
        val safe = stem.map { ch ->
            if (ch.isISOControl() || ch in "\\/:*?\"<>|#&'") ' ' else ch
        }.joinToString("").replace(Regex("\\s+"), " ").trim().trim('.').trim().take(100)
        return safe.takeIf { it.isNotBlank() }?.plus(".pdf")
    }
}
