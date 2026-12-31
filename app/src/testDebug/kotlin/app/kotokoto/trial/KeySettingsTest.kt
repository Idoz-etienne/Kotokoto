package app.kotokoto.trial

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.kotokoto.KotokotoApp
import app.kotokoto.MainActivity
import app.kotokoto.NotebookRobot
import app.kotokoto.capture
import app.kotokoto.captureDialog
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import java.io.File
import java.time.Clock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** US-14, des réglages au coffre. Le coffre du téléphone et Google sont remplacés par des faux. */
@RunWith(RobolectricTestRunner::class)
class KeySettingsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }
    private val app get() = compose.activity.application as KotokotoApp

    private val vault = FakeVault()
    private var google: FailureReason? = null

    @Before
    fun prepare() = uses(null)

    private fun uses(key: String?) {
        vault.key = key
        Trials.set(
            app,
            Trial(
                TrialStore(File(app.filesDir, "trial"), Clock.systemUTC()),
                object : Recorder {
                    override fun start(file: File, onStop: () -> Unit) = false
                    override fun stop() = Unit
                },
                { error("aucune dictée ici") },
                { _, _ -> GeminiAnswer.Failure(FailureReason.OTHER) },
                { google },
                vault,
                app.scope,
            ),
        )
    }

    private fun NotebookRobot.savesKey(key: String, field: String = "Clé Gemini") {
        fills(field, key)
        scrollsAndTaps("Enregistrer la clé")
    }

    @Test
    fun `US-14 une cle acceptee est gardee et masquee`() = with(person) {
        opensSettings()
        sees("Votre clé reste sur ce téléphone. Elle n’est ni exportée, ni sauvegardée.")
        compose.activity.capture("reglages-sans-cle-clair")
        savesKey(" $KEY ")
        sees("Enregistrée, se termine par 7Q2k")
        seesNot(KEY)
        seesNot("Comment obtenir une clé ?")
        seesNot("Supprimer la clé")
        compose.activity.capture("reglages-avec-cle-clair")
        assertEquals(KEY, vault.key)
    }

    @Test
    fun `US-14 une cle incomplete ou refusee n est pas gardee`() = with(person) {
        opensSettings()
        savesKey("pas une clé")
        sees("Cette clé semble incomplète. Copiez-la en entier depuis Google AI Studio.")
        google = FailureReason.KEY_REFUSED
        savesKey(KEY)
        sees("Google n’accepte pas cette clé. Vérifiez-la dans Google AI Studio, puis collez-la de nouveau.")
        assertNull(vault.key)
    }

    @Test
    fun `US-14 sans reseau la cle est gardee et l app le dit`() = with(person) {
        google = FailureReason.NO_NETWORK
        opensSettings()
        savesKey(KEY)
        sees("Google n’a pas pu vérifier la clé pour l’instant. Elle est gardée, et servira à votre prochaine dictée.")
        assertEquals(KEY, vault.key)
    }

    @Test
    fun `US-14 une nouvelle cle refusee ne remplace pas l ancienne`() = with(person) {
        uses(KEY)
        opensSettings()
        taps("Changer")
        google = FailureReason.KEY_REFUSED
        savesKey("AQ." + "y".repeat(40), "Nouvelle clé Gemini")
        seesPart("Google n’accepte pas cette clé.")
        scrollsAndTaps("Annuler")
        sees("Enregistrée, se termine par 7Q2k")
        assertEquals(KEY, vault.key)
    }

    @Test
    fun `US-14 supprimer la cle demande confirmation`() = with(person) {
        uses(KEY)
        opensSettings()
        taps("Changer")
        scrollsTo("Comment obtenir une clé ?")
        scrollsTo("Supprimer la clé")
        compose.activity.capture("cle-changer-clair")
        scrollsAndTaps("Supprimer la clé")
        sees("Supprimer la clé ?")
        captureDialog("cle-supprimer-clair")
        taps("Garder la clé")
        assertEquals(KEY, vault.key)
        scrollsAndTaps("Supprimer la clé")
        taps("Supprimer")
        sees("Enregistrer la clé")
        assertNull(vault.key)
    }

    @Test
    fun `US-14 le tuto mene a Google puis revient aux reglages`() = with(person) {
        opensSettings()
        scrollsAndTaps("Comment obtenir une clé ?")
        sees("Obtenir une clé Gemini")
        compose.activity.capture("cle-tuto-clair")
        taps("Ouvrir Google AI Studio")
        val opened = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals("https://aistudio.google.com/apikey", opened.dataString)
        taps("Coller ma clé")
        sees("Enregistrer la clé")
    }

    @Test
    fun `US-14 le tuto ouvert depuis Changer ramene au champ de la nouvelle cle`() = with(person) {
        uses(KEY)
        opensSettings()
        taps("Changer")
        scrollsAndTaps("Comment obtenir une clé ?")
        taps("Coller ma clé")
        seesIcon("Nouvelle clé Gemini")
        assertEquals(KEY, vault.key)
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-14 les reglages et le tuto en sombre`() = with(person) {
        opensSettings()
        compose.activity.capture("reglages-sans-cle-sombre")
        scrollsAndTaps("Comment obtenir une clé ?")
        sees("Obtenir une clé Gemini")
        compose.activity.capture("cle-tuto-sombre")
    }

    private companion object {
        // Une fausse clé, seulement pour sa forme.
        val KEY = "AQ." + "x".repeat(40) + "7Q2k"
    }
}
