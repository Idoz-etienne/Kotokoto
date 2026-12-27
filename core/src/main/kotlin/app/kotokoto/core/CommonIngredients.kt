package app.kotokoto.core

/**
 * Unités courantes des ingrédients les plus fréquents, pour un carnet encore vide.
 * Dès qu'un ingrédient a servi, les habitudes du carnet prennent le dessus.
 */
internal object CommonIngredients {

    private const val TSP = "c. à café"
    private const val TBSP = "c. à soupe"

    private val UNITS: Map<String, List<String>> = buildMap {
        fun add(units: List<String>, vararg names: String) = names.forEach { put(UnitSuggestions.key(it), units) }

        add(listOf("g", TBSP, "kg"), "farine", "sucre", "maïzena", "fécule", "chapelure", "poudre d'amandes", "cacao")
        add(listOf("g", "kg"), "riz", "pâtes", "semoule", "lentilles", "pois chiches", "haricots", "quinoa")
        add(listOf("g", TBSP), "beurre", "parmesan", "gruyère", "emmental", "comté", "fromage râpé", "miel")
        add(listOf("g", "tranche"), "jambon", "lard", "bacon", "saumon fumé", "pain", "fromage")
        add(listOf("g", "sachet"), "lardons", "noix", "noisettes", "amandes", "raisins secs", "pépites de chocolat")
        add(listOf("g", "kg"), "poulet", "boeuf", "veau", "porc", "agneau", "viande hachée", "poisson", "saumon", "crevettes")
        add(listOf("g", "kg", Units.NONE), "pommes de terre", "champignons", "épinards", "cerises", "fraises", "framboises")
        add(listOf("g", "c. à café"), "chocolat", "café")
        add(
            listOf(Units.NONE, "g", "kg"),
            "oeufs", "oignons", "échalotes", "carottes", "tomates", "courgettes", "aubergines", "poivrons", "poireaux",
            "navets", "pommes", "poires", "bananes", "citrons", "oranges", "avocats", "concombre", "salade",
        )
        add(listOf("cl", "ml", "l", "verre"), "lait", "eau", "bouillon", "vin", "jus")
        add(listOf("cl", TBSP, "ml"), "crème", "lait de coco", "rhum", "coulis")
        add(listOf(TBSP, "cl", "ml", TSP), "huile")
        add(listOf(TBSP, TSP, "cl"), "vinaigre", "sauce soja", "jus de citron")
        add(listOf(TSP, TBSP), "moutarde", "concentré de tomates", "extrait de vanille", "eau de fleur d'oranger")
        add(listOf("pincée", TSP, "g"), "sel", "poivre", "muscade", "noix de muscade")
        add(listOf(TSP, "pincée"), "cannelle", "curry", "cumin", "paprika", "curcuma", "gingembre", "piment")
        add(listOf("sachet", "g", TSP), "levure", "sucre vanillé", "gélatine")
        add(listOf(TSP, "g", "pincée"), "bicarbonate")
        add(listOf("gousse"), "ail", "vanille")
        add(listOf("feuille"), "laurier", "sauge")
        add(listOf("brin", "botte"), "persil", "thym", "romarin", "ciboulette", "coriandre", "aneth")
        add(listOf("feuille", "botte", "brin"), "basilic", "menthe")
        add(listOf("pot", "g"), "yaourt", "mascarpone", "ricotta", "fromage blanc")
    }

    /** Cherche le nom entier, puis ses premiers mots : « farine de blé » suit « farine ». */
    fun unitsOf(key: String): List<String>? {
        val words = key.split(' ')
        return words.indices.reversed().firstNotNullOfOrNull { UNITS[words.take(it + 1).joinToString(" ")] }
    }
}
