package app.kotokoto

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tests système : saisir un ingrédient, de l'écran à la base de données. */
@RunWith(RobolectricTestRunner::class)
class IngredientFormTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    private fun NotebookRobot.startsAnIngredient(name: String, quantity: String) {
        taps("Écrire une recette")
        fills("Titre", "Essai")
        scrollsAndTaps("Ajouter un ingrédient")
        fills("Ingrédient", name)
        fills("Quantité", quantity)
    }

    private fun NotebookRobot.savedIngredient(): List<String> {
        taps("Enregistrer")
        sees("Modifier")
        return recipes().first { it.title == "Essai" }.ingredients.single().let { listOf(it.name, it.quantity, it.unit) }
    }

    private fun recipe(id: String, vararg ingredients: Ingredient) = Recipe(id, "", "Recette $id", ingredients = ingredients.toList())

    @Test
    fun `US-23 l unite suggeree est preselectionnee et enregistree`() = with(person) {
        startsAnIngredient("Lait", "25")
        seesUnit("cl")
        sees("Unité suggérée")
        compose.activity.capture("unite-suggeree-clair")
        assertEquals(listOf("Lait", "25", "cl"), savedIngredient())
        sees("25\u00A0cl de Lait")
    }

    @Test
    fun `US-23 la liste donne le nom complet, suggestions en premier`() = with(person) {
        startsAnIngredient("Lait", "25")
        tapsIcon("Unité : cl")
        sees("Suggestions pour cet ingrédient")
        assertEquals(
            listOf(
                "Centilitre (cl)", "Millilitre (ml)", "Litre (l)",
                "Milligramme (mg)", "Gramme (g)", "Kilogramme (kg)", "Décilitre (dl)",
                "Cuillère à café (c. à café)", "Cuillère à soupe (c. à soupe)",
                "Pincée", "Feuille", "Botte", "Gousse", "Tranche", "Sachet", "Aucune unité", "Autre unité",
            ),
            unitChoices(),
        )
        capturesList("unite-liste-clair")
    }

    @Test
    fun `US-23 une unite choisie a la main n est plus remplacee`() = with(person) {
        startsAnIngredient("Lait", "1")
        choosesUnit("cl", "Litre (l)")
        seesUnit("l")
        seesNot("Unité suggérée")
        fills("Ingrédient", "Farine")
        fills("Quantité", "2")
        assertEquals(listOf("Farine", "2", "l"), savedIngredient())
    }

    @Test
    fun `US-23 une quantite en mots n a pas d unite`() = with(person) {
        startsAnIngredient("Lait", "25")
        seesUnit("cl")
        fills("Quantité", "un peu")
        seesUnit("Aucune unité")
        assertEquals(listOf("Lait", "un peu", ""), savedIngredient())
    }

    @Test
    fun `US-23 un ingredient inconnu propose les unites liees a mon choix`() = with(person) {
        startsAnIngredient("Fleurs de sureau", "1")
        tapsIcon("Unité : Aucune unité")
        sees("Toutes les unités")
        seesNot("Suggestions pour cet ingrédient")
        taps("Kilogramme (kg)")
        tapsIcon("Unité : kg")
        assertEquals(listOf("Kilogramme (kg)", "Gramme (g)", "Milligramme (mg)"), unitChoices().take(3))
    }

    @Test
    fun `US-23 une autre unite s ecrit et revient la fois suivante`() = with(person) {
        startsAnIngredient("Cannelle", "1")
        choosesUnit("c. à café", "Autre unité")
        fills("Votre unité", "bâton")
        sees("Elle vous sera proposée la prochaine fois pour « Cannelle ».")
        compose.activity.capture("unite-autre-clair")
        assertEquals(listOf("Cannelle", "1", "bâton"), savedIngredient())
        taps("Retour")
        taps("Écrire une recette")
        scrollsAndTaps("Ajouter un ingrédient")
        fills("Ingrédient", "cannelle")
        fills("Quantité", "2")
        seesUnit("bâton")
        sees("Unité suggérée")
    }

    @Test
    fun `US-23 mes habitudes passent devant`() = with(person) {
        has(
            recipe("1", Ingredient("a", "crème fraîche", "2", "c. à soupe")),
            recipe("2", Ingredient("b", "crème fraîche", "1", "c. à soupe")),
            recipe("3", Ingredient("c", "crème fraîche", "20", "cl")),
        )
        startsAnIngredient("Crème fraîche", "3")
        tapsIcon("Unité : c. à soupe")
        assertEquals(
            listOf("Cuillère à soupe (c. à soupe)", "Centilitre (cl)", "Décilitre (dl)", "Litre (l)"),
            unitChoices().take(4),
        )
    }

    @Test
    fun `US-23 une unite deja saisie reste telle quelle`() = with(person) {
        has(recipe("1", Ingredient("a", "farine", "200", "grammes")))
        taps("Recette 1")
        taps("Modifier")
        scrollsAndTaps("200\u00A0grammes de farine")
        seesUnit("Autre unité")
        fills("Quantité", "250")
        pressesBack()
        eventually("quantité corrigée, unité gardée") { all ->
            all.single().ingredients.single().let { it.quantity == "250" && it.unit == "grammes" }
        }
    }

    @Test
    fun `US-23 et US-02 le choix a la main survit a la fermeture par Android`() = with(person) {
        startsAnIngredient("Lait", "1")
        choosesUnit("cl", "Litre (l)")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        fills("Quantité", "2")
        seesUnit("l")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-23 la saisie d un ingredient en sombre`() = with(person) {
        has(tartiflette)
        startsAnIngredient("Lait", "25")
        seesUnit("cl")
        compose.activity.capture("unite-suggeree-sombre")
        tapsIcon("Unité : cl")
        sees("Suggestions pour cet ingrédient")
        capturesList("unite-liste-sombre")
    }
}
