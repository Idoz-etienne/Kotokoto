package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeImportTest {

    private var ids = 0
    private val rename = { title: String, number: Int -> if (number == 1) "$title (importée)" else "$title (importée $number)" }

    private fun recipe(id: String, title: String, note: String = "", step: String = "Cuire.") =
        Recipe(id, "", title, note = note, steps = listOf(Step("$id-1", step)), createdAt = 1, updatedAt = 1)

    private fun plan(file: List<Recipe>, notebook: List<Recipe>) = RecipeImport.plan(file, notebook, { "n${ids++}" }, rename)

    @Test
    fun `US-11 compte les nouvelles, les connues et les differentes`() {
        val notebook = listOf(recipe("a", "Tartiflette"), recipe("b", "Crumble"))
        val plan = plan(listOf(recipe("a", "Tartiflette", "sans oignon"), recipe("b", "Crumble"), recipe("c", "Soupe")), notebook)
        assertEquals(listOf(3, 1, 1, 1), listOf(plan.total, plan.new, plan.known, plan.different.size))
        assertEquals(listOf(DifferentRecipe("Tartiflette", "Tartiflette (importée)")), plan.different)
        assertEquals(listOf("Tartiflette (importée)", "Soupe"), plan.added.map { it.title })
    }

    @Test
    fun `US-11 aucune recette ajoutee ne prend un identifiant du carnet`() {
        val notebook = listOf(recipe("a", "Tartiflette"))
        val added = plan(listOf(recipe("a", "Tartiflette", "x"), recipe("a", "Autre"), recipe("c", "Soupe"), recipe("c", "Pain")), notebook).added
        assertEquals(4, added.map { it.id }.toSet().size)
        assertTrue("a" !in added.map { it.id })
        assertEquals("c", added.first { it.title == "Soupe" }.id)
        val lines = added.flatMap { it.steps }.map { it.id }
        assertEquals(lines.size, lines.toSet().size)
    }

    @Test
    fun `US-11 meme contenu, autre identifiant ou autres dates, c est la meme recette`() {
        val yours = recipe("a", "Crumble")
        assertEquals(1, plan(listOf(yours.copy(id = "z", createdAt = 9, updatedAt = 9)), listOf(yours)).known)
    }

    @Test
    fun `US-11 meme titre venu d une autre personne, la recette est differente`() {
        assertEquals("CRUMBLE (importée)", plan(listOf(recipe("z", "CRUMBLE", "x")), listOf(recipe("a", "Crumble"))).added.single().title)
    }

    @Test
    fun `US-11 importer deux fois le meme fichier n ajoute rien`() {
        val file = listOf(recipe("a", "Tartiflette", "x"), recipe("c", "Soupe"))
        val notebook = listOf(recipe("a", "Tartiflette"))
        val after = notebook + plan(file, notebook).added
        assertEquals(0, plan(file, after).added.size)
        // Une troisième version prend le numéro suivant.
        assertEquals("Tartiflette (importée 2)", plan(listOf(recipe("a", "Tartiflette", "y")), after).added.single().title)
    }

    @Test
    fun `US-11 dans un carnet vide, tout revient comme avant`() {
        // Deux recettes du même nom, et même deux copies exactes, étaient un choix de la personne.
        val file = listOf(recipe("a", "Crêpes"), recipe("b", "Crêpes", "x"), recipe("c", "Crêpes"))
        val plan = plan(file, emptyList())
        assertEquals(file.map { it.id to it.title }, plan.added.map { it.id to it.title })
        assertEquals(0, plan.different.size)
    }
}
