package app.kotokoto.core

/** Une recette trouvée. [with] liste les ingrédients qui l'ont fait trouver, quand ni son titre ni son auteur n'y suffisent. */
data class Found(val recipe: Recipe, val with: List<String> = emptyList())

/** Chercher dans le carnet par le titre, un ingrédient ou « recette de ». */
object RecipeSearch {

    /** Les catégories présentes dans le carnet, dans leur ordre habituel. */
    fun categories(recipes: List<Recipe>): List<Category> = recipes.mapNotNull { it.category }.distinct().sorted()

    /** Les recettes qui répondent à tous les mots de [query] et à [category], dans l'ordre reçu. */
    fun find(recipes: List<Recipe>, query: String, category: Category?): List<Found> {
        val asked = words(query)
        // Des signes sans lettre ni chiffre ne désignent aucune recette.
        if (asked.isEmpty() && query.isNotBlank()) return emptyList()
        return recipes.filter { category == null || it.category == category }.mapNotNull { match(it, asked) }
    }

    private fun match(recipe: Recipe, asked: List<String>): Found? {
        val from = if (recipe.from.isEmpty()) emptyList() else words("recette de ${recipe.from}")
        val visible = words(recipe.title) + from
        val hidden = asked.filterNot { word -> visible.any { answers(it, word) } }
        val ingredients = recipe.ingredients.associate { it.name to words(it.name) }
        if (!hidden.all { word -> ingredients.values.any { name -> name.any { answers(it, word) } } }) return null
        return Found(recipe, ingredients.filterValues { name -> hidden.any { word -> name.any { answers(it, word) } } }.keys.toList())
    }

    /** Un début de mot suffit pendant la saisie, et le pluriel ne compte pas. */
    private fun answers(word: String, asked: String): Boolean = word.startsWith(asked) || singular(word) == singular(asked)
}
