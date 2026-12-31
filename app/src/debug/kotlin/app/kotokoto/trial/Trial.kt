package app.kotokoto.trial

import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.Voice
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class KeyResult { INCOMPLETE, REFUSED, SAVED, SAVED_UNCHECKED }

/** Tout l'essai de dictée. Il vit aussi longtemps que l'app, pour finir son travail écran fermé. */
class Trial(
    val store: TrialStore,
    private val recorder: Recorder,
    private val packVoice: (File) -> Voice,
    private val gemini: GeminiClient,
    private val checker: KeyChecker,
    private val vault: KeyVault,
    private val scope: CoroutineScope,
) {
    /** Les dictées que Gemini met en forme en ce moment. */
    private val _running = MutableStateFlow<Set<String>>(emptySet())
    val running: StateFlow<Set<String>> = _running.asStateFlow()

    /** La dictée que le micro écoute en ce moment. */
    private val _listening = MutableStateFlow<String?>(null)
    val listening: StateFlow<String?> = _listening.asStateFlow()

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

    fun seconds(id: String): Int = Pcm.seconds(store.audio(id))

    fun listen(id: String): Boolean {
        if (store.get(id)?.finished != false || store.audio(id).length() >= Pcm.MAX_BYTES) return false
        _listening.value = id
        val started = recorder.start(store.audio(id)) { _listening.compareAndSet(id, null) }
        if (!started) _listening.value = null
        return started
    }

    fun pause() {
        recorder.stop()
        _listening.value = null
    }

    fun finish(id: String) {
        pause()
        store.update(id) { it.copy(finished = true) }
        process(id)
    }

    /** Demande la recette à Gemini, une seule fois : une réponse déjà obtenue n'est pas redemandée. */
    fun process(id: String) {
        val dictation = store.get(id)?.takeIf { it.finished } ?: return
        // Sans clé, le résultat reste vide et l'écran dit quoi faire.
        val key = vault.read() ?: return
        if (dictation.result?.recipe != null || id in _running.getAndUpdate { it + id }) return
        scope.launch {
            try {
                store.setResult(id, null)
                val voice = withContext(Dispatchers.IO) { packVoice(store.audio(id)) }
                val result = when (val answer = gemini.format(key, voice)) {
                    is GeminiAnswer.Draft -> VoiceResult(recipe = answer.recipe)
                    is GeminiAnswer.Failure -> VoiceResult(failure = answer.reason)
                }
                store.setResult(id, result)
            } finally {
                _running.update { it - id }
            }
        }
    }

    fun review(id: String, review: Review) {
        store.get(id)?.result?.let { store.setResult(id, it.copy(review = review)) }
    }

    private companion object {
        const val MIN_KEY = 30
    }
}
