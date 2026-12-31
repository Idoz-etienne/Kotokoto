package app.kotokoto.core

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeFileTest {

    private val full = Recipe(
        id = "r1",
        notebookId = "carnet",
        title = "Œufs à la neige",
        from = "Mamie Jeanne",
        category = Category.DESSERT,
        servings = 4,
        prepMinutes = 30,
        cookMinutes = 10,
        ingredients = listOf(Ingredient("i1", "lait", "1/2", "l"), Ingredient("i2", "vanille", "un peu")),
        steps = listOf(Step("s1", "Monter les blancs."), Step("s2", "Dire « c’est prêt ».")),
        note = "Servir frais.",
        createdAt = 10,
        updatedAt = 20,
    )

    /** `export-v1.json` ne se corrige jamais : il ressemble aux fichiers déjà gardés par les gens. */
    @Test
    fun `US-10 le format 1 du fichier ne change pas`() {
        val simple = Recipe("r2", "carnet", "Citronnade", createdAt = 5, updatedAt = 5)
        val expected = javaClass.getResource("/export-v1.json")!!.readText().trim()
        assertEquals(expected, RecipeFile.write(listOf(full, simple), Instant.parse("2026-12-31T19:45:00.123Z")))
    }

    @Test
    fun `US-10 le fichier du carnet porte la date`() {
        assertEquals("kotokoto-2026-12-29.json", RecipeFile.name(LocalDate.of(2026, 12, 29)))
    }

    @Test
    fun `US-10 le fichier d une recette porte son titre, sans signe genant`() {
        fun name(title: String) = RecipeFile.name(full.copy(title = title))
        assertEquals("kotokoto-oeufs-a-la-neige.json", name("Œufs à la neige"))
        assertEquals("kotokoto-gateau-3-4-l-ete.json", name(" Gâteau 3/4 : « L’été » "))
        assertEquals("kotokoto-recette.json", name("煮物"))
        assertEquals("kotokoto-${"a".repeat(40)}.json", name("a".repeat(90)))
    }
}
