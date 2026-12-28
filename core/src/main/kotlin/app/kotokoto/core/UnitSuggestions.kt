package app.kotokoto.core

import java.text.Normalizer

/**
 * Propose les unités d'un ingrédient (US-23).
 *
 * @param past les ingrédients de toutes les recettes du carnet, du plus récent au plus ancien :
 * à nombre d'usages égal, l'unité la plus récente passe devant.
 */
class UnitSuggestions(past: List<Ingredient>) {

    /** Pour chaque ingrédient, ses unités de la plus utilisée à la moins utilisée. */
    private val habits: Map<String, List<String>> = past
        // « un peu de sel » ne dit rien de l'unité habituelle du sel.
        .filter { it.name.isNotBlank() && Quantities.isNumber(it.quantity) }
        .groupBy { key(it.name) }
        .mapValues { (_, uses) ->
            uses.groupingBy { Units.canonical(it.unit) }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        }

    /**
     * Les suggestions à montrer en tête de liste, 4 au maximum, la meilleure d'abord :
     * les habitudes du carnet complétées par les unités liées, sinon la liste intégrée, sinon les
     * unités liées à [chosen], l'unité que la personne vient de choisir pour un ingrédient nouveau.
     */
    fun forIngredient(name: String, chosen: String = Units.NONE): List<String> {
        if (name.isBlank()) return emptyList()
        val usual = habits[key(name)]
        val suggestions = when {
            usual != null -> usual + usual.firstNotNullOfOrNull { unit -> Units.linkedTo(unit).ifEmpty { null } }.orEmpty()
            else -> CommonIngredients.unitsOf(key(name)) ?: Units.linkedTo(chosen)
        }
        return suggestions.distinct().take(MAX)
    }

    /**
     * L'unité à afficher quand le nom ou la quantité change. Une unité choisie à la main ne bouge
     * plus. Sans nombre (« un peu », ou rien), il n'y a pas d'unité à proposer.
     */
    fun unitFor(ingredient: Ingredient, chosenByHand: Boolean): String = when {
        chosenByHand -> ingredient.unit
        !Quantities.isNumber(ingredient.quantity) -> Units.NONE
        else -> forIngredient(ingredient.name).firstOrNull() ?: Units.NONE
    }

    companion object {
        const val MAX = 4

        private val ACCENTS = Regex("\\p{Mn}+")
        private val SEPARATORS = Regex("[^a-z0-9]+")

        /** « Œufs », « oeuf » et « ŒUF » désignent le même ingrédient. */
        internal fun key(name: String): String =
            Normalizer.normalize(name.lowercase().replace("œ", "oe"), Normalizer.Form.NFD)
                .replace(ACCENTS, "")
                .split(SEPARATORS)
                .filter { it.isNotEmpty() }
                .joinToString(" ") { if (it.length > 3) it.trimEnd('s', 'x') else it }
    }
}
