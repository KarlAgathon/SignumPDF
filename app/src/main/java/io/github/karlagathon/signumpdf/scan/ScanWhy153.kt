package io.github.karlagathon.signumpdf.scan

/**
 * 1.5.3 (owner 22.12.2026): why a scanned page may need another look — the real reason is shown on the scan preview
 * instead of always "a bit blurry". Kept as "REASON|file path" in a saveable set.
 */
internal enum class ScanWhy153 {
    NO_EDGES, DARK, BRIGHT, BLURRED, CHECK_EDGES;

    companion object {
        /** the one reason that helps most; null = the page is fine */
        fun of(edgesFound: Boolean, quality: OpenCvScanner.Quality, blurry: Boolean, uncertain: Boolean): ScanWhy153? = when {
            !edgesFound -> NO_EDGES
            quality == OpenCvScanner.Quality.DARK -> DARK
            quality == OpenCvScanner.Quality.BRIGHT -> BRIGHT
            blurry || quality == OpenCvScanner.Quality.BLURRED -> BLURRED
            uncertain -> CHECK_EDGES
            else -> null
        }

        fun find(set: Set<String>, path: String): ScanWhy153? =
            set.firstOrNull { it.substringAfter('|') == path }?.let { e -> entries.firstOrNull { it.name == e.substringBefore('|') } }

        fun put(set: Set<String>, path: String, why: ScanWhy153?): Set<String> {
            val rest = set.filterNot { it.substringAfter('|') == path }.toSet()
            return if (why == null) rest else rest + "${why.name}|$path"
        }
    }
}
