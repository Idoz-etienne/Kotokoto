package app.kotokoto.core.dictation

import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import app.kotokoto.core.Servings
import app.kotokoto.core.Step
import app.kotokoto.core.Units
import kotlinx.serialization.Serializable

/** La recette dictée, au fil de sa relecture. */
@Serializable
data class ReviewedDraft(
    val recipe: Recipe,
    /** Les ingrédients dont la quantité n'a pas été dite. */
    val toComplete: Set<String> = emptySet(),
    /** Les ingrédients dont l'unité suit encore les suggestions. */
    val suggestedUnits: Set<String> = emptySet(),
) {
    companion object {
        /** Prépare la réponse de Gemini pour le formulaire. Ce qui n'a pas été dit reste vide. */
        fun of(draft: DraftRecipe, newId: () -> String): ReviewedDraft {
            val ingredients = draft.ingredients.filter { it.name.isNotBlank() }.map {
                // « grammes » devient « g », pour retrouver l'unité dans la liste du formulaire.
                Ingredient(newId(), it.name.trim(), it.quantity.orEmpty().trim(), Units.canonical(it.unit.orEmpty()))
            }
            val toComplete = ingredients.filter { it.quantity.isEmpty() }
            val servings = Servings.range(Servings.text(draft.servings?.takeIf { it > 0 }, draft.servingsMax?.takeIf { it > 0 }))
            return ReviewedDraft(
                Recipe(
                    id = newId(),
                    notebookId = "",
                    title = draft.title.orEmpty().trim(),
                    from = draft.from.orEmpty().trim(),
                    category = draft.category,
                    servings = servings.first,
                    servingsMax = servings.second,
                    prepMinutes = draft.prepMinutes?.takeIf { it > 0 },
                    cookMinutes = draft.cookMinutes?.takeIf { it > 0 },
                    ingredients = ingredients,
                    steps = draft.steps.filter { it.isNotBlank() }.map { Step(newId(), it.trim()) },
                    note = draft.note.orEmpty().trim(),
                ),
                toComplete = toComplete.map { it.id }.toSet(),
                suggestedUnits = toComplete.filter { it.unit.isEmpty() }.map { it.id }.toSet(),
            )
        }
    }
}
