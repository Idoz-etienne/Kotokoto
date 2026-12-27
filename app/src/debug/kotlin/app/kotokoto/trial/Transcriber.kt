package app.kotokoto.trial

import android.os.Build
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.SpeechRecognition
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerResponse
import com.google.mlkit.genai.speechrecognition.speechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.speechRecognizerRequest
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.takeWhile

sealed interface Transcript {
    data class Text(val text: String) : Transcript
    data object Unsupported : Transcript
    data class Failed(val detail: String) : Transcript
}

fun interface Transcriber {
    /** Transcrit sur le téléphone. [onDownload] : le téléphone doit d'abord télécharger le français. */
    suspend fun transcribe(wav: File, onDownload: () -> Unit): Transcript
}

/** Reconnaissance vocale de ML Kit, en mode de base : le seul que le Galaxy S24 propose. */
class MlKitTranscriber : Transcriber {

    override suspend fun transcribe(wav: File, onDownload: () -> Unit): Transcript {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return Transcript.Unsupported
        val recognizer = SpeechRecognition.getClient(
            speechRecognizerOptions {
                locale = Locale.FRANCE
                preferredMode = SpeechRecognizerOptions.Mode.MODE_BASIC
            },
        )
        return try {
            when (recognizer.checkStatus()) {
                FeatureStatus.UNAVAILABLE -> return Transcript.Unsupported
                FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> {
                    onDownload()
                    recognizer.download()
                        .takeWhile { it !is DownloadStatus.DownloadCompleted }
                        .collect { if (it is DownloadStatus.DownloadFailed) throw it.e }
                }
            }
            val parts = mutableListOf<String>()
            AudioSource.fromFile(wav).use { source ->
                recognizer.startRecognition(speechRecognizerRequest { audioSource = source })
                    .takeWhile { it !is SpeechRecognizerResponse.CompletedResponse }
                    .collect {
                        when (it) {
                            is SpeechRecognizerResponse.FinalTextResponse -> parts += it.text.trim()
                            is SpeechRecognizerResponse.ErrorResponse -> throw it.e
                            else -> Unit
                        }
                    }
            }
            Transcript.Text(parts.filter { it.isNotEmpty() }.joinToString(" "))
        } catch (e: GenAiException) {
            Transcript.Failed("ML Kit ${e.errorCode}")
        } catch (e: IOException) {
            Transcript.Failed(e.javaClass.simpleName)
        } catch (e: IllegalArgumentException) {
            Transcript.Failed(e.javaClass.simpleName)
        } finally {
            recognizer.close()
        }
    }
}
