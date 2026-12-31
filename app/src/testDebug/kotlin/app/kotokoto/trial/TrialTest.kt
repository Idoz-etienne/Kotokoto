package app.kotokoto.trial

import android.Manifest
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
class TrialTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }
    private val app get() = compose.activity.application as KotokotoApp
    private val folder get() = File(app.filesDir, "trial")

    private val mic = FakeMic()
    private val vault = FakeVault()
    @Volatile private var answer: GeminiAnswer = GeminiAnswer.Draft(crumble)
    private val asked = AtomicInteger()

    private fun trial() = Trial(
        TrialStore(folder, Clock.systemUTC()),
        mic,
        { Voice(it.readBytes(), "audio/test") },
        { _, _ ->
            asked.incrementAndGet()
            answer
        },
        { null },
        vault,
        app.scope,
    )

    @Before
    fun prepare() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        opensWith(KEY)
    }

    /** L'accueil se redessine : il doit lire le faux coffre, pas le vrai. */
    private fun opensWith(key: String?) {
        vault.key = key
        Trials.set(app, trial())
        compose.activityRule.scenario.recreate()
    }

    private fun NotebookRobot.dictates(seconds: Int = 102) {
        taps("Commencer")
        sees("Je vous écoute")
        mic.hears(seconds)
    }

    @Test
    fun `US-06 dicter et donner son avis`() = with(person) {
        taps("Dicter une recette")
        seesPart("Il en reste 10. Vos dictées ne vont pas encore dans votre carnet.")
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
        assertEquals(1, asked.get())

        scrollsAndTaps("Enregistrer mon avis")
        sees("Répondez aux quatre questions pour enregistrer votre avis.")
        givesReview()
        seesPart("Il en reste 9.")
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
        taps("Dicter une recette")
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
        taps("Dicter une recette")
        taps("Commencer une dictée")
        dictates(600)
        mic.stop()
        sees("10 minutes atteintes")
        seesNot("Reprendre")
        sees("Terminer")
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
        compose.activity.capture("accueil-avec-cle-clair")
        taps("Dicter une recette")
        sees("Vos dictées")
    }

    @Test
    fun `US-06 la limite du jour garde la dictee, et Reessayer la renvoie`() = with(person) {
        answer = GeminiAnswer.Failure(FailureReason.DAILY_LIMIT)
        taps("Dicter une recette")
        taps("Commencer une dictée")
        dictates()
        taps("Mettre en pause")
        taps("Terminer")
        sees("Le nombre de demandes gratuites du jour est atteint. Votre dictée est gardée, réessayez demain matin.")
        compose.activity.capture("essai-limite-clair")
        val store = Trials.of(app).store
        assertEquals(102L * Pcm.BYTES_PER_SECOND, store.audio(store.dictations.value.single().id).length())
        // Rouvrir la dictée ne redemande rien : la limite du jour n'est pas gaspillée.
        taps("Retour")
        taps("Avis à donner")
        sees("Réessayer")
        assertEquals(1, asked.get())
        answer = GeminiAnswer.Draft(crumble)
        taps("Réessayer")
        sees("Votre avis")
        assertEquals(2, asked.get())
    }

    @Test
    fun `US-06 une dictee de l essai precedent est gardee`() {
        File(folder, "ancienne").mkdirs()
        File(folder, "ancienne/dictation.json").writeText(
            """{"id":"ancienne","kind":"NOISY","createdAt":5,"finished":true,"text":"4 pommes","results":{"OPUS":{"failure":"NO_CREDIT"}}}""",
        )
        val dictation = TrialStore(folder, Clock.systemUTC()).get("ancienne")!!
        assertTrue(dictation.finished)
        assertNull(dictation.result)
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-06 l essai en sombre`() = with(person) {
        compose.activity.capture("accueil-avec-cle-sombre")
        taps("Dicter une recette")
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
