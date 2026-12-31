package app.kotokoto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeSearchTest {

    private fun recipe(title: String, from: String = "", category: Category? = null, vararg ingredients: String) = Recipe(
        title,
        "",
        title,
        from,
        category,
        ingredients = ingredients.mapIndexed { index, name -> Ingredient("$title-$index", name) },
    )

    private val book = listOf(
        recipe("Crumble aux pommes", "Mamie Jeanne", Category.DESSERT, "pommes", "beurre"),
        recipe("Gratin dauphinois", "", Category.SIDE, "pommes de terre", "crème fraîche"),
        recipe("Œufs cocotte", "Léa", Category.STARTER, "œufs", "crème fraîche", "chorizo"),
        recipe("Tartiflette", "Mamie Jeanne", Category.MAIN, "pommes de terre", "lardons fumés"),
        recipe("Pain perdu"),
    )

    private fun titles(query: String, category: Category? = null) = RecipeSearch.find(book, query, category).map { it.recipe.title }

    @Test
    fun `sans recherche tout le carnet reste, dans le meme ordre`() {
        assertEquals(book.map { it.title }, titles("  "))
    }

    @Test
    fun `un debut de mot suffit, dans le titre ou un ingredient`() {
        assertEquals(listOf("Crumble aux pommes", "Gratin dauphinois", "Tartiflette"), titles("pom"))
        assertEquals(listOf("Gratin dauphinois"), titles("dauph"))
    }

    @Test
    fun `le milieu d un mot ne compte pas`() {
        assertEquals(emptyList<String>(), titles("rizo"))
    }

    @Test
    fun `ni les accents, ni les majuscules, ni le pluriel ne comptent`() {
        assertEquals(listOf("Gratin dauphinois", "Œufs cocotte"), titles("CREME"))
        assertEquals(listOf("Œufs cocotte"), titles("oeuf"))
        assertEquals(listOf("Tartiflette"), titles("lardon fume"))
        assertEquals(listOf("Pain perdu"), titles("pains"))
    }

    @Test
    fun `noix ne trouve pas noisette`() {
        val nuts = listOf(recipe("Salade", ingredients = arrayOf("noisettes")), recipe("Tarte", ingredients = arrayOf("noix")))
        assertEquals(listOf("Tarte"), RecipeSearch.find(nuts, "noix", null).map { it.recipe.title })
    }

    @Test
    fun `recette de trouve son auteur`() {
        assertEquals(listOf("Crumble aux pommes", "Tartiflette"), titles("jeanne"))
        assertEquals(listOf("Œufs cocotte"), titles("recette de Léa"))
    }

    @Test
    fun `tous les mots doivent repondre, meme a des endroits differents`() {
        assertEquals(listOf("Tartiflette"), titles("jeanne lardons"))
        assertEquals(emptyList<String>(), titles("tartiflette chorizo"))
    }

    @Test
    fun `la categorie se combine avec la recherche`() {
        assertEquals(listOf("Crumble aux pommes"), titles("pom", Category.DESSERT))
        assertEquals(listOf("Tartiflette"), titles("", Category.MAIN))
        assertEquals(emptyList<String>(), titles("pom", Category.STARTER))
    }

    @Test
    fun `l ingredient n est cite que si le reste n explique pas la reponse`() {
        val found = RecipeSearch.find(book, "pom", null).associate { it.recipe.title to it.with }
        assertEquals(emptyList<String>(), found["Crumble aux pommes"])
        assertEquals(listOf("pommes de terre"), found["Tartiflette"])
        assertEquals(listOf("lardons fumés"), RecipeSearch.find(book, "tartiflette lardons", null).single().with)
    }

    @Test
    fun `de la ponctuation seule ne trouve rien`() {
        assertEquals(emptyList<String>(), titles("?!"))
    }

    @Test
    fun `seules les categories du carnet sont proposees, dans leur ordre`() {
        assertEquals(listOf(Category.STARTER, Category.MAIN, Category.SIDE, Category.DESSERT), RecipeSearch.categories(book))
        assertEquals(emptyList<Category>(), RecipeSearch.categories(listOf(recipe("Pain perdu"))))
    }
}
