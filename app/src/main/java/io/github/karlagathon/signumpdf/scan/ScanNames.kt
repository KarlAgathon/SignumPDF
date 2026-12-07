package io.github.karlagathon.signumpdf.scan

/** Next update: readable names for scans ("Lična karta 07.12.2026.pdf") instead of "Scan_20261207_101500.pdf". */
object ScanNames {
    /** [kind] e.g. "Lična karta", [date] the locale's date. A second scan of the same day gets "(1)" from the system. */
    fun fileName(kind: String, date: String, @Suppress("UNUSED_PARAMETER") now: java.util.Date): String {
        val raw = "$kind $date".replace(Regex("[\\\\/:*?\"<>|#&']"), " ").replace(Regex("\\s+"), " ").trim()
        return raw.trimEnd('.') + ".pdf"
    }
}
