package app.kotokoto

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.Recipe
import app.kotokoto.data.Settings
import app.kotokoto.data.ThemeChoice
import app.kotokoto.ui.HomeScreen
import app.kotokoto.ui.KotokotoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tests système : le menu de l'accueil et le thème. */
@RunWith(RobolectricTestRunner::class)
class SettingsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    private fun background() = compose.activity.screen().let { it.getPixel(4, it.height / 2) }

    @Test
    fun `US-25 le menu mene a l export, a l import et aux reglages`() = with(person) {
        has(tartiflette, *others)
        opensMenu()
        sees("Réglages")
        sees("Exporter le carnet")
        sees("Importer des recettes")
        compose.activity.capture("menu-clair")
        capturesWindowOf(hasText("Réglages"), "menu-ouvert-clair")
        taps("Réglages")
        sees("Thème")
        taps("Retour")
        sees("Tartiflette")
    }

    @Test
    fun `US-25 le menu ouvert pendant la lecture du carnet reste utilisable`() = with(person) {
        var recipes by mutableStateOf<List<Recipe>?>(null)
        var opened = 0
        compose.activity.runOnUiThread {
            compose.activity.setContent { KotokotoTheme { HomeScreen(recipes, {}, {}, {}, { opened++ }) {} } }
        }
        listOf(emptyList(), listOf(tartiflette)).forEachIndexed { index, read ->
            recipes = null
            compose.waitForIdle()
            opensMenu()
            recipes = read
            compose.waitForIdle()
            taps("Réglages")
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
        opensMenu()
        quickly("Exporter le carnet", seen = "Retour", gone = "Tartiflette")
        quickly("Retour", seen = "Tartiflette", gone = "Retour")
        quickly("Tartiflette", seen = "Modifier", gone = "Écrire une recette")
        quickly("Retour", seen = "Écrire une recette", gone = "Modifier")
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
