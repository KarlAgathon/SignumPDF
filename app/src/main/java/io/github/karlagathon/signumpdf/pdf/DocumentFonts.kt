package io.github.karlagathon.signumpdf.pdf

/** Stable document font IDs and actual static faces shared by the preview and PDF writer. */
object DocumentFonts {
    const val DEFAULT_ID = "dejavu-sans"

    data class Family(val id: String, val name: String, private val stem: String, private val regular: String = "Regular", private val italic: String = "Italic") {
        fun path(bold: Boolean, slanted: Boolean): String {
            val suffix = when {
                bold && slanted -> "Bold" + italic
                bold -> "Bold"
                slanted -> italic
                else -> regular
            }
            return "fonts/" + stem + if (suffix.isEmpty()) ".ttf" else "-$suffix.ttf"
        }
    }

    val catalog = listOf(
        Family("liberation-serif", "Liberation Serif", "LiberationSerif"),
        Family("liberation-sans", "Liberation Sans", "LiberationSans"),
        Family("liberation-mono", "Liberation Mono", "LiberationMono"),
        Family("roboto", "Roboto", "Roboto"),
        Family("open-sans", "Open Sans", "OpenSans"),
        Family("noto-sans", "Noto Sans", "NotoSans"),
        Family("noto-serif", "Noto Serif", "NotoSerif"),
        Family(DEFAULT_ID, "DejaVu Sans", "DejaVuSans", "", "Oblique"),
        Family("dejavu-serif", "DejaVu Serif", "DejaVuSerif", ""),
        Family("dejavu-mono", "DejaVu Sans Mono", "DejaVuSansMono", "", "Oblique"),
        Family("lato", "Lato", "Lato"),
        Family("montserrat", "Montserrat", "Montserrat"),
        Family("inter", "Inter", "Inter"),
        Family("pt-serif", "PT Serif", "PTSerif"),
        Family("pt-sans", "PT Sans", "PTSans"),
    )
    private val byId = catalog.associateBy(Family::id)
    /** 1.5.8: the family that looks most like the font of the page, so moved text keeps its look */
    fun like(fontName: String): String {
        val n = fontName.substringAfter('+').lowercase()
        return when {
            "dejavu" in n -> if ("mono" in n) "dejavu-mono" else if ("serif" in n) "dejavu-serif" else DEFAULT_ID
            listOf("courier", "mono", "consol").any { it in n } -> "liberation-mono"
            catalog.any { it.id.replace("-", "") in n.replace("-", "").replace(" ", "") } -> catalog.first { it.id.replace("-", "") in n.replace("-", "").replace(" ", "") }.id
            listOf("times", "garamond", "georgia", "cambria", "minion", "palatino", "bookman", "century").any { it in n } || ("serif" in n && "sans" !in n) -> "liberation-serif"
            else -> "liberation-sans"
        }
    }
    fun family(id: String): Family = byId[id] ?: byId.getValue(DEFAULT_ID)

    val licenseAssets = listOf("dejavu", "liberation", "open-sans", "Apache-2.0", "noto",
        "roboto", "lato", "montserrat", "inter", "ptserif", "ptsans", "flag-icons")
        .map { "fonts/LICENSE-$it.txt" }
}
