package app.kotokoto

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.Recipe
import app.kotokoto.data.Settings
import app.kotokoto.data.ThemeChoice
import app.kotokoto.ui.HomeScreen
import app.kotokoto.ui.KotokotoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Tests système : la page des réglages, le thème et le passage d'une page à l'autre. */
@RunWith(RobolectricTestRunner::class)
class SettingsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    private fun background() = compose.activity.screen().let { it.getPixel(4, it.height / 2) }

    @Test
    fun `US-25 un appui mene aux reglages, avec l export et l import`() = with(person) {
        has(tartiflette, *others)
        compose.activity.capture("accueil-reglages-clair")
        goesToSettings()
        sees("Carnet")
        sees("Exporter le carnet")
        sees("Importer des recettes")
        taps("Retour")
        sees("Tartiflette")
    }

    @Test
    fun `US-25 les reglages s ouvrent aussi pendant la lecture du carnet`() = with(person) {
        var recipes by mutableStateOf<List<Recipe>?>(null)
        var opened = 0
        compose.activity.runOnUiThread {
            compose.activity.setContent { KotokotoTheme { HomeScreen(recipes, {}, { opened++ }) {} } }
        }
        listOf(null, emptyList(), listOf(tartiflette)).forEachIndexed { index, read ->
            recipes = read
            compose.waitForIdle()
            tapsHeaderIcon("Réglages")
            assertEquals(index + 1, opened)
        }
    }

    @Test
    fun `une page remplace l autre sans effet, a l aller comme au retour`() = with(person) {
        has(tartiflette)
        // Le temps n'avance que de quelques images : un effet laisserait les deux pages à l'écran.
        fun quickly(tapped: String, seen: String, gone: String) {
            compose.mainClock.autoAdvance = false
            compose.onNodeWithText(tapped).performClick()
            repeat(FEW_FRAMES) { compose.mainClock.advanceTimeByFrame() }
            compose.onNodeWithText(seen).assertExists()
            compose.onNodeWithText(gone).assertDoesNotExist()
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
        quickly("Tartiflette", seen = "Modifier", gone = "Écrire une recette")
        quickly("Retour", seen = "Écrire une recette", gone = "Modifier")
        goesToSettings()
        quickly("Exporter le carnet", seen = "Enregistrer le fichier", gone = "Thème")
        quickly("Retour", seen = "Thème", gone = "Enregistrer le fichier")
    }

    @Test
    fun `le retour d Android n a pas d effet non plus`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        sees("Modifier")
        val gesture = DirectNavigationEventInput()
        compose.runOnUiThread { compose.activity.navigationEventDispatcher.addInput(gesture) }
        val before = compose.activity.screen()
        compose.mainClock.autoAdvance = false
        fun nextFrame() {
            ShadowLooper.idleMainLooper()
            compose.mainClock.advanceTimeByFrame()
        }
        fun step(action: () -> Unit) {
            compose.runOnUiThread(action)
            repeat(FEW_FRAMES) { nextFrame() }
        }
        step { gesture.backStarted(NavigationEvent(progress = 0.1f)) }
        step { gesture.backProgressed(NavigationEvent(progress = 0.5f)) }
        // L'image suit le doigt, pas le temps : attendre que le geste ait commencé ne cache aucun effet.
        compose.waitUntil("l'accueil prêt sous la recette", NotebookRobot.WAIT) {
            nextFrame()
            compose.onAllNodesWithText("Écrire une recette").fetchSemanticsNodes().isNotEmpty()
        }
        // Pendant le geste, la page ne rétrécit pas et ne s'efface pas.
        assertTrue(before.sameAs(compose.activity.screen()))
        step { gesture.backCompleted() }
        compose.onNodeWithText("Écrire une recette").assertExists()
        compose.onNodeWithText("Modifier").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test
    fun `US-13 l app suit le telephone, puis le theme choisi`() = with(person) {
        opensSettings()
        compose.onNodeWithText("Comme le téléphone").assertIsSelected()
        assertEquals(LIGHT, background())
        taps("Sombre")
        assertEquals(DARK, background())
        // Le choix est gardé quand l'app se rouvre.
        assertEquals(ThemeChoice.DARK, Settings(compose.activity).theme.value)
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals(DARK, background())
        taps("Comme le téléphone")
        assertEquals(LIGHT, background())
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-13 le theme clair tient sur un telephone en sombre`() = with(person) {
        opensSettings()
        assertEquals(DARK, background())
        taps("Clair")
        assertEquals(LIGHT, background())
    }

    private companion object {
        const val FEW_FRAMES = 4
        const val LIGHT = 0xFFFAFAF7.toInt()
        const val DARK = 0xFF171B24.toInt()
    }
}
