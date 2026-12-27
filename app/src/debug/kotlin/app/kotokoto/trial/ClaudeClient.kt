package app.kotokoto.trial

import app.kotokoto.core.dictation.ClaudeAnswer
import app.kotokoto.core.dictation.ClaudeMessages
import app.kotokoto.core.dictation.ClaudeModel
import app.kotokoto.core.dictation.FailureReason
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun interface ClaudeClient {
    suspend fun format(key: String, model: ClaudeModel, text: String): ClaudeAnswer
}

/**
 * Un seul appel, sans bibliothèque : le SDK Java d'Anthropic pèse 58 Mo, trop pour un téléphone.
 * Ni la clé ni le texte ne sont écrits dans les journaux.
 */
class HttpClaudeClient(private val url: String = ClaudeMessages.URL) : ClaudeClient {

    override suspend fun format(key: String, model: ClaudeModel, text: String): ClaudeAnswer = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 180_000
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.setRequestProperty("anthropic-version", ClaudeMessages.VERSION)
                connection.setRequestProperty("x-api-key", key)
                connection.outputStream.use { it.write(ClaudeMessages.request(model, text).toByteArray()) }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                ClaudeMessages.read(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            ClaudeAnswer.Failure(FailureReason.NO_NETWORK)
        }
    }
}
