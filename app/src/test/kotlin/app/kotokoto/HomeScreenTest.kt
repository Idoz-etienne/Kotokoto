package app.kotokoto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `US-03 un carnet vide invite a commencer`() {
        NotebookRobot(compose).sees("Votre carnet vous attend")
        compose.onNodeWithText("Votre carnet vous attend").assertIsDisplayed()
        compose.activity.capture("vide-clair")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-01 l app suit le theme sombre du telephone`() {
        NotebookRobot(compose).sees("Votre carnet vous attend")
        compose.onNodeWithText("Votre carnet vous attend").assertIsDisplayed()
        val image = compose.activity.screen()
        assert(image.getPixel(4, image.height / 2) == 0xFF171B24.toInt()) { "Le fond n'est pas celui du thème sombre" }
        compose.activity.capture("vide-sombre")
    }
}
