package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeTest {

    private val empty = Recipe(id = "r", notebookId = "n")

    @Test
    fun `le temps total additionne ce qui est connu`() {
        assertNull(empty.totalMinutes)
        assertEquals(30, empty.copy(prepMinutes = 30).totalMinutes)
        assertEquals(55, empty.copy(prepMinutes = 30, cookMinutes = 25).totalMinutes)
    }

    @Test
    fun `seul le titre est obligatoire`() {
        assertFalse(empty.copy(title = "  ").hasTitle)
        assertTrue(empty.copy(title = "Tartiflette").hasTitle)
    }

    @Test
    fun `l enregistrement retire les lignes vides et les espaces`() {
        val recipe = empty.copy(
            title = " Tartiflette ",
            ingredients = listOf(Ingredient("a", " oignons ", "2"), Ingredient("b", "  ")),
            steps = listOf(Step("s", ""), Step("t", " Cuire. ")),
        ).cleaned()
        assertEquals("Tartiflette", recipe.title)
        assertEquals(listOf(Ingredient("a", "oignons", "2")), recipe.ingredients)
        assertEquals(listOf(Step("t", "Cuire.")), recipe.steps)
    }

    @Test
    fun `une quantite sans nom n est pas perdue`() {
        val kept = Ingredient("a", quantity = "200", unit = "g")
        assertEquals(listOf(kept), empty.copy(ingredients = listOf(kept)).cleaned().ingredients)
    }

    @Test
    fun `une ligne vide ne compte pas comme une saisie`() {
        assertFalse(empty.copy(ingredients = listOf(Ingredient("a"))).hasContent)
        assertTrue(empty.copy(from = "Mamie Jeanne").hasContent)
        assertTrue(empty.copy(category = Category.DESSERT).hasContent)
    }

    @Test
    fun `les dates ne comptent pas dans la comparaison`() {
        assertTrue(empty.sameContentAs(empty.copy(updatedAt = 5, steps = listOf(Step("s")))))
        assertFalse(empty.sameContentAs(empty.copy(note = "x")))
    }

    @Test
    fun `le tri ignore les accents et les majuscules`() {
        val titles = listOf("Tartiflette", "éclairs", "Crumble", "endives", "Écrevisses")
        val sorted = titles.mapIndexed { i, t -> empty.copy(id = "$i", title = t) }.sortedByTitle().map { it.title }
        assertEquals(listOf("Crumble", "éclairs", "Écrevisses", "endives", "Tartiflette"), sorted)
    }
}
