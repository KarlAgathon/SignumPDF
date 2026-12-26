package io.github.karlagathon.signumpdf.scan

/**
 * 1.7.8 (owner 26.12.2026: "I would like it slower still ... four steps in the scanner"): how long a paper or card lies still before the picture is taken.
 * [rest] is what is shown, in tenths of a second; the first half second of it is the outline coming to rest. Every step waits for the focus.
 */
enum class Speed178(val rest: Int, /** the pause for turning a card */ val turn: Long) {
    FAST(8, 1_500L), NORMAL(15, 2_000L), CALM(23, 3_000L), SLOW(32, 4_000L);

    /** what is left to wait after the outline has come to rest */
    val calm: Long get() = rest * 100L - OUTLINE
    /** nobody waits for ever: then it is taken as it is */
    fun longest(card: Boolean): Long = calm + if (card) 1_900L else 1_000L
    /** the shortcut for a telephone that rests although the outline jumps is only for the quicker steps */
    val hurry: Boolean get() = this <= NORMAL

    companion object {
        const val OUTLINE = 600L
        /** without a choice: the calmest (owner 26.12.2026) */
        fun of(name: String?): Speed178 = entries.firstOrNull { it.name == name } ?: SLOW
    }
}
