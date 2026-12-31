package app.kotokoto.core

/** Le nombre de personnes : « 6 », ou une fourchette, « 6-8 ». */
object Servings {
    private const val MAX_DIGITS = 4

    fun text(min: Int?, max: Int?): String = listOfNotNull(min, max).joinToString("-")

    /** Ce qui peut s'écrire dans le champ : un nombre, puis un seul tiret et un autre nombre. */
    fun typed(text: String): String {
        val kept = text.replace('–', '-').filter { it in '0'..'9' || it == '-' }.trimStart('-')
        val min = kept.substringBefore('-').take(MAX_DIGITS)
        return if ('-' in kept) "$min-${kept.substringAfter('-').filter { it != '-' }.take(MAX_DIGITS)}" else min
    }

    /** Du plus petit au plus grand. « 6- » et « 6-6 » valent « 6 ». */
    fun range(text: String): Pair<Int?, Int?> {
        val numbers = text.split('-').mapNotNull { it.toIntOrNull() }.distinct().sorted()
        return numbers.getOrNull(0) to numbers.getOrNull(1)
    }
}
