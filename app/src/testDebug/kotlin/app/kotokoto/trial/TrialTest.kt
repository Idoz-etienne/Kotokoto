package app.kotokoto.trial

import android.Manifest
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import app.kotokoto.KotokotoApp
import app.kotokoto.MainActivity
import app.kotokoto.NotebookRobot
import app.kotokoto.capture
import app.kotokoto.core.dictation.DictationInput
import app.kotokoto.core.dictation.DraftIngredient
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.Route
import java.io.File
import java.time.Clock
import java.util.concurrent.CopyOnWriteArrayList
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

/** US-06, de l'écran aux fichiers. Le micro, la transcription et Gemini sont remplacés par des faux. */
@RunWith(RobolectricTestRunner::class)
class TrialTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }
    private val app get() = compose.activity.application as KotokotoApp
    private val folder get() = File(app.filesDir, "trial")

    private val mic = FakeMic()
    private val vault = FakeVault()
    private var transcript: Transcript = Transcript.Text("Alors le crumble de Mamie, 4 pommes, du sucre")
    private var answer: (Route) -> GeminiAnswer = { GeminiAnswer.Draft(crumble) }
    private val asked = CopyOnWriteArrayList<Route>()

    private fun trial() = Trial(
        TrialStore(folder, Clock.systemUTC()),
        mic,
        { _, _ -> transcript },
        { DictationInput.Voice(it.readBytes(), "audio/test") },
        { _, input ->
            val route = if (input is DictationInput.Voice) Route.VOICE else Route.TEXT
            asked += route
            answer(route)
        },
        vault,
        app.scope,
    )

    @Before
    fun prepare() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        vault.key = KEY
        Trials.set(app, trial())
    }

    private fun NotebookRobot.dictates(seconds: Int = 102) {
        taps("Commencer")
        sees("Je vous écoute")
        mic.hears(seconds)
    }

    @Test
    fun `US-06 dicter, comparer et donner son avis`() = with(person) {
        taps("Essai de dictée")
        sees("Dictez 10 recettes que vous connaissez bien. Il en reste 10.")
        compose.activity.capture("essai-clair")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        sees("1:42")
        compose.activity.capture("essai-pause-clair")
        taps("Terminer")
        sees("Crumble aux pommes")
        sees("À compléter")
        compose.activity.capture("essai-resultat-clair")
        assertEquals(Route.entries.toSet(), asked.toSet())

        scrollsAndTaps("Enregistrer mon avis")
        sees("Répondez aux quatre questions pour enregistrer votre avis.")
        givesReview()
        sees("Votre avis sur « Texte »")
        givesReview()
        sees("Dictez 10 recettes que vous connaissez bien. Il en reste 9.")
        sees("1 sur 4")
        sees("Bilan")
        seesPart("Ingrédients justes : 10,0 sur 10")
    }

    private fun NotebookRobot.givesReview() {
        fills("Ingrédients justes, sur 2", "2")
        repeat(2) { compose.onAllNodesWithText("Non")[it].performScrollTo().performClick() }
        fills("Temps de correction estimé", "1")
        scrollsAndTaps("Enregistrer mon avis")
    }

    @Test
    fun `US-06 une dictee en pause se retrouve apres la fermeture de l app`() = with(person) {
        taps("Essai de dictée")
        taps("App fermée")
        dictates(30)
        // L'app passe en arrière-plan : le micro s'arrête, le son est gardé.
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertFalse(mic.running)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        sees("En pause")
        val reopened = trial()
        assertEquals(30, reopened.seconds(reopened.store.dictations.value.single().id))
        Trials.set(app, reopened)
        taps("Retour")
        taps("Continuer la dictée")
        sees("0:30")
        taps("Reprendre")
        mic.hears(12)
        taps("Mettre en pause")
        sees("0:42")
    }

    @Test
    fun `US-06 l enregistrement s arrete a 10 minutes`() = with(person) {
        taps("Essai de dictée")
        taps("Commencer une dictée")
        dictates(600)
        mic.stop()
        sees("10 minutes atteintes")
        seesNot("Reprendre")
        sees("Terminer")
    }

    @Test
    fun `US-06 sans cle la dictee est gardee`() = with(person) {
        vault.key = null
        Trials.set(app, trial())
        taps("Essai de dictée")
        sees("À saisir pour comparer les réponses")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        seesPart("Saisissez votre clé Gemini")
        assertTrue(asked.isEmpty())
        taps("Retour")
        taps("Saisir")
        fills("Clé Gemini", "pas une clé")
        taps("Enregistrer")
        sees("Cette clé semble incomplète. Copiez-la en entier depuis Google AI Studio.")
        assertNull(vault.key)
        fills("Clé Gemini", KEY)
        taps("Enregistrer")
        sees("Enregistrée, se termine par 7Q2k")
        taps("Avis à donner")
        sees("Crumble aux pommes")
    }

    @Test
    fun `US-06 apres un echec seul le chemin en echec est redemande`() = with(person) {
        answer = { if (it == Route.VOICE) GeminiAnswer.Failure(FailureReason.NO_NETWORK) else GeminiAnswer.Draft(crumble) }
        taps("Essai de dictée")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        sees("Pas de réseau. Votre dictée est gardée, réessayez une fois en ligne.")
        asked.clear()
        answer = { GeminiAnswer.Draft(crumble) }
        taps("Réessayer")
        sees("Votre avis sur « Voix »")
        assertEquals(listOf(Route.VOICE), asked)
        taps("Transcription")
        sees("Alors le crumble de Mamie, 4 pommes, du sucre")
    }

    @Test
    fun `US-06 une transcription vide n empeche pas Gemini d ecouter la voix`() = with(person) {
        transcript = Transcript.Text(" ")
        taps("Essai de dictée")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        sees("Votre avis sur « Voix »")
        assertEquals(listOf(Route.VOICE), asked)
        taps("Texte")
        seesPart("Aucun mot reconnu.")
        taps("Voix")
        givesReview()
        // Rien à juger côté texte : la dictée est faite, et le bilan le dit.
        sees("1 sur 4")
        sees("Dictées que le téléphone n’a pas su transcrire : 1")
    }

    @Test
    fun `US-06 une transcription ratee se redemande sans renvoyer la voix`() = with(person) {
        transcript = Transcript.Failed("ML Kit 9")
        taps("Essai de dictée")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        sees("Votre avis sur « Voix »")
        taps("Transcription")
        seesPart("La transcription n’a pas abouti (ML Kit 9).")
        transcript = Transcript.Text("Quatre pommes")
        taps("Réessayer")
        sees("Quatre pommes")
        taps("Texte")
        sees("Votre avis sur « Texte »")
        assertEquals(listOf(Route.VOICE, Route.TEXT), asked)
    }

    @Test
    fun `US-06 une dictee de l essai precedent est gardee`() {
        File(folder, "ancienne").mkdirs()
        File(folder, "ancienne/dictation.json").writeText(
            """{"id":"ancienne","kind":"NOISY","createdAt":5,"finished":true,"text":"4 pommes","results":{"OPUS":{"failure":"NO_CREDIT"}}}""",
        )
        val dictation = TrialStore(folder, Clock.systemUTC()).get("ancienne")!!
        assertEquals("4 pommes", dictation.text)
        assertTrue(dictation.results.isEmpty())
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-06 l essai en sombre`() = with(person) {
        taps("Essai de dictée")
        sees("Vos dictées")
        compose.activity.capture("essai-sombre")
        taps("Commencer une dictée")
        dictates()
        sees("1:42")
        compose.activity.capture("essai-ecoute-sombre")
        taps("Mettre en pause")
        taps("Terminer")
        sees("Crumble aux pommes")
        compose.activity.capture("essai-resultat-sombre")
    }

    private class FakeMic : Recorder {
        private var file: File? = null
        private var onStop: () -> Unit = {}
        val running get() = file != null

        override fun start(file: File, onStop: () -> Unit): Boolean {
            this.file = file
            this.onStop = onStop
            return true
        }

        fun hears(seconds: Int) = file!!.appendBytes(ByteArray(seconds * Pcm.BYTES_PER_SECOND))

        override fun stop() {
            if (file == null) return
            file = null
            onStop()
        }
    }

    private class FakeVault : KeyVault {
        var key: String? = null
        override fun read() = key
        override fun write(key: String?) {
            this.key = key
        }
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
