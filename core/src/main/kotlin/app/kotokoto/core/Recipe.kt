package app.kotokoto.core

import kotlinx.serialization.Serializable

/** Catégories fixes du carnet, dans l'ordre d'affichage du formulaire. */
@Serializable
enum class Category {
    APERITIF,
    STARTER,
    MAIN,
    SIDE,
    DESSERT,
    DRINK,
    BASE,
}

/**
 * Un ingrédient. La quantité et l'unité restent du texte : « 1/2 », « un peu », « 2 ou 3 »
 * sont des réponses valables dans une recette de famille.
 */
@Serializable
data class Ingredient(
    val id: String,
    val name: String = "",
    val quantity: String = "",
    val unit: String = "",
) {
    val isBlank: Boolean get() = name.isBlank() && quantity.isBlank() && unit.isBlank()
}

@Serializable
data class Step(
    val id: String,
    val text: String = "",
) {
    val isBlank: Boolean get() = text.isBlank()
}

/**
 * Une recette. Seul le titre est obligatoire.
 *
 * Les identifiants sont uniques partout, et chaque recette appartient à un carnet :
 * c'est ce qui permettra d'ajouter les familles sans convertir les données.
 */
@Serializable
data class Recipe(
    val id: String,
    val notebookId: String,
    val title: String = "",
    val from: String = "",
    val category: Category? = null,
    val servings: Int? = null,
    /** Le haut de la fourchette : « 6-8 » donne 6 et 8. */
    val servingsMax: Int? = null,
    val prepMinutes: Int? = null,
    val cookMinutes: Int? = null,
    val ingredients: List<Ingredient> = emptyList(),
    val steps: List<Step> = emptyList(),
    val note: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
) {
    /** Préparation et cuisson réunies, ou `null` si aucune des deux n'est connue. */
    val totalMinutes: Int?
        get() = if (prepMinutes == null && cookMinutes == null) null else (prepMinutes ?: 0) + (cookMinutes ?: 0)

    val hasTitle: Boolean get() = title.isNotBlank()

    /** La recette telle qu'on l'enregistre : espaces superflus et lignes vides retirés. */
    fun cleaned(): Recipe = copy(
        title = title.trim(),
        from = from.trim(),
        note = note.trim(),
        ingredients = ingredients
            .map { it.copy(name = it.name.trim(), quantity = it.quantity.trim(), unit = it.unit.trim()) }
            .filterNot { it.isBlank },
        steps = steps.map { it.copy(text = it.text.trim()) }.filterNot { it.isBlank },
    )

    /** Vrai si la personne a saisi quelque chose, même une seule lettre. */
    val hasContent: Boolean
        get() = cleaned().let {
            it.title.isNotEmpty() || it.from.isNotEmpty() || it.note.isNotEmpty() ||
                it.category != null || it.servings != null || it.prepMinutes != null || it.cookMinutes != null ||
                it.ingredients.isNotEmpty() || it.steps.isNotEmpty()
        }

    /** Compare le contenu, sans les dates ni les lignes vides. */
    fun sameContentAs(other: Recipe): Boolean =
        cleaned().copy(createdAt = 0, updatedAt = 0) == other.cleaned().copy(createdAt = 0, updatedAt = 0)
}
