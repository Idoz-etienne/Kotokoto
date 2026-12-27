package app.kotokoto.trial

import app.kotokoto.core.dictation.ClaudeAnswer
import app.kotokoto.core.dictation.ClaudeModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Où en est le traitement d'une dictée terminée. */
sealed interface Work {
    data object Transcribing : Work
    data object Downloading : Work
    data object Formatting : Work
    data object NoWords : Work
    data object Unsupported : Work
    data class SpeechFailed(val detail: String) : Work
}

/** Tout l'essai de dictée. Il vit aussi longtemps que l'app, pour finir son travail écran fermé. */
class Trial(
    val store: TrialStore,
    private val recorder: Recorder,
    private val transcriber: Transcriber,
    private val claude: ClaudeClient,
    private val vault: KeyVault,
    private val scope: CoroutineScope,
) {
    private val _work = MutableStateFlow<Map<String, Work>>(emptyMap())
    val work: StateFlow<Map<String, Work>> = _work.asStateFlow()

    /** La dictée que le micro écoute en ce moment. */
    private val _listening = MutableStateFlow<String?>(null)
    val listening: StateFlow<String?> = _listening.asStateFlow()

    private val _keyEnding = MutableStateFlow(vault.read()?.takeLast(4))
    val keyEnding: StateFlow<String?> = _keyEnding.asStateFlow()

    fun saveKey(key: String): Boolean {
        val clean = key.trim()
        if (!clean.startsWith(KEY_PREFIX) || clean.length < MIN_KEY || clean.any { it.isWhitespace() || it.code > 126 }) return false
        vault.write(clean)
        _keyEnding.value = clean.takeLast(4)
        return true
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
        if (_work.value[id].let { it is Work.Transcribing || it is Work.Downloading || it is Work.Formatting }) return
        val dictation = store.get(id)?.takeIf { it.finished } ?: return
        if (dictation.text != null && ClaudeModel.entries.all { dictation.results[it]?.recipe != null }) return
        setWork(id, if (dictation.text == null) Work.Transcribing else Work.Formatting)
        scope.launch {
            val text = dictation.text ?: transcribe(id) ?: return@launch
            setWork(id, Work.Formatting)
            coroutineScope { ClaudeModel.entries.forEach { launch { format(id, it, text) } } }
            setWork(id, null)
        }
    }

    private suspend fun transcribe(id: String): String? {
        val wav = store.wav(id)
        withContext(Dispatchers.IO) { Pcm.toWav(store.audio(id), wav) }
        val transcript = transcriber.transcribe(wav) { setWork(id, Work.Downloading) }
        wav.delete()
        when (transcript) {
            is Transcript.Failed -> setWork(id, Work.SpeechFailed(transcript.detail))
            Transcript.Unsupported -> setWork(id, Work.Unsupported)
            is Transcript.Text -> {
                if (transcript.text.isNotBlank()) {
                    store.update(id) { it.copy(text = transcript.text) }
                    return transcript.text
                }
                setWork(id, Work.NoWords)
            }
        }
        return null
    }

    private suspend fun format(id: String, model: ClaudeModel, text: String) {
        val before = store.get(id)?.results?.get(model)
        if (before?.recipe != null) return
        // Sans clé, le résultat reste vide et l'écran dit quoi faire.
        val key = vault.read() ?: return
        store.update(id) { it.copy(results = it.results - model) }
        val result = when (val answer = claude.format(key, model, text)) {
            is ClaudeAnswer.Draft -> ModelResult(recipe = answer.recipe)
            is ClaudeAnswer.Failure -> ModelResult(failure = answer.reason)
        }
        store.update(id) { it.copy(results = it.results + (model to result)) }
    }

    fun review(id: String, model: ClaudeModel, review: Review) {
        store.update(id) { d ->
            val result = d.results[model] ?: return@update d
            d.copy(results = d.results + (model to result.copy(review = review)))
        }
    }

    private fun setWork(id: String, work: Work?) = _work.update { if (work == null) it - id else it + (id to work) }

    private companion object {
        const val KEY_PREFIX = "sk-ant-"
        const val MIN_KEY = 40
    }
}
