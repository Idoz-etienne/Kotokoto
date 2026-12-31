package app.kotokoto.core.dictation

import app.kotokoto.core.Category
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ce que Gemini tire d'une dictée. Tout ce qui n'a pas été dit vaut `null` : rien n'est deviné. */
@Serializable
data class DraftRecipe(
    val title: String?,
    /** « La recette de Mamie Jeanne ». */
    val from: String? = null,
    val category: Category? = null,
    val servings: Int?,
    @SerialName("prep_minutes") val prepMinutes: Int?,
    @SerialName("cook_minutes") val cookMinutes: Int?,
    val ingredients: List<DraftIngredient>,
    val steps: List<String>,
    val note: String?,
    /** Le haut de la fourchette, « 6 à 8 personnes ». */
    @SerialName("servings_max") val servingsMax: Int? = null,
)

@Serializable
data class DraftIngredient(
    val name: String,
    /** « 150 », « 1/2 », « un peu »… ou `null` si aucune quantité n'a été dite : à compléter. */
    val quantity: String?,
    val unit: String?,
)
