package io.github.karlagathon.signumpdf.pdf

import kotlin.math.abs

/**
 * Next update: "check before Save / Share". Finds form fields that are still empty so the user can go back to them
 * or carry on anyway. Pure logic on the widget list (testable without Android).
 *
 * - text / dropdown / list: empty value
 * - radio group: no button chosen
 * - tick boxes that belong together (same field, same parent name, or side by side on one line such as
 *   male / female / diverse): none ticked. A lone tick box only counts when the form marks it required.
 * - signature field: not signed
 * Anything the user wrote over the field as a placed object (text, signature, drawing, image) counts as filled.
 */
object FormCheck {
    data class Missing(val label: String, val page: Int, val key: String, val kind: WidgetKind, val required: Boolean, val bounds: RectF2)

    fun unfilled(widgets: List<FormWidget>, overlays: List<Overlay> = emptyList()): List<Missing> {
        val live = widgets.filter { !it.hidden && !it.readOnly && it.kind != WidgetKind.PUSH && it.kind != WidgetKind.OTHER }
        fun covered(w: FormWidget) = overlays.any { o ->
            o.page == w.page && o.kind in COVERING && w.bounds.contains(o.cx, o.cy, maxOf(4f, w.bounds.height / 2))
        }
        fun name(w: FormWidget) = w.label.ifBlank { w.field.substringAfterLast('.') }.trim()
        val out = mutableListOf<Missing>()
        // text-like fields and signatures, one entry per field
        live.filter { it.kind in setOf(WidgetKind.TEXT, WidgetKind.COMBO, WidgetKind.LIST, WidgetKind.SIGNATURE) }
            .groupBy { it.field }.forEach { (_, ws) ->
                val w = ws.first()
                if (ws.all { it.value.isBlank() } && ws.none { covered(it) }) out += Missing(name(w), w.page, w.key, w.kind, w.required, w.bounds)
            }
        // radio groups
        live.filter { it.kind == WidgetKind.RADIO }.groupBy { it.field }.forEach { (_, ws) ->
            val chosen = ws.any { it.checked } || ws.any { v -> v.groupValueExport.let { it != null && it.isNotBlank() && it != "Off" } }
            if (!chosen && ws.none { covered(it) }) {
                val w = ws.minWith(compareBy({ it.page }, { it.bounds.top }, { it.bounds.left }))
                out += Missing(name(w), w.page, w.key, w.kind, w.required, w.bounds)
            }
        }
        // tick boxes: build groups, then report groups where nothing is ticked
        val boxes = live.filter { it.kind == WidgetKind.CHECKBOX }
        for (group in checkGroups(boxes)) {
            if (group.any { it.checked } || group.any { covered(it) }) continue
            val first = group.minWith(compareBy({ it.page }, { it.bounds.top }, { it.bounds.left }))
            if (group.size == 1 && !first.required) continue
            val label = if (group.size == 1) name(first) else {
                val parent = first.field.substringBeforeLast('.', "")
                val shared = group.all { it.field.substringBeforeLast('.', "") == parent } && parent.isNotBlank()
                if (shared && group.map { it.field }.distinct().size > 1) parent.substringAfterLast('.')
                else group.map { name(it) }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
            }
            out += Missing(label.ifBlank { name(first) }, first.page, first.key, WidgetKind.CHECKBOX, group.any { it.required }, first.bounds)
        }
        return out.sortedWith(compareBy({ it.page }, { it.bounds.top }, { it.bounds.left }))
    }

    /** Tick boxes that answer one question: same field, same parent name, or side by side on the same line. */
    internal fun checkGroups(boxes: List<FormWidget>): List<List<FormWidget>> {
        val parent = IntArray(boxes.size) { it }
        fun find(i: Int): Int { var x = i; while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x] }; return x }
        fun union(a: Int, b: Int) { parent[find(a)] = find(b) }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i]; val b = boxes[j]
            if (a.page != b.page) continue
            val sameField = a.field == b.field
            val pa = a.field.substringBeforeLast('.', ""); val pb = b.field.substringBeforeLast('.', "")
            val sameParent = pa.isNotEmpty() && pa == pb
            val h = maxOf(a.bounds.height, b.bounds.height, 6f)
            val sameLine = abs((a.bounds.top + a.bounds.bottom) / 2 - (b.bounds.top + b.bounds.bottom) / 2) <= h * 0.6f
            val gap = maxOf(a.bounds.left, b.bounds.left) - minOf(a.bounds.right, b.bounds.right)
            val near = sameLine && gap in -h..(h * 14f)
            if (sameField || sameParent || near) union(i, j)
        }
        return boxes.indices.groupBy { find(it) }.values.map { ix -> ix.map { boxes[it] } }
    }

    /**
     * 1.2.6 C02 — forms without real PDF fields (scanned or printed): a known label followed only by an empty line
     * ("Name: ________", "Datum ..........") on a page where nothing was written yet. Advisory only: the user is
     * told, nothing is filled in and nothing is blocked. [pages] = text of each page (text layer or OCR),
     * [written] = pages that already carry something the user placed.
     */
    fun scannedBlanks(pages: List<String>, written: Set<Int> = emptySet()): List<Missing> {
        val out = mutableListOf<Missing>()
        pages.forEachIndexed { p, text ->
            if (p in written) return@forEachIndexed
            text.lines().forEachIndexed { row, line ->
                val m = BLANK.find(line) ?: return@forEachIndexed
                val label = m.groupValues[1].trim().trimEnd(':').trim()
                if (LABELS.any { label.contains(it, ignoreCase = true) } && out.none { it.page == p && it.label.equals(label, true) })
                    out += Missing(label, p, "scan#$p#$row", WidgetKind.TEXT, label.contains("*"), RectF2(0f, row.toFloat(), 0f, row.toFloat()))
            }
        }
        return out
    }

    private val BLANK = Regex("^\\s*(\\p{L}[\\p{L} .\\-/*]{1,40}?)\\s*:?\\s*(?:_{4,}|\\.{6,}|…{3,})\\s*$")
    private val LABELS = listOf(
        "name", "vorname", "nachname", "ime", "prezime", "име", "презиме", "nom", "nombre", "nome", "imię", "nazwisko",
        "datum", "date", "fecha", "data", "дата", "датум", "geburt", "rođenja", "рођења", "birth",
        "unterschrift", "signature", "potpis", "потпис", "podpis", "firma", "imza", "подпись",
        "adresse", "adresa", "address", "адрес", "straße", "ulica", "ort", "mjesto", "место", "ciudad", "city",
        "telefon", "phone", "телефон", "e-mail", "email", "plz", "poštanski", "iban", "kontonummer",
    )

    private val COVERING = setOf(OverlayKind.TEXT, OverlayKind.SIGNATURE, OverlayKind.INK, OverlayKind.IMAGE)
}
