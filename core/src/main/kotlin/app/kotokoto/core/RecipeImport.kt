package app.kotokoto.core

/** Une recette du fichier qui ressemble à une recette du carnet, sans être la même. Elle s'ajoute sous [newTitle]. */
data class DifferentRecipe(val title: String, val newTitle: String)

/**
 * Ce qu'un fichier changerait dans le carnet. Les recettes du carnet ne changent jamais :
 * on ajoute, on n'écrase pas.
 */
data class ImportPlan(val total: Int, val added: List<Recipe>, val different: List<DifferentRecipe>) {
    val new: Int get() = added.size - different.size
    val known: Int get() = total - added.size
}

object RecipeImport {

    /**
     * Compare les recettes du [file] avec le [notebook].
     *
     * Une recette au contenu identique est déjà là, quels que soient son identifiant et ses dates.
     * Même identifiant ou même titre, mais autre contenu : elle est différente et reçoit un titre de [rename],
     * avec un numéro à partir de 1 tant que le titre est pris.
     */
    fun plan(file: List<Recipe>, notebook: List<Recipe>, newId: () -> String, rename: (String, Int) -> String): ImportPlan {
        val contents = notebook.mapTo(mutableSetOf()) { it.content() }
        val yourIds = notebook.mapTo(mutableSetOf()) { it.id }
        val yourTitles = notebook.mapTo(mutableSetOf()) { it.title.key() }
        val ids = yourIds.toMutableSet()
        val titles = (notebook + file).mapTo(mutableSetOf()) { it.title.key() }
        val different = mutableListOf<DifferentRecipe>()

        val added = file.mapNotNull { raw ->
            val recipe = raw.cleaned()
            if (recipe.content() in contents) return@mapNotNull null
            var title = recipe.title
            if (recipe.id in yourIds || title.key() in yourTitles) {
                var number = 1
                title = rename(recipe.title, number)
                while (title.key() in titles) {
                    // Le même fichier, importé une deuxième fois : rien à ajouter non plus.
                    if (recipe.copy(title = title).content() in contents) return@mapNotNull null
                    title = rename(recipe.title, ++number)
                }
                titles += title.key()
                different += DifferentRecipe(recipe.title, title)
            }
            recipe.copy(
                id = if (recipe.id.isNotBlank() && ids.add(recipe.id)) recipe.id else newId().also { ids += it },
                notebookId = "",
                title = title,
                ingredients = recipe.ingredients.map { it.copy(id = newId()) },
                steps = recipe.steps.map { it.copy(id = newId()) },
            )
        }
        return ImportPlan(file.size, added, different)
    }

    private fun String.key() = trim().lowercase()

    /** Ce que la personne a écrit, sans les identifiants ni les dates. */
    private fun Recipe.content() = cleaned().let { clean ->
        clean.copy(
            id = "",
            notebookId = "",
            createdAt = 0,
            updatedAt = 0,
            ingredients = clean.ingredients.map { it.copy(id = "") },
            steps = clean.steps.map { it.copy(id = "") },
        )
    }
}
