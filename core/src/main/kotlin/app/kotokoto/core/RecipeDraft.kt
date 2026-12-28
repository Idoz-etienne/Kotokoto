package app.kotokoto.core

import kotlinx.serialization.json.Json

/** La saisie en cours, gardée quand Android ferme l'app. */
object RecipeDraft {

    private val json = Json {
        ignoreUnknownKeys = true
        // Une catégorie retirée de l'app vaut « sans catégorie » : la saisie n'est pas perdue.
        coerceInputValues = true
    }

    fun write(recipe: Recipe): String = json.encodeToString(recipe)

    /** `null` si le texte n'est pas une recette. */
    fun read(text: String): Recipe? = runCatching { json.decodeFromString<Recipe>(text) }.getOrNull()
}
