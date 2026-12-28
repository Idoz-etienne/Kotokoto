package app.kotokoto

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.data.Settings
import app.kotokoto.data.ThemeChoice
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
    fun `US-25 le menu mene aux reglages, sans entree inutile`() = with(person) {
        has(tartiflette, *others)
        opensMenu()
        sees("Réglages")
        seesNot("Exporter le carnet")
        seesNot("Importer des recettes")
        compose.activity.capture("menu-clair")
        capturesWindowOf(hasText("Réglages"), "menu-ouvert-clair")
        taps("Réglages")
        sees("Thème")
        taps("Retour")
        sees("Tartiflette")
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
        const val LIGHT = 0xFFFAFAF7.toInt()
        const val DARK = 0xFF171B24.toInt()
    }
}
