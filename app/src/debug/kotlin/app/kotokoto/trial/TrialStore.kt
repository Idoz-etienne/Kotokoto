package app.kotokoto.trial

import android.util.AtomicFile
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import java.io.File
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Les situations de l'essai, et combien de dictées chacune demande : 10 en tout. */
enum class Kind(val target: Int) {
    PLAIN(4),
    NOISY(2),
    SHORT_PAUSE(1),
    LONG_PAUSE(1),
    APP_CLOSED(1),
    CALL(1),
}

@Serializable
data class Review(val rightIngredients: Int, val invented: Boolean, val lost: Boolean, val minutes: Int)

/** La réponse de Gemini. */
@Serializable
data class VoiceResult(
    val recipe: DraftRecipe? = null,
    val failure: FailureReason? = null,
    val review: Review? = null,
)

/** La 0.6.0 gardait aussi une réponse « TEXT », tirée de la transcription : elle est ignorée. */
@Serializable
data class Answers(@SerialName("VOICE") val voice: VoiceResult? = null)

@Serializable
data class Dictation(
    val id: String,
    val kind: Kind,
    val createdAt: Long,
    /** « Terminer » a été touché : on ne peut plus rien ajouter à l'enregistrement. */
    val finished: Boolean = false,
    val answers: Answers = Answers(),
) {
    /** Vide tant que la réponse est en route ou à demander. */
    val result: VoiceResult? get() = answers.voice
}

/**
 * Les dictées de l'essai, chacune dans son dossier : `dictation.json` et `audio.pcm`.
 * Rien ne se perd si l'app se ferme.
 */
class TrialStore(private val root: File, private val clock: Clock) {

    private val _dictations = MutableStateFlow(readAll())
    val dictations: StateFlow<List<Dictation>> = _dictations.asStateFlow()

    fun get(id: String): Dictation? = _dictations.value.firstOrNull { it.id == id }

    fun create(kind: Kind): Dictation =
        Dictation(UUID.randomUUID().toString(), kind, clock.millis()).also { save(it) }

    @Synchronized
    fun update(id: String, change: (Dictation) -> Dictation): Dictation? = get(id)?.let(change)?.also { save(it) }

    fun setResult(id: String, result: VoiceResult?) = update(id) { it.copy(answers = Answers(result)) }

    fun audio(id: String): File = File(folder(id), "audio.pcm")

    @Synchronized
    private fun save(dictation: Dictation) {
        val file = AtomicFile(File(folder(dictation.id), META))
        val stream = file.startWrite()
        try {
            stream.write(Json.encodeToString(dictation).toByteArray())
            file.finishWrite(stream)
        } catch (e: java.io.IOException) {
            file.failWrite(stream)
            throw e
        }
        _dictations.value = (_dictations.value.filterNot { it.id == dictation.id } + dictation).sortedBy { it.createdAt }
    }

    private fun folder(id: String) = File(root, id).apply { mkdirs() }

    private fun readAll(): List<Dictation> = root.listFiles().orEmpty()
        .mapNotNull { folder ->
            runCatching {
                tolerant.decodeFromString<Dictation>(AtomicFile(File(folder, META)).readFully().decodeToString())
            }.getOrNull()
        }
        .sortedBy { it.createdAt }

    private companion object {
        const val META = "dictation.json"

        val tolerant = Json {
            ignoreUnknownKeys = true
            // Une catégorie retirée de l'app ne fait pas perdre la dictée.
            coerceInputValues = true
        }
    }
}

/** Le bilan de l'essai, à comparer aux seuils de l'essai. */
data class Summary(val reviews: Int, val rightOutOfTen: Double, val invented: Int, val lost: Int, val minutes: Double)

fun List<Dictation>.summary(): Summary? {
    val rated = mapNotNull { it.result }.filter { it.review != null && it.recipe != null }
    if (rated.isEmpty()) return null
    val scores = rated.mapNotNull { result ->
        val total = result.recipe!!.ingredients.size
        if (total == 0) null else result.review!!.rightIngredients.coerceAtMost(total) * 10.0 / total
    }
    return Summary(
        reviews = rated.size,
        rightOutOfTen = if (scores.isEmpty()) 0.0 else scores.average(),
        invented = rated.count { it.review!!.invented },
        lost = rated.count { it.review!!.lost },
        minutes = rated.map { it.review!!.minutes }.average(),
    )
}
