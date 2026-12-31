package app.kotokoto.dictation

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import app.kotokoto.KotokotoApp
import app.kotokoto.MainActivity
import app.kotokoto.NotebookRobot
import app.kotokoto.capture
import app.kotokoto.captureDialog
import app.kotokoto.core.Category
import app.kotokoto.core.dictation.DraftIngredient
import app.kotokoto.core.dictation.DraftRecipe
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
import org.robolectric.annotation.Config

/** US-17, de « Terminer » au carnet. Gemini et le haut-parleur sont remplacés par des faux. */
@RunWith(RobolectricTestRunner::class)
class ReviewTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }
    private val app get() = compose.activity.application as KotokotoApp
    private val folder get() = File(app.filesDir, "dictation")
    private val dictations get() = AppDictations.of(app)

    private val player = FakePlayer()
    @Volatile private var answer = CompletableDeferred<GeminiAnswer>()
    private val asked = AtomicInteger()

    @Before
    fun prepare() {
        app.settings.dictationExplained = true
        opens()
    }

    /** Comme une app rouverte : tout est relu dans les fichiers. */
    private fun opens() {
        AppDictations.set(
            app,
            Dictations(
                DictationStore(folder, Clock.systemUTC()),
                FakeMic(),
                player,
                { Voice(it.readBytes(), "audio/test") },
                { _, _ ->
                    asked.incrementAndGet()
                    answer.await()
                },
                { null },
                FakeVault("AQ." + "x".repeat(40)),
                app.scope,
            ),
        )
        compose.activityRule.scenario.recreate()
    }

    /** Une dictée de 2:14 déjà enregistrée. L'accueil propose de l'ouvrir. */
    private fun dictated() {
        val store = DictationStore(folder, Clock.systemUTC())
        val id = store.create().id
        store.audio(id).writeBytes(ByteArray(134 * Pcm.BYTES_PER_SECOND))
        store.update(id) { it.copy(finished = true) }
        opens()
    }

    private fun NotebookRobot.reviews(recipe: DraftRecipe = crumble) {
        answer.complete(GeminiAnswer.Draft(recipe))
        dictated()
        taps("Ouvrir")
        sees("Relire la recette")
    }

    @Test
    fun `US-17 le carnet reste utilisable pendant la mise en forme`() = with(person) {
        has(NotebookRobot.tartiflette)
        dictated()
        taps("Ouvrir")
        sees("Gemini met votre recette en forme")
        compose.activity.capture("mise-en-forme-clair")
        taps("Retourner au carnet")
        sees("Tartiflette")
        sees("Mise en forme en cours")
        sees("Votre dictée de 2:14")
        compose.activity.capture("accueil-mise-en-forme-clair")
        compose.onNodeWithText("Dicter une recette").assert(hasStateDescription("Indisponible pendant la mise en forme"))
        taps("Dicter une recette")
        sees("Une recette est en préparation")
        captureDialog("dicter-pendant-mise-en-forme-clair")
        taps("J’ai compris")
        opensRecipe("Tartiflette")
        sees("Ingrédients")
        // La réponse arrive pendant la lecture d'une autre recette.
        answer.complete(GeminiAnswer.Draft(crumble))
        taps("Retour")
        sees("Recette à relire")
        sees("Crumble aux pommes")
        compose.activity.capture("accueil-a-relire-clair")
        taps("Relire")
        sees("Relire la recette")
        assertEquals(1, asked.get())
    }

    @Test
    fun `US-17 l attente laisse la place a la recette`() = with(person) {
        dictated()
        taps("Ouvrir")
        sees("Gemini met votre recette en forme")
        answer.complete(GeminiAnswer.Draft(crumble))
        sees("Relire la recette")
    }

    @Test
    fun `US-17 relire, completer et enregistrer`() = with(person) {
        reviews()
        sees("2 quantités à compléter")
        compose.activity.capture("relire-haut-clair")
        assertTrue(recipes().isEmpty())
        scrollsTo("4\u00A0pommes")
        scrollsTo("150\u00A0g de farine")
        scrollsAndTaps("Sucre")
        sees("La quantité n’a pas été dite. Vous pouvez aussi la laisser vide.")
        compose.onNode(hasContentDescription("Quantité") and hasSetTextAction()).assertIsFocused()
        fills("Quantité", "100")
        // L'unité suit la quantité, comme dans une recette écrite.
        seesUnit("g")
        sees("1 quantité à compléter")
        fills("Titre", "Crumble du dimanche")
        taps("Enregistrer")
        sees("Crumble du dimanche")
        sees("Modifier")
        val saved = recipes().single()
        assertEquals("Mamie Jeanne", saved.from)
        assertEquals(Category.DESSERT, saved.category)
        assertEquals(listOf("4" to "", "150" to "g", "100" to "g", "" to ""), saved.ingredients.map { it.quantity to it.unit })
        // L'enregistrement est effacé une fois la recette dans le carnet.
        assertNull(dictations.current.value)
        assertTrue(folder.list().isNullOrEmpty())
        pressesBack()
        sees("Écrire une recette")
        seesNot("Recette à relire")
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp")
    fun `US-17 la quantite a completer et sa note restent visibles au-dessus du clavier`() = with(person) {
        reviews()
        scrollsAndTaps("Sucre")
        val keyboard = (320 * compose.density.density).toInt()
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.waitForIdle()
        compose.activity.capture("relire-completer-clair")
        val top = compose.activity.window.decorView.height - keyboard
        val note = compose.onNodeWithText("La quantité n’a pas été dite. Vous pouvez aussi la laisser vide.").fetchSemanticsNode()
        assertTrue(note.positionInRoot.y + note.size.height <= top)
    }

    @Test
    fun `US-17 sans titre la recette n est pas enregistree`() = with(person) {
        reviews(crumble.copy(title = null))
        taps("Enregistrer")
        sees("Donnez un titre pour enregistrer la recette.")
        assertTrue(recipes().isEmpty())
        assertEquals(134, dictations.seconds())
        taps("Retour")
        sees("Elle n’est pas encore dans votre carnet.")
        taps("Garder pour plus tard")
        // Sans titre, la carte montre la durée.
        sees("Votre dictée de 2:14")
    }

    @Test
    fun `US-17 les corrections sont gardees pour plus tard, meme app fermee`() = with(person) {
        reviews()
        fills("Titre", "Crumble de Léa")
        scrollsAndTaps("Ajouter une étape")
        fills("Étape 3", "Servir tiède.")
        pressesBack()
        sees("Garder cette recette ?")
        sees("« Crumble de Léa » n’est pas encore dans votre carnet.")
        captureDialog("relire-quitter-clair")
        taps("Continuer la relecture")
        seesNot("Garder cette recette ?")
        pressesBack()
        taps("Garder pour plus tard")
        sees("Recette à relire")
        opens()
        sees("Crumble de Léa")
        taps("Relire")
        scrollsTo("3. Servir tiède.")
        assertEquals(1, asked.get())
        assertTrue(recipes().isEmpty())
    }

    @Test
    fun `US-17 une correction est gardee quand l app passe en arriere-plan`() = with(person) {
        reviews()
        fills("Titre", "Crumble express")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals("Crumble express", DictationStore(folder, Clock.systemUTC()).dictation.value?.review?.recipe?.title)
    }

    @Test
    fun `US-17 supprimer le brouillon efface aussi la dictee`() = with(person) {
        reviews()
        taps("Retour")
        taps("Supprimer le brouillon et la dictée")
        sees("Écrire une recette")
        seesNot("Recette à relire")
        assertTrue(recipes().isEmpty())
        assertTrue(folder.list().isNullOrEmpty())
    }

    @Test
    fun `US-17 reecouter la dictee pendant la relecture`() = with(person) {
        reviews()
        sees("Durée : 2:14")
        tapsIcon("Écouter la dictée")
        player.plays(48)
        sees("0:48 sur 2:14")
        compose.activity.capture("relire-reecoute-clair")
        tapsIcon("Mettre en pause")
        assertFalse(player.running)
        sees("0:48 sur 2:14")
        // La réécoute reprend où elle s'était arrêtée, puis revient au début à la fin.
        tapsIcon("Écouter la dictée")
        player.plays(86)
        sees("2:14 sur 2:14")
        player.stop()
        sees("Durée : 2:14")
        tapsIcon("Écouter la dictée")
        taps("Retour")
        taps("Garder pour plus tard")
        sees("Recette à relire")
        assertFalse(player.running)
    }

    @Test
    fun `US-17 dicter propose de relire d abord`() = with(person) {
        reviews()
        taps("Retour")
        taps("Garder pour plus tard")
        taps("Dicter une recette")
        sees("Kotokoto garde une dictée à la fois. Relisez « Crumble aux pommes », ou supprimez-la pour en commencer une autre.")
        captureDialog("dicter-recette-a-relire-clair")
        taps("Relire la recette")
        seesPart("quantités à compléter")
    }

    @Test
    fun `US-17 une recette lue avec la 0_12_0 se relit et s enregistre`() = with(person) {
        File(folder, "ancienne").mkdirs()
        File(folder, "ancienne/audio.pcm").writeBytes(ByteArray(20 * Pcm.BYTES_PER_SECOND))
        File(folder, "ancienne/dictation.json").writeText(
            """{"id":"ancienne","createdAt":5,"finished":true,"recipe":{"title":"Soupe","servings":null,"prep_minutes":null,
            "cook_minutes":null,"ingredients":[{"name":"potiron","quantity":null,"unit":null}],"steps":[],"note":null}}""",
        )
        opens()
        taps("Relire")
        sees("1 quantité à compléter")
        taps("Enregistrer")
        eventually("la soupe est dans le carnet") { it.singleOrNull()?.title == "Soupe" }
        assertEquals(0, asked.get())
    }

    @Test
    fun `US-17 une dictee supprimee pendant la mise en forme ne revient pas`() {
        dictated()
        compose.runOnUiThread {
            dictations.format()
            dictations.delete()
        }
        answer.complete(GeminiAnswer.Draft(crumble))
        compose.waitForIdle()
        assertNull(dictations.current.value)
        assertFalse(dictations.formatting.value)
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-17 la relecture en sombre`() = with(person) {
        dictated()
        taps("Ouvrir")
        sees("Gemini met votre recette en forme")
        compose.activity.capture("mise-en-forme-sombre")
        answer.complete(GeminiAnswer.Draft(crumble))
        sees("Relire la recette")
        compose.activity.capture("relire-haut-sombre")
        scrollsAndTaps("Sucre")
        compose.activity.capture("relire-completer-sombre")
    }

    private companion object {
        val crumble = DraftRecipe(
            title = "Crumble aux pommes",
            from = "Mamie Jeanne",
            category = Category.DESSERT,
            servings = 6,
            prepMinutes = null,
            cookMinutes = 35,
            ingredients = listOf(
                DraftIngredient("pommes", "4", null),
                DraftIngredient("farine", "150", "grammes"),
                DraftIngredient("sucre", null, null),
                DraftIngredient("poudre d’amandes", null, null),
            ),
            steps = listOf("Couper les pommes en morceaux.", "Enfourner 35 min à 180 °C."),
            note = null,
        )
    }
}
