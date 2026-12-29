package app.kotokoto.trial

import app.kotokoto.core.dictation.DictationInput
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.GeminiMessages
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun interface GeminiClient {
    suspend fun format(key: String, input: DictationInput): GeminiAnswer
}

fun interface KeyChecker {
    /** `null` si Google accepte la clé, sinon ce qui a empêché de le savoir. */
    suspend fun check(key: String): FailureReason?
}

/** Demande à Google la fiche du modèle : la clé est vérifiée sans envoyer de dictée. */
class HttpKeyChecker(private val url: String = GeminiMessages.MODEL_URL) : KeyChecker {

    override suspend fun check(key: String): FailureReason? = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("x-goog-api-key", key)
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                GeminiMessages.readCheck(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            FailureReason.NO_NETWORK
        }
    }
}

/**
 * Un seul appel, sans bibliothèque.
 * Ni la clé ni la dictée ne sont écrits dans les journaux.
 */
class HttpGeminiClient(private val url: String = GeminiMessages.URL) : GeminiClient {

    override suspend fun format(key: String, input: DictationInput): GeminiAnswer = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 180_000
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.setRequestProperty("x-goog-api-key", key)
                val body = GeminiMessages.request(input).toByteArray()
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                GeminiMessages.read(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            GeminiAnswer.Failure(FailureReason.NO_NETWORK)
        }
    }
}
