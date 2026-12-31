package app.kotokoto

import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.rules.ActivityScenarioRule
import app.kotokoto.core.Category
import app.kotokoto.core.Ingredient
import app.kotokoto.core.Recipe
import app.kotokoto.core.Step
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.shadows.ShadowLooper

typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

/** Les gestes d'une personne dans l'app, pour que les tests se lisent comme les user stories. */
@OptIn(ExperimentalTestApi::class)
class NotebookRobot(private val compose: AppRule) {

    private val app get() = compose.activity.application as KotokotoApp

    fun sees(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), WAIT)

    fun seesPart(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), WAIT)

    fun seesNot(text: String) = compose.waitUntilDoesNotExist(hasText(text), WAIT)

    fun taps(text: String) {
        sees(text)
        compose.onAllNodesWithText(text).let { it[it.fetchSemanticsNodes().lastIndex] }.performClick()
        compose.waitForIdle()
    }

    fun scrollsTo(text: String) {
        sees(text)
        compose.onNodeWithText(text).performScrollTo()
        compose.waitForIdle()
    }

    fun scrollsAndTaps(text: String) {
        sees(text)
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    fun seesIcon(description: String) = compose.waitUntilAtLeastOneExists(hasContentDescription(description), WAIT)

    fun tapsIcon(description: String) {
        seesIcon(description)
        compose.onNodeWithContentDescription(description).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** L'en-tête de l'accueil ne défile pas toujours. */
    fun tapsHeaderIcon(description: String) {
        seesIcon(description)
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    fun goesToSettings() {
        backToTop()
        tapsHeaderIcon("Réglages")
        sees("Thème")
    }

    /** Depuis un carnet vide, une fois lu. */
    fun opensSettings() {
        sees("Votre carnet vous attend")
        goesToSettings()
    }

    fun fills(field: String, text: String) {
        val matcher = hasContentDescription(field) and hasSetTextAction()
        compose.waitUntilExactlyOneExists(matcher, WAIT)
        compose.onNode(matcher).performScrollTo().performTextReplacement(text)
        compose.waitForIdle()
    }

    /** Touche à côté du champ en cours de correction. */
    fun leavesField() {
        compose.onNodeWithText("Modifier la recette").performScrollTo().performTouchInput { click() }
        compose.waitForIdle()
    }

    /** Le champ de l'unité, fermé, montre [unit]. */
    fun seesUnit(unit: String) = seesIcon("Unité : $unit")

    /** Ouvre la liste des unités, qui montre [current], et y touche [label]. */
    fun choosesUnit(current: String, label: String) {
        tapsIcon("Unité : $current")
        sees(label)
        compose.onNode(hasText(label) and isSelectable()).performScrollTo().performClick()
        compose.waitForIdle()
    }

    fun capturesList(name: String) = capturesWindowOf(isSelectable(), name)

    /** Une liste s'ouvre dans sa propre fenêtre, absente de la capture de l'écran. */
    fun capturesWindowOf(content: SemanticsMatcher, name: String) {
        val list = compose.onAllNodes(content).fetchSemanticsNodes().first().root as ViewRootForTest
        captureView(name, list.view.rootView)
    }

    /** Les choix de la liste ouverte, de haut en bas. */
    fun unitChoices(): List<String> = compose.onAllNodes(isSelectable()).fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .map { node -> node.config[SemanticsProperties.Text].joinToString("") }

    fun accessibilityAction(description: String, action: String) {
        seesIcon(description)
        val node = compose.onNodeWithContentDescription(description).performScrollTo()
        val custom = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread { custom.first { it.label == action }.action() }
        compose.waitForIdle()
    }

    fun pressesBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    fun waits(millis: Long) {
        ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)
        compose.waitForIdle()
    }

    fun recipes(): List<Recipe> = runBlocking { app.recipes.observeAll().first() }

    /** Le carnet contient déjà ces recettes, et l'écran les montre. */
    fun has(vararg recipes: Recipe) {
        runBlocking { recipes.forEach { app.recipes.save(it) } }
        sees("Écrire une recette")
        recipes.forEach { findsRecipe(it.title) }
        backToTop()
    }

    /** Fait défiler le carnet jusqu'à cette recette. */
    fun findsRecipe(title: String) {
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), WAIT)
        compose.waitUntil("« $title » dans le carnet", WAIT) {
            runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title)) }.isSuccess
        }
    }

    fun opensRecipe(title: String) {
        findsRecipe(title)
        taps(title)
    }

    /** Un carnet vide ne défile pas. */
    private fun backToTop() {
        val list = compose.onAllNodes(hasScrollToNodeAction())
        if (list.fetchSemanticsNodes().isNotEmpty()) list.onFirst().performScrollToIndex(0)
        compose.waitForIdle()
    }

    /** Attend que le carnet enregistré réponde à la condition. */
    fun eventually(what: String, condition: (List<Recipe>) -> Boolean) {
        compose.waitUntil(what, WAIT) { condition(recipes()) }
    }

    companion object {
        const val WAIT = 10_000L

        val tartiflette = Recipe(
            id = "tartiflette",
            notebookId = "",
            title = "Tartiflette",
            from = "Mamie Jeanne",
            category = Category.MAIN,
            servings = 4,
            prepMinutes = 30,
            cookMinutes = 25,
            ingredients = listOf(
                Ingredient("i1", "pommes de terre", "1", "kg"),
                Ingredient("i2", "lardons fumés", "200", "g"),
                Ingredient("i3", "oignons", "2"),
                Ingredient("i4", "reblochon", "1"),
                Ingredient("i5", "vin blanc sec", "10", "cl"),
                Ingredient("i6", "poivre", "un peu"),
            ),
            steps = listOf(
                Step("s1", "Cuire les pommes de terre 20 min à l’eau, puis les couper en rondelles."),
                Step("s2", "Faire dorer les oignons et les lardons 10 min."),
                Step("s3", "Verser le vin blanc et laisser réduire."),
                Step("s4", "Tout mettre dans un plat, puis poser le reblochon coupé en deux, croûte vers le haut."),
                Step("s5", "Enfourner 25 min à 200 °C."),
            ),
            note = "À servir avec une salade verte.",
        )
        val others = arrayOf(
            Recipe("c", "", "Citronnade", "Léa", Category.DRINK, prepMinutes = 10),
            Recipe("g", "", "Gâteau au yaourt", "Tata Sylvie", Category.DESSERT, prepMinutes = 45),
            Recipe("d", "", "Gratin dauphinois", category = Category.SIDE, prepMinutes = 20, cookMinutes = 60),
            Recipe("a", "", "Cake aux olives", "Léa", Category.APERITIF, prepMinutes = 15, cookMinutes = 45),
            Recipe("s", "", "Soupe au potiron", category = Category.STARTER, cookMinutes = 40),
        )
    }
}
