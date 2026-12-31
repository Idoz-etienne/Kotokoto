package app.kotokoto

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.Category
import app.kotokoto.core.Ingredient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tests système : retrouver une recette, et la lire en cuisinant. */
@RunWith(RobolectricTestRunner::class)
class SearchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    private val crumble = tartiflette.copy(
        id = "crumble",
        title = "Crumble aux pommes",
        category = Category.DESSERT,
        ingredients = listOf(Ingredient("p", "pommes", "6")),
        steps = emptyList(),
    )

    private fun chip(name: String) = compose.onNode(hasText(name) and isToggleable())

    private fun togglesCategory(name: String) {
        chip(name).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun screenStaysOn(view: View = compose.activity.window.decorView): Boolean =
        view.keepScreenOn || (view is ViewGroup && (0 until view.childCount).any { screenStaysOn(view.getChildAt(it)) })

    @Test
    fun `US-07 un mot trouve un titre ou un ingredient, et dit pourquoi`() = with(person) {
        has(tartiflette, crumble, others[0], others[1])
        compose.activity.capture("recherche-clair")
        fills("Rechercher", "POM")
        seesNot("Citronnade")
        sees("Crumble aux pommes")
        sees("Tartiflette")
        sees("Avec : pommes de terre")
        compose.activity.capture("recherche-mot-clair")
        tapsHeaderIcon("Effacer la recherche")
        sees("Citronnade")
    }

    @Test
    fun `US-07 sans resultat l app propose d effacer la recherche`() = with(person) {
        has(tartiflette, crumble, others[0], others[1])
        fills("Rechercher", "rhubarbe")
        sees("Rien pour « rhubarbe »")
        compose.activity.capture("recherche-vide-clair")
        taps("Effacer la recherche")
        sees("Tartiflette")
        seesNot("Rien pour « rhubarbe »")
    }

    @Test
    fun `US-07 la recherche est gardee au retour d une recette`() = with(person) {
        has(tartiflette, crumble, others[0], others[1])
        fills("Rechercher", "lardons")
        seesNot("Crumble aux pommes")
        taps("Tartiflette")
        sees("Étapes")
        taps("Retour")
        sees("Tartiflette")
        seesNot("Crumble aux pommes")
    }

    @Test
    fun `US-07 toucher a cote du champ ou une categorie ferme le clavier`(): Unit = with(person) {
        has(tartiflette, crumble)
        val field = compose.onNode(hasContentDescription("Rechercher") and hasSetTextAction())
        field.performClick()
        field.assertIsFocused()
        compose.onNodeWithText("Les recettes de famille").performTouchInput { click() }
        field.assertIsNotFocused()
        field.performClick()
        field.assertIsFocused()
        togglesCategory("Dessert")
        field.assertIsNotFocused()
    }

    @Test
    fun `US-02 toucher a cote d un champ de la recette ferme le clavier`(): Unit = with(person) {
        has(tartiflette)
        taps("Écrire une recette")
        val field = compose.onNode(hasContentDescription("Titre") and hasSetTextAction())
        field.performClick()
        field.assertIsFocused()
        compose.onNodeWithText("Nouvelle recette").performTouchInput { click() }
        field.assertIsNotFocused()
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-08 une categorie se combine avec un mot`() = with(person) {
        has(tartiflette, crumble, others[0], others[1])
        togglesCategory("Dessert")
        chip("Dessert").assertIsOn()
        seesNot("Tartiflette")
        sees("Gâteau au yaourt")
        fills("Rechercher", "pom")
        seesNot("Gâteau au yaourt")
        sees("Crumble aux pommes")
        compose.activity.capture("recherche-filtre-sombre")
        togglesCategory("Dessert")
        chip("Dessert").assertIsOff()
        sees("Tartiflette")
    }

    @Test
    fun `US-08 supprimer la derniere recette d une categorie rend tout le carnet`() = with(person) {
        has(tartiflette, crumble)
        togglesCategory("Plat")
        seesNot("Crumble aux pommes")
        taps("Tartiflette")
        taps("Modifier")
        scrollsAndTaps("Supprimer la recette")
        taps("Supprimer")
        sees("Crumble aux pommes")
        seesNot("Tartiflette")
    }

    @Test
    fun `US-09 l ecran reste allume tant qu une recette est ouverte`() = with(person) {
        has(tartiflette)
        assertFalse(screenStaysOn())
        taps("Tartiflette")
        sees("Étapes")
        assertTrue(screenStaysOn())
        taps("Retour")
        sees("Écrire une recette")
        assertFalse(screenStaysOn())
    }
}
