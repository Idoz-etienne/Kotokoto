package app.kotokoto.trial

import app.kotokoto.core.dictation.DictationInput
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.Route
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Où en est la transcription d'une dictée terminée. */
sealed interface Work {
    data object Transcribing : Work
    data object Downloading : Work
    data object NoWords : Work
    data object Unsupported : Work
    data class SpeechFailed(val detail: String) : Work
}

enum class KeyResult { INCOMPLETE, REFUSED, SAVED, SAVED_UNCHECKED }

/** Tout l'essai de dictée. Il vit aussi longtemps que l'app, pour finir son travail écran fermé. */
class Trial(
    val store: TrialStore,
    private val recorder: Recorder,
    private val transcriber: Transcriber,
    private val packVoice: (File) -> DictationInput.Voice,
    private val gemini: GeminiClient,
    private val checker: KeyChecker,
    private val vault: KeyVault,
    private val scope: CoroutineScope,
) {
    private val _work = MutableStateFlow<Map<String, Work>>(emptyMap())
    val work: StateFlow<Map<String, Work>> = _work.asStateFlow()

    /** Les dictées en cours de traitement, et les chemins où Gemini travaille. */
    private val _running = MutableStateFlow<Set<String>>(emptySet())
    val running: StateFlow<Set<String>> = _running.asStateFlow()
    private val _asking = MutableStateFlow<Set<Pair<String, Route>>>(emptySet())
    val asking: StateFlow<Set<Pair<String, Route>>> = _asking.asStateFlow()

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

    /** Reprend le traitement là où il manque quelque chose. Ce qui est déjà obtenu n'est pas refait. */
    fun process(id: String) {
        val dictation = store.get(id)?.takeIf { it.finished } ?: return
        if (dictation.text != null && Route.entries.all { dictation.results[it]?.recipe != null }) return
        if (id in _running.getAndUpdate { it + id }) return
        scope.launch {
            try {
                coroutineScope {
                    launch {
                        ask(id, Route.VOICE) { withContext(Dispatchers.IO) { packVoice(store.audio(id)) } }
                    }
                    launch {
                        val text = dictation.text ?: transcribe(id) ?: return@launch
                        ask(id, Route.TEXT) { DictationInput.Text(text) }
                    }
                }
            } finally {
                _running.update { it - id }
            }
        }
    }

    private suspend fun transcribe(id: String): String? {
        setWork(id, Work.Transcribing)
        val wav = store.wav(id)
        withContext(Dispatchers.IO) { Pcm.toWav(store.audio(id), wav) }
        val transcript = transcriber.transcribe(wav) { setWork(id, Work.Downloading) }
        wav.delete()
        when (transcript) {
            is Transcript.Failed -> setWork(id, Work.SpeechFailed(transcript.detail))
            Transcript.Unsupported -> setWork(id, Work.Unsupported)
            is Transcript.Text -> {
                if (transcript.text.isNotBlank()) {
                    store.update(id) { it.copy(text = transcript.text, notTranscribed = false) }
                    setWork(id, null)
                    return transcript.text
                }
                setWork(id, Work.NoWords)
            }
        }
        store.update(id) { it.copy(notTranscribed = true) }
        return null
    }

    private suspend fun ask(id: String, route: Route, input: suspend () -> DictationInput) {
        if (store.get(id)?.results?.get(route)?.recipe != null) return
        // Sans clé, le résultat reste vide et l'écran dit quoi faire.
        val key = vault.read() ?: return
        _asking.update { it + (id to route) }
        try {
            store.update(id) { it.copy(results = it.results - route) }
            val result = when (val answer = gemini.format(key, input())) {
                is GeminiAnswer.Draft -> RouteResult(recipe = answer.recipe)
                is GeminiAnswer.Failure -> RouteResult(failure = answer.reason)
            }
            store.update(id) { it.copy(results = it.results + (route to result)) }
        } finally {
            _asking.update { it - (id to route) }
        }
    }

    fun review(id: String, route: Route, review: Review) {
        store.update(id) { d ->
            val result = d.results[route] ?: return@update d
            d.copy(results = d.results + (route to result.copy(review = review)))
        }
    }

    private fun setWork(id: String, work: Work?) = _work.update { if (work == null) it - id else it + (id to work) }

    private companion object {
        const val MIN_KEY = 30
    }
}
