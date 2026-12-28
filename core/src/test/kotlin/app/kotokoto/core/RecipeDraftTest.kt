package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeDraftTest {

    private val recipe = Recipe("r", "Cake aux olives", category = Category.APERITIF, ingredients = listOf(Ingredient("i", "olives", "100", "g")))

    @Test
    fun `une saisie se relit telle quelle`() {
        assertEquals(recipe, RecipeDraft.read(RecipeDraft.write(recipe)))
    }

    @Test
    fun `une categorie retiree ne fait pas perdre la saisie`() {
        val old = RecipeDraft.write(recipe).replace("APERITIF", "SNACK")
        assertEquals(recipe.copy(category = null), RecipeDraft.read(old))
    }

    @Test
    fun `un texte illisible ne donne pas de recette`() {
        assertNull(RecipeDraft.read("{"))
    }
}
