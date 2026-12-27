package app.kotokoto.core

/** Mise en forme des recettes en français, sans dépendre d'Android. */
object RecipeText {

    private const val NBSP = '\u00A0'

    /** « 200 g de lardons fumés », « 2 oignons », « Un peu de poivre », « 10 cl d’huile ». */
    fun ingredientLine(ingredient: Ingredient): String {
        val name = ingredient.name.trim()
        val quantity = ingredient.quantity.trim()
        val unit = ingredient.unit.trim()
        val amount = listOf(quantity, unit).filter { it.isNotEmpty() }.joinToString(NBSP.toString())
        val line = when {
            name.isEmpty() -> amount
            amount.isEmpty() -> name
            unit.isEmpty() && isCount(quantity) -> "$amount$NBSP$name"
            else -> "$amount ${withPartitive(name)}"
        }
        return line.replaceFirstChar { it.uppercaseChar() }
    }

    /** « 45 min », « 1 h », « 1 h 20 ». */
    fun duration(minutes: Int): String {
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours == 0 -> "$rest${NBSP}min"
            rest == 0 -> "$hours${NBSP}h"
            else -> "$hours${NBSP}h$NBSP${rest.toString().padStart(2, '0')}"
        }
    }

    /** Un nombre se colle au nom (« 2 oignons »), le reste demande « de » (« un peu de poivre »). */
    private fun isCount(quantity: String): Boolean {
        val lower = quantity.lowercase()
        return lower.any { it.isDigit() || it in "½¼¾⅓⅔" } || lower in COUNT_WORDS
    }

    private fun withPartitive(name: String): String {
        val lower = name.lowercase()
        if (lower.startsWith("de ") || lower.startsWith("d’") || lower.startsWith("d'") ||
            lower.startsWith("du ") || lower.startsWith("des ")
        ) {
            return name
        }
        return if (elides(lower)) "d’$name" else "de $name"
    }

    private fun elides(lowerName: String): Boolean {
        val first = java.text.Normalizer.normalize(lowerName.take(1), java.text.Normalizer.Form.NFD).firstOrNull()
        return when (first) {
            'a', 'e', 'i', 'o', 'u', 'œ', 'æ' -> ASPIRATED_LIKE.none { lowerName.startsWith(it) }
            'h' -> ASPIRATED_H.none { lowerName.startsWith(it) }
            else -> false
        }
    }

    private val COUNT_WORDS = setOf(
        "un", "une", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix",
        "onze", "douze", "quelques", "plusieurs",
    )
    private val ASPIRATED_H = listOf("haricot", "hareng", "homard", "houmous", "hachis", "haché", "harissa", "haddock", "hot")
    private val ASPIRATED_LIKE = listOf("onze")
}
