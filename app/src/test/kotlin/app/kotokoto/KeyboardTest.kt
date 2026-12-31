package app.kotokoto

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.kotokoto.NotebookRobot.Companion.tartiflette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tests système : ce qui se saisit reste visible au-dessus du clavier. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h780dp")
class KeyboardTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    private val keyboardHeight get() = (320 * compose.density.density).toInt()

    private fun field(name: String) = hasContentDescription(name) and hasSetTextAction()

    private fun keyboard(open: Boolean) {
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, if (open) keyboardHeight else 0))
                .setVisible(WindowInsetsCompat.Type.ime(), open)
                .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.waitForIdle()
    }

    private fun node(matcher: SemanticsMatcher): SemanticsNode = compose.onNode(matcher).fetchSemanticsNode()

    /** Le bas du bloc touche presque le clavier : rien n'est caché, rien ne traîne plus haut. */
    private fun sitsJustAboveKeyboard(vararg matchers: SemanticsMatcher) {
        val top = compose.activity.window.decorView.height - keyboardHeight
        val nodes = matchers.map(::node)
        nodes.forEach {
            val bottom = it.positionInRoot.y + it.size.height
            assertTrue("bas du champ $bottom, clavier $top", bottom <= top)
        }
        val gap = top - nodes.maxOf { it.positionInRoot.y + it.size.height }
        assertTrue("écart de $gap avec le clavier", gap <= 60 * compose.density.density)
    }

    @Test
    fun `US-23 un ingredient ajoute remonte en entier au-dessus du clavier`() = with(person) {
        has(tartiflette)
        opensRecipe("Tartiflette")
        taps("Modifier")
        scrollsAndTaps("Ajouter un ingrédient")
        keyboard(open = true)
        compose.onNode(field("Ingrédient")).assertIsFocused()
        sitsJustAboveKeyboard(field("Ingrédient"), field("Quantité"), hasContentDescription("Unité : Aucune unité"), hasText("Ajouter un ingrédient"))
        compose.activity.capture("ingredient-clavier-clair")
    }

    @Test
    fun `US-02 une etape ajoutee remonte au-dessus du clavier et le message n y couvre rien`() = with(person) {
        has(tartiflette)
        opensRecipe("Tartiflette")
        taps("Modifier")
        scrollsAndTaps("Ajouter une étape")
        keyboard(open = true)
        sitsJustAboveKeyboard(field("Étape 6"), hasText("Ajouter une étape"))
        compose.activity.capture("etape-clavier-clair")
        fills("Étape 6", "Servir")
        taps("Ajouter une étape")
        sees("Annuler")
        val message = node(hasText("Annuler")).positionInRoot.y
        val step = node(field("Étape 7"))
        assertTrue(step.positionInRoot.y + step.size.height <= message)
    }

    @Test
    fun `US-02 clavier ouvert le bouton Enregistrer laisse la place puis revient`() = with(person) {
        taps("Écrire une recette")
        compose.onNode(field("Titre")).performClick()
        sees("Enregistrer")
        keyboard(open = true)
        seesNot("Enregistrer")
        keyboard(open = false)
        sees("Enregistrer")
    }

    @Test
    fun `US-04 ranger le clavier enregistre le texte`() = with(person) {
        has(tartiflette)
        opensRecipe("Tartiflette")
        taps("Modifier")
        fills("Note", "Bien chaud.")
        keyboard(open = true)
        seesNot("Modification enregistrée")
        keyboard(open = false)
        sees("Modification enregistrée")
    }

    @Test
    fun `US-23 toucher a cote valide l ingredient et ferme son formulaire`() = with(person) {
        taps("Écrire une recette")
        scrollsAndTaps("Ajouter un ingrédient")
        fills("Ingrédient", "Farine")
        // La marge du bloc, juste à gauche du champ.
        compose.onNode(field("Ingrédient")).performTouchInput { click(Offset(-6 * density, centerY)) }
        compose.onNode(field("Ingrédient")).assertExists()
        compose.onNodeWithText("Ingrédients").performScrollTo().performTouchInput { click() }
        compose.onNode(field("Ingrédient")).assertDoesNotExist()
        sees("Farine")
    }

    @Test
    fun `US-02 passer a un autre champ valide l etape et ferme son formulaire`() = with(person) {
        has(tartiflette)
        opensRecipe("Tartiflette")
        taps("Modifier")
        scrollsAndTaps("Ajouter une étape")
        fills("Étape 6", "Servir")
        compose.onNode(field("Note")).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNode(field("Étape 6")).assertDoesNotExist()
        sees("6. Servir")
        eventually("étape enregistrée") { it.single().steps.last().text == "Servir" }
    }

    @Test
    fun `US-02 une ligne restee vide disparait en touchant a cote`() = with(person) {
        taps("Écrire une recette")
        scrollsAndTaps("Ajouter une étape")
        compose.onNodeWithText("Étapes").performScrollTo().performTouchInput { click() }
        compose.onNode(field("Étape 1")).assertDoesNotExist()
        compose.onNode(hasContentDescription("Déplacer", substring = true)).assertDoesNotExist()
    }

    private fun next(name: String) {
        compose.onNode(field(name)).performImeAction()
        compose.waitForIdle()
    }

    @Test
    fun `US-23 Suivant passe a la quantite puis ajoute un ingredient`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Crêpes")
        scrollsAndTaps("Ajouter un ingrédient")
        keyboard(open = true)
        fills("Ingrédient", "Farine")
        next("Ingrédient")
        compose.onNode(field("Quantité")).assertIsFocused()
        fills("Quantité", "250")
        next("Quantité")
        compose.onNode(field("Ingrédient")).assertIsFocused()
        sitsJustAboveKeyboard(field("Ingrédient"), field("Quantité"), hasText("Ajouter un ingrédient"))
        fills("Ingrédient", "Lait")
        keyboard(open = false)
        taps("Enregistrer")
        sees("Modifier")
        assertEquals(listOf("Farine", "Lait"), recipes().single().ingredients.map { it.name })
    }

    @Test
    fun `US-23 Suivant passe par l unite a ecrire`() = with(person) {
        taps("Écrire une recette")
        scrollsAndTaps("Ajouter un ingrédient")
        fills("Ingrédient", "Riz")
        choosesUnit("Aucune unité", "Autre unité")
        next("Quantité")
        compose.onNode(field("Votre unité")).assertIsFocused()
        fills("Votre unité", "bol")
        next("Votre unité")
        compose.onNode(field("Ingrédient")).assertIsFocused()
        sees("Bol de Riz")
    }

    @Test
    fun `US-02 Suivant ajoute une etape, sauf si celle en cours est vide`() = with(person) {
        taps("Écrire une recette")
        scrollsAndTaps("Ajouter une étape")
        keyboard(open = true)
        fills("Étape 1", "Mélanger")
        next("Étape 1")
        compose.onNode(field("Étape 2")).assertIsFocused()
        sees("1. Mélanger")
        next("Étape 2")
        compose.onNode(field("Étape 2")).assertIsFocused()
        compose.onNode(field("Étape 3")).assertDoesNotExist()
    }
}
