package app.kotokoto.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import app.kotokoto.core.Recipe
import app.kotokoto.core.RecipeFile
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

    suspend fun sendRecipe(recipe: Recipe): Intent? = send(RecipeFile.name(recipe), listOf(recipe))

    /** Le choix de l'app qui recevra le fichier, ou `null` si le fichier n'a pas pu être préparé. */
    private suspend fun send(name: String, content: List<Recipe>): Intent? = withContext(Dispatchers.IO) {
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
            send.clipData = ClipData.newUri(context.contentResolver, name, uri)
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
