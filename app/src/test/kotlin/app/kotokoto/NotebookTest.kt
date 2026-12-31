package app.kotokoto

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tests système : l'app entière, de l'écran à la base de données. */
@RunWith(RobolectricTestRunner::class)
class NotebookTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    // US-02 : écrire une recette

    @Test
    fun `US-02 un titre suffit`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Clafoutis")
        taps("Enregistrer")
        sees("Modifier")
        assertEquals(listOf("Clafoutis"), recipes().map { it.title })
        // Le bouton Retour ramène au carnet, pas au formulaire.
        taps("Retour")
        sees("Écrire une recette")
        sees("Clafoutis")
    }

    @Test
    fun `US-02 tous les champs sont enregistres`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Clafoutis aux cerises")
        fills("Recette de", "Mamie Jeanne")
        scrollsAndTaps("Dessert")
        fills("Personnes", "6")
        fills("Préparation", "15")
        fills("Cuisson", "40 min")
        scrollsAndTaps("Ajouter un ingrédient")
        fills("Ingrédient", "cerises")
        fills("Quantité", "500")
        scrollsAndTaps("Ajouter une étape")
        fills("Étape 1", "Laver les cerises.")
        fills("Note", "Garder les noyaux.")
        compose.activity.capture("nouvelle-clair")
        taps("Enregistrer")
        sees("Modifier")

        val recipe = recipes().single()
        assertEquals("Mamie Jeanne", recipe.from)
        assertEquals(Category.DESSERT, recipe.category)
        assertEquals(listOf(6, 15, 40), listOf(recipe.servings, recipe.prepMinutes, recipe.cookMinutes))
        assertEquals(listOf("cerises", "500", "g"), recipe.ingredients.single().let { listOf(it.name, it.quantity, it.unit) })
        assertEquals("Laver les cerises.", recipe.steps.single().text)
        assertEquals("Garder les noyaux.", recipe.note)
    }

    @Test
    fun `US-02 une fourchette de personnes, du formulaire a la recette`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Couscous")
        fills("Personnes", "8-6")
        fills("Cuisson", "90")
        // En quittant le champ, la fourchette se remet dans l'ordre.
        sees("6-8")
        taps("Enregistrer")
        sees("Modifier")
        sees("6-8")
        val recipe = recipes().single()
        assertEquals(6 to 8, recipe.servings to recipe.servingsMax)
    }

    @Test
    fun `US-02 le clavier des personnes est numerique et propose le tiret`() = with(person) {
        fun asked(field: String): Int {
            compose.onNodeWithContentDescription(field).performScrollTo().performClick()
            compose.waitForIdle()
            val info = EditorInfo()
            compose.runOnUiThread { compose.activity.window.decorView.findFocus().onCreateInputConnection(info) }
            return info.inputType
        }
        taps("Écrire une recette")
        assertEquals(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED, asked("Personnes"))
        assertEquals(InputType.TYPE_CLASS_NUMBER, asked("Cuisson"))
    }

    @Test
    fun `US-02 sans titre l app dit ce qui manque`() = with(person) {
        taps("Écrire une recette")
        fills("Recette de", "Mamie Jeanne")
        taps("Enregistrer")
        sees("Donnez un titre pour enregistrer la recette.")
        compose.activity.capture("titre-manquant-clair")
        assertTrue(recipes().isEmpty())
        fills("Titre", "Clafoutis")
        seesNot("Donnez un titre pour enregistrer la recette.")
    }

    @Test
    fun `US-02 quitter avec une saisie en cours pose la question`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Clafoutis")
        pressesBack()
        sees("« Clafoutis » n’est pas encore dans votre carnet.")
        captureDialog("quitter-clair")
        taps("Continuer la saisie")
        seesNot("Garder cette recette ?")
        taps("Retour")
        taps("Quitter sans enregistrer")
        sees("Votre carnet vous attend")
        assertTrue(recipes().isEmpty())
    }

    @Test
    fun `US-02 enregistrer depuis la question garde la recette`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Clafoutis")
        pressesBack()
        sees("Garder cette recette ?")
        taps("Enregistrer")
        sees("Modifier")
        assertEquals(1, recipes().size)
    }

    @Test
    fun `US-02 quitter une page vide ne pose pas de question`() = with(person) {
        taps("Écrire une recette")
        scrollsAndTaps("Ajouter un ingrédient")
        pressesBack()
        sees("Votre carnet vous attend")
    }

    @Test
    fun `US-02 la saisie survit a la fermeture de l app par Android`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Clafoutis")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        sees("Clafoutis")
    }

    // US-03 : lire mes recettes

    @Test
    fun `US-03 la liste est triee et resume chaque recette`() = with(person) {
        has(tartiflette, *others)
        sees("Recette de Mamie Jeanne · 55\u00A0min")
        sees("1\u00A0h\u00A020")
        val tops = listOf("Cake aux olives", "Citronnade", "Gâteau au yaourt", "Gratin dauphinois", "Soupe au potiron", "Tartiflette")
            .map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        compose.activity.capture("carnet-clair")
    }

    @Test
    fun `US-03 une recette s ouvre en entier`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        sees("1\u00A0kg de pommes de terre")
        sees("Un peu de poivre")
        sees("Enfourner 25 min à 200 °C.")
        sees("À servir avec une salade verte.")
        compose.activity.capture("lecture-clair")
    }

    @Test
    fun `US-03 un champ vide ne s affiche pas`() = with(person) {
        has(tartiflette.copy(from = "", category = null, servings = null, prepMinutes = null, cookMinutes = null, ingredients = emptyList(), steps = emptyList(), note = ""))
        taps("Tartiflette")
        sees("Modifier")
        listOf("Personnes", "Préparation", "Cuisson", "Ingrédients", "Étapes", "Note").forEach { seesNot(it) }
    }

    // US-04 : corriger une recette

    @Test
    fun `US-04 une correction s enregistre seule et s annule`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Titre", "Tartiflette de Noël")
        leavesField()
        sees("Modification enregistrée")
        compose.activity.capture("modifier-clair")
        eventually("titre corrigé") { it.single().title == "Tartiflette de Noël" }
        taps("Annuler")
        eventually("titre rétabli") { it.single().title == "Tartiflette" }
        seesNot("Modification enregistrée")
    }

    @Test
    fun `US-04 un texte ne s enregistre qu en quittant son champ`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Titre", "Tartiflette de Noël")
        waits(3_000)
        seesNot("Modification enregistrée")
        assertEquals("Tartiflette", recipes().single().title)
        compose.onNode(hasContentDescription("Titre") and hasSetTextAction()).performImeAction()
        sees("Modification enregistrée")
        eventually("titre corrigé") { it.single().title == "Tartiflette de Noël" }
    }

    @Test
    fun `US-04 un texte en cours est garde quand l app passe en arriere-plan`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Note", "À finir.")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        eventually("note gardée") { it.single().note == "À finir." }
    }

    @Test
    fun `US-04 annuler disparait apres 5 secondes`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Note", "Avec des cornichons.")
        leavesField()
        sees("Annuler")
        waits(4_000)
        sees("Annuler")
        waits(1_500)
        seesNot("Annuler")
        eventually("note gardée") { it.single().note == "Avec des cornichons." }
    }

    @Test
    fun `US-04 revenir aussitot ne perd pas la derniere lettre`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Note", "Dernière minute.")
        pressesBack()
        sees("Dernière minute.")
    }

    @Test
    fun `US-04 un titre efface garde l ancien`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Titre", "")
        sees("Donnez un titre. En attendant, l’ancien est gardé.")
        pressesBack()
        sees("Tartiflette")
        assertEquals("Tartiflette", recipes().single().title)
    }

    @Test
    fun `US-02 et US-04 retirer et reordonner`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        tapsIcon("Retirer 2\u00A0oignons")
        accessibilityAction("Déplacer Étape 5", "Monter")
        pressesBack()
        eventually("ordre changé") { all ->
            val r = all.single()
            r.ingredients.none { it.name == "oignons" } && r.steps.map { it.id } == listOf("s1", "s2", "s3", "s5", "s4")
        }
    }

    @Test
    fun `US-02 deplacer une ligne par sa poignee`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        seesIcon("Déplacer 1\u00A0kg de pommes de terre")
        val handle = compose.onNodeWithContentDescription("Déplacer 1\u00A0kg de pommes de terre")
        handle.performTouchInput {
            down(center)
            repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(0f, 10.dp.toPx())) }
            up()
        }
        pressesBack()
        eventually("ingrédient descendu") { all ->
            all.single().ingredients.let { list -> list.size == 6 && list.indexOfFirst { it.id == "i1" } in 1..3 }
        }
    }

    // US-05 : supprimer une recette

    @Test
    fun `US-05 la confirmation dit ce qui sera perdu`() = with(person) {
        has(tartiflette, others.first())
        taps("Tartiflette")
        taps("Modifier")
        scrollsAndTaps("Supprimer la recette")
        sees("La recette, ses 6 ingrédients et ses 5 étapes seront effacés de ce téléphone. Vous ne pourrez pas récupérer la recette.")
        captureDialog("supprimer-clair")
        taps("Garder la recette")
        assertEquals(2, recipes().size)
        scrollsAndTaps("Supprimer la recette")
        taps("Supprimer")
        sees("Citronnade")
        eventually("recette supprimée") { all -> all.map { it.title } == listOf("Citronnade") }
    }

    @Test
    fun `US-05 une correction en attente ne ressuscite pas la recette`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        taps("Modifier")
        fills("Note", "Trop tard.")
        scrollsAndTaps("Supprimer la recette")
        taps("Supprimer")
        waits(2_000)
        sees("Votre carnet vous attend")
        assertTrue(recipes().isEmpty())
    }

    // US-24 : classer un apéritif

    @Test
    fun `US-24 les categories sont dans l ordre, Aperitif en premier`() = with(person) {
        taps("Écrire une recette")
        fills("Titre", "Cake aux olives")
        val names = listOf("Apéritif", "Entrée", "Plat", "Accompagnement", "Dessert", "Boisson", "Base et sauce")
        assertEquals(
            names,
            compose.onAllNodes(isToggleable()).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].joinToString("") },
        )
        seesNot("Goûter")
        scrollsAndTaps("Apéritif")
        compose.activity.capture("categories-clair")
        taps("Enregistrer")
        sees("Modifier")
        sees("Apéritif")
        assertEquals(Category.APERITIF, recipes().single().category)
    }

    // Captures en sombre

    @Test
    @Config(qualifiers = "+night")
    fun `US-01 les ecrans du carnet en sombre`() = with(person) {
        has(tartiflette, *others)
        sees("Tartiflette")
        compose.activity.capture("carnet-sombre")
        taps("Tartiflette")
        sees("Note")
        compose.activity.capture("lecture-sombre")
        taps("Modifier")
        sees("Supprimer la recette")
        compose.onNodeWithText("Modifier la recette").assertIsDisplayed()
        compose.activity.capture("modifier-sombre")
    }
}
