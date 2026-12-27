package app.kotokoto.trial

import app.kotokoto.core.dictation.ClaudeAnswer
import app.kotokoto.core.dictation.ClaudeModel
import app.kotokoto.core.dictation.DraftIngredient
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TrialPartsTest {

    @get:Rule
    val files = TemporaryFolder()

    @Test
    fun `US-06 le fichier WAV contient tout le son`() {
        val sound = ByteArray(3_200) { it.toByte() }
        val pcm = files.newFile().apply { writeBytes(sound) }
        val wav = files.newFile()
        Pcm.toWav(pcm, wav)
        val bytes = wav.readBytes()
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", bytes.decodeToString(0, 4))
        assertEquals(16_000, header.getInt(24))
        assertEquals(sound.size, header.getInt(40))
        assertArrayEquals(sound, bytes.copyOfRange(44, bytes.size))
    }

    @Test
    fun `US-06 l appel a Claude porte la cle dans l en-tete seulement`() {
        var header: String? = null
        var body = ""
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/") { exchange ->
                header = exchange.requestHeaders.getFirst("x-api-key")
                body = exchange.requestBody.readBytes().decodeToString()
                exchange.sendResponseHeaders(401, 2)
                exchange.responseBody.use { it.write("{}".toByteArray()) }
            }
            start()
        }
        val client = HttpClaudeClient("http://127.0.0.1:${server.address.port}/")
        val answer = runBlocking { client.format("ma-cle", ClaudeModel.HAIKU, "4 pommes") }
        server.stop(0)
        assertEquals("ma-cle", header)
        assertTrue("4 pommes" in body && "ma-cle" !in body)
        assertEquals(ClaudeAnswer.Failure(FailureReason.KEY_REFUSED), answer)
        // Serveur éteint : la personne lit « Pas de réseau ».
        val offline = runBlocking { client.format("ma-cle", ClaudeModel.HAIKU, "4 pommes") }
        assertEquals(ClaudeAnswer.Failure(FailureReason.NO_NETWORK), offline)
    }

    @Test
    fun `US-06 le bilan ramene chaque dictee sur 10`() {
        fun dictation(ingredients: Int, review: Review) = Dictation(
            "d$ingredients", Kind.PLAIN, 0, finished = true, text = "x",
            results = mapOf(
                ClaudeModel.OPUS to ModelResult(
                    DraftRecipe(null, null, null, null, null, List(ingredients) { DraftIngredient("i$it", null, null) }, emptyList(), null),
                    review = review,
                ),
            ),
        )
        val all = listOf(
            dictation(4, Review(4, invented = false, lost = false, minutes = 1)),
            dictation(5, Review(4, invented = true, lost = false, minutes = 2)),
        )
        assertEquals(Summary(2, 9.0, 1, 0, 1.5), all.summary(ClaudeModel.OPUS))
        assertEquals(null, all.summary(ClaudeModel.HAIKU))
        assertEquals(10, Kind.entries.sumOf { it.target })
    }
}
