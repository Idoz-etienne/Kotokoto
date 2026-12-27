package app.kotokoto.core

/** Lit une quantité écrite librement : « 200 », « 1/2 », « 2 ou 3 », « deux », « un peu ». */
internal object Quantities {

    private const val FRACTIONS = "½¼¾⅓⅔"
    private val ONES = setOf("un", "une")
    private val NUMBER_WORDS = setOf(
        "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze",
    )
    private val VAGUE_COUNTS = setOf("quelques", "plusieurs")
    private val FRACTION = Regex("""\d+\s*/\s*\d+""")
    private val NUMBER = Regex("""\d+(?:[.,]\d+)?""")

    /** Un nombre, en chiffres ou en lettres. « un peu » n'en est pas un. */
    fun isNumber(quantity: String): Boolean {
        val text = quantity.trim().lowercase()
        return text.any { it.isDigit() || it in FRACTIONS } || text in ONES || text in NUMBER_WORDS
    }

    /** Ce qui se colle au nom : « 2 oignons », « quelques olives ». */
    fun isCount(quantity: String): Boolean =
        isNumber(quantity) || quantity.trim().lowercase() in VAGUE_COUNTS

    /** En français, le pluriel commence à 2 : « 1,5 tranche », « 2 tranches ». */
    fun isPlural(quantity: String): Boolean {
        val text = quantity.trim().lowercase()
        if (text in NUMBER_WORDS || text in VAGUE_COUNTS) return true
        return NUMBER.findAll(text.replace(FRACTION, " ")).any { it.value.replace(',', '.').toDouble() >= 2 }
    }
}
