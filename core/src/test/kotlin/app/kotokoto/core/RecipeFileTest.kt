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

    private fun read(text: String) = RecipeFile.read(text)
    private val v1 get() = javaClass.getResource("/export-v1.json")!!.readText()

    @Test
    fun `US-10 US-11 la fourchette de personnes passe par le fichier`() {
        val text = RecipeFile.write(listOf(full.copy(servingsMax = 6)), Instant.EPOCH)
        val recipe = (read(text) as RecipeFileContent.Recipes).recipes.single()
        assertEquals(4 to 6, recipe.servings to recipe.servingsMax)
    }

    @Test
    fun `US-11 un fichier au format 1 se relit en entier`() {
        val recipes = (read(v1) as RecipeFileContent.Recipes).recipes
        val lines = full.ingredients.map { it.copy(id = "") }
        val steps = full.steps.map { it.copy(id = "") }
        assertEquals(full.copy(notebookId = "", ingredients = lines, steps = steps), recipes[0])
        assertEquals(Recipe("r2", "", "Citronnade", createdAt = 5, updatedAt = 5), recipes[1])
    }

    @Test
    fun `US-11 un champ ou une categorie inconnus ne perdent pas la recette`() {
        val text = v1.replace("\"DESSERT\"", "\"SNACK\"").replace("\"app\"", "\"nouveau\": [1], \"app\"")
        val recipe = (read("\uFEFF$text") as RecipeFileContent.Recipes).recipes[0]
        assertEquals("Œufs à la neige" to null, recipe.title to recipe.category)
    }

    @Test
    fun `US-11 un fichier etranger ou abime est illisible`() {
        val bad = listOf(
            "", "bonjour", "[]", "null", "{}", "{\"recipes\": []}", "\u0000PNG",
            v1.dropLast(20),
            v1.replace("\"kotokoto\"", "\"autre\""),
            v1.replace("\"app\": \"kotokoto\"", "\"app\": {}"),
            v1.replace("\"format\": 1", "\"format\": \"x\""),
            v1.replace("\"Citronnade\"", "\" \""),
            v1.replace("\"servings\": 4", "\"servings\": \"beaucoup\""),
        )
        bad.forEach { assertEquals(it.take(60), RecipeFileContent.Unreadable, read(it)) }
    }

    @Test
    fun `US-11 un fichier d une version plus recente est reconnu`() {
        assertEquals(RecipeFileContent.TooRecent, read("""{"app": "kotokoto", "format": 2, "autre": true}"""))
    }
}
