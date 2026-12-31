package app.kotokoto

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.kotokoto.NotebookRobot.Companion.tartiflette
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
        sitsJustAboveKeyboard(field("Ingrédient"), field("Quantité"), hasContentDescription("Unité : Aucune unité"))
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
}
