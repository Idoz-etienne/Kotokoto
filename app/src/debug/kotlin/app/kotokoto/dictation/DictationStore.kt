package app.kotokoto.dictation

import android.util.AtomicFile
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.ReviewedDraft
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** [recipe] et [failure] sont vides tant que la réponse de Gemini est en route ou à demander. */
@Serializable
data class Dictation(
    val id: String,
    val createdAt: Long,
    /** « Terminer » a été touché : on ne peut plus rien ajouter à l'enregistrement. */
    val finished: Boolean = false,
    val recipe: DraftRecipe? = null,
    val failure: FailureReason? = null,
    /** La recette telle que la personne l'a laissée. Vide tant que la relecture n'a pas commencé. */
    val review: ReviewedDraft? = null,
)

/**
 * La dictée en cours ou gardée : une seule à la fois, dans son dossier, avec `dictation.json` et `audio.pcm`.
 * Rien ne se perd si l'app se ferme.
 */
class DictationStore(private val root: File, private val clock: Clock) {

    private val _dictation = MutableStateFlow(read())
    val dictation: StateFlow<Dictation?> = _dictation.asStateFlow()

    /** Remplace la dictée précédente, son enregistrement compris. */
    @Synchronized
    fun create(): Dictation {
        delete()
        return Dictation(UUID.randomUUID().toString(), clock.millis()).also(::save)
    }

    /** Sans effet si cette dictée a été supprimée entre-temps. */
    @Synchronized
    fun update(id: String, change: (Dictation) -> Dictation) {
        _dictation.value?.takeIf { it.id == id }?.let { save(change(it)) }
    }

    @Synchronized
    fun delete() {
        _dictation.value?.let { File(root, it.id).deleteRecursively() }
        _dictation.value = null
    }

    fun audio(id: String): File = File(File(root, id), "audio.pcm")

    private fun save(dictation: Dictation) {
        val file = AtomicFile(File(File(root, dictation.id).apply { mkdirs() }, META))
        val stream = file.startWrite()
        try {
            stream.write(Json.encodeToString(dictation).toByteArray())
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
        _dictation.value = dictation
    }

    private fun read(): Dictation? = root.listFiles().orEmpty()
        .mapNotNull { folder ->
            runCatching {
                tolerant.decodeFromString<Dictation>(AtomicFile(File(folder, META)).readFully().decodeToString())
            }.getOrNull()
        }
        .maxByOrNull { it.createdAt }

    private companion object {
        const val META = "dictation.json"

        val tolerant = Json {
            ignoreUnknownKeys = true
            // Une catégorie retirée de l'app ne fait pas perdre la dictée.
            coerceInputValues = true
        }
    }
}
