package app.kotokoto.core.dictation

import app.kotokoto.core.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewedDraftTest {

    private var ids = 0
    private fun review(draft: DraftRecipe) = ReviewedDraft.of(draft) { "id${++ids}" }

    @Test
    fun `US-17 la reponse de Gemini remplit le formulaire`() {
        val read = review(
            DraftRecipe(
                " Crumble ", "Mamie Jeanne", Category.DESSERT, 6, null, 35,
                listOf(
                    DraftIngredient("farine", "150", "grammes"),
                    DraftIngredient("sucre", null, null),
                    DraftIngredient("lait", " ", "cl"),
                    DraftIngredient(" ", "3", null),
                ),
                listOf("Couper les pommes.", " "),
                null,
            ),
        )
        val recipe = read.recipe
        assertEquals("Crumble", recipe.title)
        assertEquals("Mamie Jeanne", recipe.from)
        assertEquals(Category.DESSERT, recipe.category)
        assertEquals(6, recipe.servings)
        assertNull(recipe.prepMinutes)
        assertEquals(listOf("farine" to "g", "sucre" to "", "lait" to "cl"), recipe.ingredients.map { it.name to it.unit })
        assertEquals(listOf("Couper les pommes."), recipe.steps.map { it.text })
        val (_, sugar, milk) = recipe.ingredients
        assertEquals(setOf(sugar.id, milk.id), read.toComplete)
        // Une unité dite n'est jamais remplacée par une suggestion.
        assertEquals(setOf(sugar.id), read.suggestedUnits)
    }

    @Test
    fun `US-17 une fourchette de personnes dite est gardee`() {
        fun read(min: Int?, max: Int?) =
            review(DraftRecipe("Couscous", null, null, min, null, null, emptyList(), emptyList(), null, max)).recipe
                .let { it.servings to it.servingsMax }
        assertEquals(6 to 8, read(6, 8))
        assertEquals(6 to null, read(6, 6))
        assertEquals(6 to null, read(6, 0))
    }

    @Test
    fun `US-17 rien n est invente quand presque rien n est dit`() {
        val recipe = review(DraftRecipe(null, null, null, 0, -5, null, emptyList(), listOf("Mélanger."), null)).recipe
        assertEquals("", recipe.title)
        assertEquals("", recipe.from)
        assertNull(recipe.servings)
        assertNull(recipe.prepMinutes)
    }
}
