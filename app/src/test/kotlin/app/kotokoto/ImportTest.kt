package app.kotokoto

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeFile
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Tests système : importer un fichier, sans jamais rien écraser. */
@RunWith(RobolectricTestRunner::class)
class ImportTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }

    /** Le fichier choisi dans l'écran du téléphone, après avoir touché l'entrée du menu ou le bouton. */
    private fun choosesFile(name: String, content: ByteArray) {
        val file = File(compose.activity.cacheDir, name).apply { writeBytes(content) }
        chooses(Uri.fromFile(file))
    }

    private fun chooses(file: Uri?) {
        compose.waitUntil(NotebookRobot.WAIT) {
            shadowOf(Looper.getMainLooper()).idle()
            shadowOf(compose.activity).peekNextStartedActivityForResult() != null
        }
        val asked = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, asked.action)
        val result = if (file == null) Activity.RESULT_CANCELED else Activity.RESULT_OK
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(asked, result, Intent().setData(file)) }
        compose.waitForIdle()
    }

    private fun exported(vararg recipes: Recipe) = RecipeFile.write(recipes.toList(), Instant.EPOCH).toByteArray()

    private fun NotebookRobot.imports(name: String, content: ByteArray) {
        goesToSettings()
        taps("Importer des recettes")
        choosesFile(name, content)
        sees(name)
    }

    private val changed = tartiflette.copy(note = "Sans salade.")

    @Test
    fun `US-11 je vois ce qui sera ajoute, puis je l ajoute`() = with(person) {
        has(tartiflette, others[1])
        val before = recipes()
        imports("kotokoto-2026-12-20.json", exported(changed, *others))
        sees("6 recettes dans ce fichier")
        sees("nouvelles, à ajouter")
        sees("déjà dans votre carnet")
        sees("différente de la vôtre")
        seesPart("« Tartiflette (importée) »")
        compose.activity.capture("import-clair")
        assertEquals(before, recipes())
        taps("Ajouter 5 recettes")
        sees("5 recettes ajoutées à votre carnet")
        compose.activity.capture("import-fait-clair")
        val after = recipes()
        assertEquals(7, after.size)
        assertTrue(after.containsAll(before))
        assertEquals("Sans salade.", after.single { it.title == "Tartiflette (importée)" }.note)
        assertEquals(1, after.map { it.notebookId }.toSet().size)
        // Le message s'efface, et l'import ne reste pas derrière « Retour ».
        waits(5_100)
        seesNot("5 recettes ajoutées à votre carnet")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-11 importer de nouveau le meme fichier n ajoute rien`() = with(person) {
        has(tartiflette)
        val file = exported(changed, *others)
        imports("kotokoto.json", file)
        compose.activity.capture("import-sombre")
        taps("Ajouter 6 recettes")
        findsRecipe("Tartiflette (importée)")
        imports("kotokoto.json", file)
        sees("Tout est déjà dans votre carnet. Il n’y a rien à ajouter.")
        compose.activity.capture("import-rien-sombre")
        taps("Retour au carnet")
        findsRecipe("Tartiflette (importée)")
        assertEquals(7, recipes().size)
    }

    @Test
    fun `US-11 un carnet exporte revient entier dans un carnet vide`() = with(person) {
        sees("Votre carnet vous attend")
        imports("kotokoto.json", exported(tartiflette.copy(createdAt = 7, updatedAt = 8)))
        taps("Ajouter 1 recette")
        sees("1 recette ajoutée à votre carnet")
        val back = recipes().single()
        assertEquals(tartiflette.id to 7L, back.id to back.createdAt)
        fun Recipe.words() = listOf(title, from, category, servings, servingsMax, prepMinutes, cookMinutes, note, steps.map { it.text }) +
            ingredients.map { Triple(it.name, it.quantity, it.unit) }
        assertEquals(tartiflette.words(), back.words())
    }

    @Test
    fun `US-11 un fichier illisible ne change rien, et j en choisis un autre`() = with(person) {
        has(tartiflette)
        val before = recipes()
        imports("photo-vacances.jpg", ByteArray(5_000) { it.toByte() })
        sees("Fichier non reconnu")
        compose.activity.capture("import-illisible-clair")
        assertEquals(before, recipes())
        taps("Choisir un autre fichier")
        choosesFile("kotokoto.json", exported(others[0]))
        sees("nouvelle, à ajouter")
        taps("Ajouter 1 recette")
        sees("Citronnade")
    }

    @Test
    fun `US-11 une recherche en cours ne cache pas les recettes ajoutees`() = with(person) {
        has(tartiflette)
        fills("Rechercher", "tartiflette")
        imports("kotokoto.json", exported(others[0]))
        taps("Ajouter 1 recette")
        findsRecipe(others[0].title)
        findsRecipe("Tartiflette")
    }

    @Test
    fun `US-11 un fichier trop recent demande de mettre l app a jour`() = with(person) {
        has(tartiflette)
        imports("kotokoto.json", """{"app": "kotokoto", "format": 99}""".toByteArray())
        seesPart("Mettez l’app à jour")
    }

    @Test
    fun `US-11 un fichier disparu est signale`() = with(person) {
        has(tartiflette)
        val gone = Uri.parse("content://fichiers/kotokoto.json")
        shadowOf(compose.activity.contentResolver).registerInputStreamSupplier(gone) { throw FileNotFoundException() }
        goesToSettings()
        taps("Importer des recettes")
        chooses(gone)
        sees("Fichier non reconnu")
    }

    @Test
    fun `US-11 renoncer au choix du fichier laisse sur les reglages`() = with(person) {
        has(tartiflette)
        goesToSettings()
        taps("Importer des recettes")
        chooses(null)
        sees("Thème")
        assertEquals(1, recipes().size)
    }
}
