package app.kotokoto.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import app.kotokoto.core.RecipeFile
import app.kotokoto.core.RecipeFileContent
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PickedFile(val name: String, val content: RecipeFileContent)

/** Lit le fichier choisi, quel qu'il soit : une photo ou une vidéo est seulement « illisible ». */
class RecipeImportReader(private val context: Context) {

    suspend fun read(source: Uri): PickedFile = withContext(Dispatchers.IO) {
        val content = try {
            context.contentResolver.openInputStream(source)?.use { it.readText() }?.let(RecipeFile::read)
        } catch (_: Exception) {
            // Fichier déplacé, accès refusé, espace en ligne injoignable.
            null
        }
        PickedFile(name(source), content ?: RecipeFileContent.Unreadable)
    }

    /** `null` au-delà de [MAX_BYTES] : aucun carnet n'atteint cette taille, une vidéo si. */
    private fun InputStream.readText(): String? {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = read(buffer)
            if (count < 0) return bytes.toByteArray().decodeToString()
            if (bytes.size() + count > MAX_BYTES) return null
            bytes.write(buffer, 0, count)
        }
    }

    private fun name(source: Uri): String {
        val shown = try {
            context.contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: Exception) {
            null
        }
        return shown ?: source.lastPathSegment.orEmpty().substringAfterLast('/')
    }

    private companion object {
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
