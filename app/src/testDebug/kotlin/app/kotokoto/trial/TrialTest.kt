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
import app.kotokoto.core.dictation.ClaudeAnswer
import app.kotokoto.core.dictation.ClaudeModel
import app.kotokoto.core.dictation.DraftIngredient
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import java.io.File
import java.time.Clock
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

/** US-06, de l'écran aux fichiers. Le micro, la transcription et Claude sont remplacés par des faux. */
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
    private var answer: (ClaudeModel) -> ClaudeAnswer = { ClaudeAnswer.Draft(crumble) }
    private val asked = mutableListOf<ClaudeModel>()

    private fun trial() = Trial(
        TrialStore(folder, Clock.systemUTC()),
        mic,
        { _, _ -> transcript },
        { _, model, _ -> asked += model; answer(model) },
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
        assertEquals(ClaudeModel.entries.toSet(), asked.toSet())

        scrollsAndTaps("Enregistrer mon avis")
        sees("Répondez aux quatre questions pour enregistrer votre avis.")
        givesReview()
        sees("Votre avis sur Haiku 5.5")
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
        seesPart("Saisissez votre clé Claude")
        assertTrue(asked.isEmpty())
        taps("Retour")
        taps("Saisir")
        fills("Clé Claude", "pas une clé")
        taps("Enregistrer")
        sees("Une clé Claude commence par « sk-ant- ». Copiez-la en entier.")
        assertNull(vault.key)
        fills("Clé Claude", KEY)
        taps("Enregistrer")
        sees("Enregistrée, se termine par 7Q2k")
        taps("Avis à donner")
        sees("Crumble aux pommes")
    }

    @Test
    fun `US-06 apres un echec seul le modele en echec est redemande`() = with(person) {
        answer = { if (it == ClaudeModel.OPUS) ClaudeAnswer.Failure(FailureReason.NO_NETWORK) else ClaudeAnswer.Draft(crumble) }
        taps("Essai de dictée")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        sees("Pas de réseau. Votre dictée est gardée, réessayez une fois en ligne.")
        asked.clear()
        answer = { ClaudeAnswer.Draft(crumble) }
        taps("Réessayer")
        sees("Votre avis sur Opus 5.6")
        assertEquals(listOf(ClaudeModel.OPUS), asked)
        taps("Texte dicté")
        sees("Alors le crumble de Mamie, 4 pommes, du sucre")
    }

    @Test
    fun `US-06 une transcription vide ne part pas chez Claude`() = with(person) {
        transcript = Transcript.Text(" ")
        taps("Essai de dictée")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        seesPart("Aucun mot reconnu.")
        assertTrue(asked.isEmpty())
        transcript = Transcript.Text("Quatre pommes")
        taps("Réessayer")
        sees("Crumble aux pommes")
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
        val KEY = "sk-ant-" + "x".repeat(40) + "7Q2k"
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
