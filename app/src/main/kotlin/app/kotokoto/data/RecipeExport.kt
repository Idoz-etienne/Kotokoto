package app.kotokoto.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import app.kotokoto.R
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeFile
import app.kotokoto.core.RecipeText
import app.kotokoto.core.Servings
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Écrit les recettes dans un fichier, à l'endroit choisi ou pour une autre app. */
class RecipeExport(private val context: Context, private val recipes: RecipeRepository, private val clock: Clock) {

    fun notebookFileName(): String = RecipeFile.name(LocalDate.now(clock))

    /** Enregistre tout le carnet dans [target]. Rend `false` si le fichier n'a pas pu être écrit en entier. */
    suspend fun saveNotebook(target: Uri): Boolean {
        val text = RecipeFile.write(recipes.observeAll().first(), clock.instant())
        return withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Fichier inaccessible")
                stream.use { it.write(text.toByteArray()) }
                true
            } catch (_: Exception) {
                // Un stockage plein, retiré ou refusé : un fichier à moitié écrit passerait pour une copie complète.
                delete(target)
                false
            }
        }
    }

    /** Certains espaces de rangement refusent la suppression : le message d'erreur reste affiché. */
    private fun delete(target: Uri) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, target)
        } catch (_: Exception) {
        }
    }

    suspend fun sendNotebook(): Intent? = send(notebookFileName(), recipes.observeAll().first())

    suspend fun sendRecipe(recipe: Recipe): Intent? = send(RecipeFile.name(recipe), listOf(recipe), recipe)

    /** Le choix de l'app qui recevra la recette en toutes lettres, sans fichier : WhatsApp ignore le texte joint à un fichier. */
    fun sendText(recipe: Recipe): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, recipe.title)
            .putExtra(Intent.EXTRA_TEXT, message(recipe))
        return Intent.createChooser(send, null)
    }

    /** La recette en toutes lettres : elle se lit aussi sans Kotokoto. Une rubrique vide n'y figure pas. */
    private fun message(recipe: Recipe): String {
        fun title(id: Int) = context.getString(id)
        val facts = listOfNotNull(
            recipe.servings?.let { title(R.string.servings) to Servings.text(it, recipe.servingsMax) },
            recipe.prepMinutes?.let { title(R.string.prep) to RecipeText.duration(it) },
            recipe.cookMinutes?.let { title(R.string.cook) to RecipeText.duration(it) },
        ).map { (name, value) -> context.getString(R.string.message_fact, name, value) }
        val from = recipe.from.takeIf { it.isNotEmpty() }?.let { context.getString(R.string.recipe_from, it) }
        val ingredients = recipe.ingredients.map { "- ${RecipeText.ingredientLine(it)}" }
        val steps = recipe.steps.mapIndexed { index, step -> "${index + 1}. ${step.text}" }
        return listOf(
            listOfNotNull(recipe.title, from),
            facts,
            if (ingredients.isEmpty()) ingredients else listOf(title(R.string.ingredients)) + ingredients,
            if (steps.isEmpty()) steps else listOf(title(R.string.steps)) + steps,
            if (recipe.note.isEmpty()) emptyList() else listOf(title(R.string.note), recipe.note),
        ).filter { it.isNotEmpty() }.joinToString("\n\n") { it.joinToString("\n") }
    }

    /** Le choix de l'app qui recevra le fichier, ou `null` si le fichier n'a pas pu être préparé. */
    private suspend fun send(name: String, content: List<Recipe>, spelled: Recipe? = null): Intent? = withContext(Dispatchers.IO) {
        try {
            // Un dossier par envoi : une app encore en train de lire l'envoi d'avant garde son fichier.
            val root = File(context.cacheDir, FOLDER)
            val now = clock.millis()
            root.listFiles()?.filter { now - (it.name.toLongOrNull() ?: 0) > DAY }?.forEach { it.deleteRecursively() }
            val file = File(File(root, now.toString()).apply { mkdirs() }, name)
            file.writeText(RecipeFile.write(content, clock.instant()))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType(RecipeFile.MIME_TYPE)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TITLE, name)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val text = spelled?.let(::message)
            if (spelled != null) send.putExtra(Intent.EXTRA_SUBJECT, spelled.title).putExtra(Intent.EXTRA_TEXT, text)
            // Certaines apps ne lisent que le ClipData : il porte le texte et le fichier, comme celui qu'Android prépare.
            send.clipData = ClipData(name, arrayOf(RecipeFile.MIME_TYPE), ClipData.Item(text, null, uri))
            Intent.createChooser(send, null)
        } catch (_: IOException) {
            null
        }
    }

    private companion object {
        const val FOLDER = "exports"
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
