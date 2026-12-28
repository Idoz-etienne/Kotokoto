package app.kotokoto.core

/** Les unités proposées dans la liste du formulaire, et ce qu'on sait d'elles. */
object Units {

    /** « Aucune unité » : 3 œufs. */
    const val NONE = ""

    private val WEIGHTS = listOf("mg", "g", "kg")
    private val VOLUMES = listOf("ml", "cl", "dl", "l")

    private val UNMEASURED =
        listOf("c. à café", "c. à soupe", "pincée", "feuille", "botte", "gousse", "tranche", "sachet")

    /** Unités qui prennent un pluriel, dans la liste ou saisies librement : « 2 tranches de jambon ». */
    private val PLURALS = mapOf(
        "pincée" to "pincées",
        "verre" to "verres",
        "tasse" to "tasses",
        "sachet" to "sachets",
        "tranche" to "tranches",
        "gousse" to "gousses",
        "feuille" to "feuilles",
        "brin" to "brins",
        "botte" to "bottes",
        "boîte" to "boîtes",
        "pot" to "pots",
    )

    /** Toute la liste, dans l'ordre d'affichage. « Autre unité » s'y ajoute à l'écran. */
    val all: List<String> = WEIGHTS + VOLUMES + UNMEASURED + NONE

    private val ALIASES: Map<String, String> = buildMap {
        all.forEach { put(it, it) }
        PLURALS.forEach { (one, many) ->
            put(one, one)
            put(many, one)
        }
        listOf("milligramme", "milligrammes").forEach { put(it, "mg") }
        listOf("gr", "gramme", "grammes").forEach { put(it, "g") }
        listOf("kilo", "kilos", "kilogramme", "kilogrammes").forEach { put(it, "kg") }
        listOf("millilitre", "millilitres").forEach { put(it, "ml") }
        listOf("centilitre", "centilitres").forEach { put(it, "cl") }
        listOf("décilitre", "décilitres").forEach { put(it, "dl") }
        listOf("litre", "litres").forEach { put(it, "l") }
        listOf("cuillère à café", "cuillères à café", "cuillerée à café", "cuillerées à café", "cac", "càc", "c à c", "c. à c.")
            .forEach { put(it, "c. à café") }
        listOf("cuillère à soupe", "cuillères à soupe", "cuillerée à soupe", "cuillerées à soupe", "cas", "càs", "c à s", "c. à s.")
            .forEach { put(it, "c. à soupe") }
    }

    /**
     * L'écriture commune d'une unité (« grammes » donne « g », « tranches » donne « tranche »), ou
     * la saisie elle-même si l'app ne la connaît pas (« bâton »). Sert à compter les habitudes :
     * les recettes déjà écrites ne sont jamais modifiées.
     */
    fun canonical(unit: String): String {
        val trimmed = unit.trim()
        return ALIASES[trimmed.lowercase()] ?: trimmed
    }

    /**
     * Les unités de la même mesure, celle de départ en tête : d'abord les plus grandes, puis les
     * plus petites, toujours de proche en proche. « cl » donne cl, dl, l, ml et « g » donne g, kg, mg. Vide si l'unité ne
     * mesure ni un poids ni un volume.
     */
    fun linkedTo(unit: String): List<String> {
        val start = canonical(unit)
        val scale = listOf(WEIGHTS, VOLUMES).firstOrNull { start in it } ?: return emptyList()
        val at = scale.indexOf(start)
        return scale.drop(at) + scale.take(at).reversed()
    }

    /** « 2 tranches », mais « 1/2 tranche » et « 2 c. à soupe ». Une unité inconnue reste telle quelle. */
    internal fun agreed(unit: String, quantity: String): String {
        val plural = PLURALS[unit] ?: return unit
        return if (Quantities.isPlural(quantity)) plural else unit
    }
}
