package app.kotokoto.dictation

import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.ReviewedDraft
import app.kotokoto.core.dictation.Voice
import app.kotokoto.ui.RecipeReview
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class KeyResult { INCOMPLETE, REFUSED, SAVED, SAVED_UNCHECKED }

/** La dictée, du micro à la recette. Elle vit aussi longtemps que l'app, pour finir son travail écran fermé. */
class Dictations(
    private val store: DictationStore,
    private val recorder: Recorder,
    private val player: Player,
    private val packVoice: (File) -> Voice,
    private val gemini: GeminiClient,
    private val checker: KeyChecker,
    private val vault: KeyVault,
    private val scope: CoroutineScope,
) {
    val current: StateFlow<Dictation?> = store.dictation

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()

    /** Gemini met la dictée en forme en ce moment. */
    private val _formatting = MutableStateFlow(false)
    val formatting: StateFlow<Boolean> = _formatting.asStateFlow()
    private var work: Job? = null

    /** La personne réécoute sa dictée. */
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    /** L'octet où la réécoute reprendra. */
    @Volatile
    private var heard = 0L

    private val _keyEnding = MutableStateFlow(vault.read()?.takeLast(4))
    val keyEnding: StateFlow<String?> = _keyEnding.asStateFlow()

    /** Google vérifie la clé avant qu'elle soit gardée. S'il ne répond pas, elle est gardée quand même. */
    fun saveKey(key: String, onResult: (KeyResult) -> Unit) {
        val clean = key.trim()
        // Google a plusieurs formes de clés : seule une copie incomplète est refusée ici.
        if (clean.length < MIN_KEY || clean.any { it.isWhitespace() || it.code > 126 }) return onResult(KeyResult.INCOMPLETE)
        scope.launch {
            val problem = checker.check(clean)
            if (problem == FailureReason.KEY_REFUSED) return@launch onResult(KeyResult.REFUSED)
            vault.write(clean)
            _keyEnding.value = clean.takeLast(4)
            onResult(if (problem == null) KeyResult.SAVED else KeyResult.SAVED_UNCHECKED)
        }
    }

    fun deleteKey() {
        vault.write(null)
        _keyEnding.value = null
    }

    /** La durée de la dictée, 0 s'il n'y en a pas. */
    fun seconds(): Int = current.value?.let { Pcm.seconds(store.audio(it.id)) } ?: 0

    /** Commence une dictée, ou reprend celle qui est en pause. Renvoie `false` si le micro n'est pas disponible. */
    fun listen(): Boolean {
        // Une dictée vide ne se reprend pas : une autre la remplace, avec la bonne heure.
        val dictation = current.value?.takeIf { it.finished || seconds() > 0 } ?: store.create()
        val audio = store.audio(dictation.id)
        if (dictation.finished || audio.length() >= Pcm.MAX_BYTES) return false
        _listening.value = true
        val started = recorder.start(audio) { _listening.value = false }
        if (!started) _listening.value = false
        return started
    }

    fun pause() {
        recorder.stop()
        _listening.value = false
    }

    /** Réécoute la dictée, là où la dernière écoute s'est arrêtée. */
    fun play() {
        val audio = current.value?.let { store.audio(it.id) } ?: return
        _playing.value = true
        val started = player.play(audio, heard) { reached ->
            heard = if (reached >= audio.length()) 0 else reached
            _playing.value = false
        }
        if (!started) _playing.value = false
    }

    fun stopPlaying() = player.stop()

    fun heardSeconds(): Int = ((if (_playing.value) player.position() else heard) / Pcm.BYTES_PER_SECOND).toInt()

    fun finish() {
        pause()
        current.value?.let { dictation -> store.update(dictation.id) { it.copy(finished = true) } }
        format()
    }

    /** Efface l'enregistrement et la recette qui en a été tirée. */
    fun delete() {
        pause()
        stopPlaying()
        heard = 0
        work?.cancel()
        work = null
        _formatting.value = false
        store.delete()
    }

    /** La recette à relire, ou `null` si Gemini n'a pas encore répondu. */
    fun review(): RecipeReview? {
        val dictation = current.value ?: return null
        val start = dictation.review
            ?: ReviewedDraft.of(dictation.recipe ?: return null) { UUID.randomUUID().toString() }
                .also { made -> store.update(dictation.id) { it.copy(review = made) } }
        return object : RecipeReview {
            override val start = start
            override fun keep(draft: ReviewedDraft) = store.update(dictation.id) { it.copy(review = draft) }
            override fun done() = delete()
        }
    }

    /** Demande la recette à Gemini, une seule fois : une réponse déjà obtenue n'est pas redemandée. */
    fun format() {
        val dictation = current.value?.takeIf { it.finished && it.recipe == null } ?: return
        // Sans clé, le résultat reste vide et l'écran dit quoi faire.
        val key = vault.read() ?: return
        if (_formatting.value) return
        _formatting.value = true
        work = scope.launch {
            store.update(dictation.id) { it.copy(failure = null) }
            val answer = try {
                val voice = withContext(Dispatchers.IO) { packVoice(store.audio(dictation.id)) }
                gemini.format(key, voice)
            } catch (_: IOException) {
                GeminiAnswer.Failure(FailureReason.OTHER)
            }
            // Supprimée pendant ce temps : la réponse ne concerne plus personne.
            ensureActive()
            store.update(dictation.id) {
                when (answer) {
                    is GeminiAnswer.Draft -> it.copy(recipe = answer.recipe)
                    is GeminiAnswer.Failure -> it.copy(failure = answer.reason)
                }
            }
            _formatting.value = false
        }
    }

    private companion object {
        const val MIN_KEY = 30
    }
}
