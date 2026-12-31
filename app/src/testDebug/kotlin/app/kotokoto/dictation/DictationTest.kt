package app.kotokoto.dictation

import android.Manifest
import android.provider.Settings
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import app.kotokoto.KotokotoApp
import app.kotokoto.MainActivity
import app.kotokoto.NotebookRobot
import app.kotokoto.capture
import app.kotokoto.captureDialog
import app.kotokoto.core.dictation.DraftIngredient
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.Voice
import java.io.File
import java.time.Clock
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** US-06, de l'écran aux fichiers. Le micro et Gemini sont remplacés par des faux. */
@RunWith(RobolectricTestRunner::class)
class DictationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }
    private val app get() = compose.activity.application as KotokotoApp
    private val folder get() = File(app.filesDir, "dictation")
    private val dictations get() = AppDictations.of(app)

    private val mic = FakeMic()
    private val vault = FakeVault()
    @Volatile private var answer = CompletableDeferred<GeminiAnswer>(GeminiAnswer.Draft(crumble))
    private val asked = AtomicInteger()

    @Before
    fun prepare() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        app.settings.dictationExplained = true
        opensWith(KEY)
    }

    /** Comme une app rouverte : la dictée est relue dans ses fichiers, et l'accueil se redessine. */
    private fun opensWith(key: String?) {
        vault.key = key
        AppDictations.set(
            app,
            Dictations(
                DictationStore(folder, Clock.systemUTC()),
                mic,
                { Voice(it.readBytes(), "audio/test") },
                { _, _ ->
                    asked.incrementAndGet()
                    answer.await()
                },
                { null },
                vault,
                app.scope,
            ),
        )
        compose.activityRule.scenario.recreate()
    }

    private fun answers(next: GeminiAnswer) {
        answer = CompletableDeferred(next)
    }

    /** Depuis l'accueil : [seconds] secondes de dictée, micro ouvert. */
    private fun NotebookRobot.dictates(seconds: Int = 134) {
        taps("Dicter une recette")
        taps("Commencer")
        sees("Je vous écoute")
        mic.hears(seconds)
    }

    private fun NotebookRobot.keeps(seconds: Int = 134) {
        dictates(seconds)
        taps("Retour")
        taps("Garder pour plus tard")
        sees("Dictée en attente")
    }

    @Test
    fun `US-06 l explication ne s affiche qu une fois`() = with(person) {
        app.settings.dictationExplained = false
        taps("Dicter une recette")
        sees("Votre voix part chez Google")
        compose.activity.capture("dictee-explication-clair")
        // Revenir en arrière n'est pas accepter.
        taps("Retour")
        taps("Dicter une recette")
        taps("J’ai compris, continuer")
        sees("Quand vous voulez")
        compose.activity.capture("dictee-prete-clair")
        taps("Retour")
        // Rien n'a été dicté : aucune question, et rien n'attend sur l'accueil.
        sees("Écrire une recette")
        seesNot("Dictée en attente")
        taps("Dicter une recette")
        sees("Quand vous voulez")
        assertFalse(mic.running)
    }

    @Test
    fun `US-06 le rond commence, met en pause et reprend`() = with(person) {
        taps("Dicter une recette")
        tapsIcon("Commencer")
        sees("Je vous écoute")
        mic.hears(102)
        sees("1:42")
        compose.activity.capture("dictee-ecoute-clair")
        tapsIcon("Mettre en pause")
        sees("En pause")
        assertFalse(mic.running)
        compose.activity.capture("dictee-pause-clair")
        tapsIcon("Reprendre")
        sees("Je vous écoute")
        assertTrue(mic.running)
        mic.hears(10)
        taps("Mettre en pause")
        sees("1:52")
    }

    @Test
    fun `US-06 terminer montre la recette tiree de la dictee`() = with(person) {
        dictates()
        taps("Terminer")
        sees("Crumble aux pommes")
        sees("À compléter")
        compose.activity.capture("dictee-brouillon-clair")
        assertFalse(mic.running)
        assertEquals(1, asked.get())
        taps("Retour")
        // Rouvrir ne redemande rien à Gemini.
        taps("Ouvrir")
        sees("Crumble aux pommes")
        assertEquals(1, asked.get())
        assertTrue(recipes().isEmpty())
        scrollsAndTaps("Supprimer la dictée")
        sees("Supprimer cette dictée ?")
        captureDialog("dictee-brouillon-supprimer-clair")
        taps("Garder la dictée")
        scrollsAndTaps("Supprimer la dictée")
        taps("Supprimer la dictée")
        sees("Écrire une recette")
        seesNot("Dictée en attente")
        assertTrue(folder.list().isNullOrEmpty())
    }

    @Test
    fun `US-06 quitter une dictee met en pause et demande quoi en faire`() = with(person) {
        dictates()
        pressesBack()
        sees("Garder cette dictée ?")
        sees("Vous avez dicté 2:14. Gardée, elle vous attendra sur l’accueil.")
        captureDialog("dictee-quitter-clair")
        assertFalse(mic.running)
        // Elle écoutait : « Continuer » la reprend.
        taps("Continuer la dictée")
        sees("Je vous écoute")
        assertTrue(mic.running)
        taps("Mettre en pause")
        taps("Retour")
        taps("Continuer la dictée")
        sees("En pause")
        assertFalse(mic.running)
        taps("Retour")
        taps("Supprimer la dictée")
        sees("Écrire une recette")
        seesNot("Dictée en attente")
        assertTrue(folder.list().isNullOrEmpty())
    }

    @Test
    fun `US-06 une dictee gardee se retrouve sur l accueil apres la fermeture de l app`() = with(person) {
        has(NotebookRobot.tartiflette)
        keeps()
        opensWith(KEY)
        sees("Tartiflette")
        sees("Dictée en attente")
        seesPart("Aujourd’hui à ")
        seesPart("2:14")
        compose.activity.capture("accueil-dictee-en-attente-clair")
        taps("Ouvrir")
        sees("En pause")
        sees("2:14")
        taps("Reprendre")
        mic.hears(6)
        sees("2:20")
    }

    @Test
    fun `US-06 une seule dictee est gardee a la fois`() = with(person) {
        keeps()
        taps("Dicter une recette")
        sees("Une dictée vous attend")
        captureDialog("dictee-deja-gardee-clair")
        taps("Annuler")
        seesNot("Une dictée vous attend")
        assertEquals(134, dictations.seconds())
        taps("Dicter une recette")
        taps("Ouvrir la dictée")
        sees("2:14")
        taps("Retour")
        taps("Garder pour plus tard")
        taps("Dicter une recette")
        taps("Supprimer et recommencer")
        sees("Quand vous voulez")
        sees("0:00")
        assertNull(dictations.current.value)
    }

    @Test
    fun `US-06 l app en arriere-plan met la dictee en pause`() = with(person) {
        dictates(30)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertFalse(mic.running)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        sees("En pause")
        sees("0:30")
    }

    @Test
    fun `US-06 l enregistrement s arrete a 10 minutes`() = with(person) {
        dictates(600)
        mic.stop()
        sees("10 minutes atteintes")
        sees("c’est la durée maximale")
        seesNot("Reprendre")
        compose.activity.capture("dictee-limite-clair")
        taps("Terminer")
        sees("Crumble aux pommes")
    }

    @Test
    fun `US-06 sans le micro l app explique comment l autoriser`() = with(person) {
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        taps("Dicter une recette")
        taps("Commencer")
        compose.runOnUiThread {
            val asked = shadowOf(compose.activity).lastRequestedPermission
            compose.activity.onRequestPermissionsResult(asked.requestCode, asked.requestedPermissions, intArrayOf(-1))
        }
        sees("Le micro n’est pas autorisé")
        compose.activity.capture("dictee-micro-refuse-clair")
        taps("Ouvrir les réglages du téléphone")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(compose.activity).nextStartedActivity.action)
        // De retour, micro autorisé : la dictée peut commencer.
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        taps("Commencer")
        sees("Je vous écoute")
    }

    @Test
    fun `US-06 un micro occupe est signale, sans dictee vide gardee`() = with(person) {
        mic.available = false
        taps("Dicter une recette")
        taps("Commencer")
        sees("Le micro est occupé par une autre app. Réessayez dans un instant.")
        mic.available = true
        taps("Commencer")
        sees("Je vous écoute")
        taps("Retour")
        sees("Écrire une recette")
        seesNot("Dictée en attente")
    }

    @Test
    fun `US-06 supprimer pendant la mise en forme ignore la reponse`() = with(person) {
        val late = CompletableDeferred<GeminiAnswer>()
        answer = late
        dictates()
        taps("Terminer")
        sees("Gemini écoute votre dictée et met la recette en forme.")
        scrollsAndTaps("Supprimer la dictée")
        taps("Supprimer la dictée")
        sees("Écrire une recette")
        late.complete(GeminiAnswer.Draft(crumble))
        compose.waitForIdle()
        assertNull(dictations.current.value)
        // La dictée suivante est bien mise en forme.
        answers(GeminiAnswer.Draft(crumble.copy(title = "Tarte au citron")))
        dictates()
        taps("Terminer")
        sees("Tarte au citron")
    }

    @Test
    fun `US-06 la limite du jour garde la dictee, et Reessayer la renvoie`() = with(person) {
        answers(GeminiAnswer.Failure(FailureReason.DAILY_LIMIT))
        dictates()
        taps("Terminer")
        sees("Le nombre de demandes gratuites du jour est atteint. Votre dictée est gardée, réessayez demain matin.")
        assertEquals(134, dictations.seconds())
        // Rouvrir la dictée ne redemande rien : la limite du jour n'est pas gaspillée.
        taps("Retour")
        taps("Ouvrir")
        sees("Réessayer")
        assertEquals(1, asked.get())
        answers(GeminiAnswer.Draft(crumble))
        taps("Réessayer")
        sees("Crumble aux pommes")
        assertEquals(2, asked.get())
    }

    @Test
    fun `US-14 sans cle dicter est grise et explique pourquoi`() = with(person) {
        opensWith(null)
        sees("Dicter une recette")
        compose.onNodeWithText("Dicter une recette").assert(hasStateDescription("Indisponible sans clé"))
        compose.activity.capture("accueil-sans-cle-clair")
        taps("Dicter une recette")
        sees("Dicter demande une clé")
        captureDialog("dicter-sans-cle-clair")
        taps("Plus tard")
        seesNot("Dicter demande une clé")
        taps("Dicter une recette")
        taps("Ouvrir les réglages")
        fills("Clé Gemini", KEY)
        scrollsAndTaps("Enregistrer la clé")
        sees("Enregistrée, se termine par 7Q2k")
        taps("Retour")
        taps("Dicter une recette")
        sees("Quand vous voulez")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-06 la dictee en sombre`() = with(person) {
        app.settings.dictationExplained = false
        has(NotebookRobot.tartiflette)
        taps("Dicter une recette")
        sees("Avant de dicter")
        compose.activity.capture("dictee-explication-sombre")
        taps("J’ai compris, continuer")
        taps("Commencer")
        mic.hears(134)
        sees("2:14")
        compose.activity.capture("dictee-ecoute-sombre")
        taps("Retour")
        sees("Garder cette dictée ?")
        captureDialog("dictee-quitter-sombre")
        taps("Garder pour plus tard")
        sees("Dictée en attente")
        compose.activity.capture("accueil-dictee-en-attente-sombre")
    }

    private companion object {
        // Une fausse clé, seulement pour sa forme.
        val KEY = "AQ." + "x".repeat(40) + "7Q2k"
        val crumble = DraftRecipe(
            title = "Crumble aux pommes",
            category = null,
            servings = null,
            prepMinutes = null,
            cookMinutes = 35,
            ingredients = listOf(DraftIngredient("pommes", "4", null), DraftIngredient("sucre", null, null)),
            steps = listOf("Couper les pommes en morceaux.", "Enfourner 35 min à 180 °C."),
            note = null,
        )
    }
}
