package app.kotokoto.trial

import app.kotokoto.core.dictation.DictationInput
import app.kotokoto.core.dictation.DraftIngredient
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.Route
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
    fun `US-06 l appel a Gemini porte la cle dans l en-tete seulement`() {
        var header: String? = null
        var body = ""
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/") { exchange ->
                header = exchange.requestHeaders.getFirst("x-goog-api-key")
                body = exchange.requestBody.readBytes().decodeToString()
                exchange.sendResponseHeaders(401, 2)
                exchange.responseBody.use { it.write("{}".toByteArray()) }
            }
            start()
        }
        val client = HttpGeminiClient("http://127.0.0.1:${server.address.port}/")
        val answer = runBlocking { client.format("ma-cle", DictationInput.Text("4 pommes")) }
        server.stop(0)
        assertEquals("ma-cle", header)
        assertTrue("4 pommes" in body && "ma-cle" !in body)
        assertEquals(GeminiAnswer.Failure(FailureReason.KEY_REFUSED), answer)
        // Serveur éteint : la personne lit « Pas de réseau ».
        val offline = runBlocking { client.format("ma-cle", DictationInput.Text("4 pommes")) }
        assertEquals(GeminiAnswer.Failure(FailureReason.NO_NETWORK), offline)
    }

    @Test
    fun `US-14 verifier la cle n envoie rien d autre`() {
        var asked = ""
        var header: String? = null
        var status = 200
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/") { exchange ->
                asked = "${exchange.requestMethod} ${exchange.requestURI}"
                header = exchange.requestHeaders.getFirst("x-goog-api-key")
                exchange.sendResponseHeaders(status, 2)
                exchange.responseBody.use { it.write("{}".toByteArray()) }
            }
            start()
        }
        val checker = HttpKeyChecker("http://127.0.0.1:${server.address.port}/modele")
        assertEquals(null, runBlocking { checker.check("ma-cle") })
        assertEquals("GET /modele", asked)
        assertEquals("ma-cle", header)
        status = 403
        assertEquals(FailureReason.KEY_REFUSED, runBlocking { checker.check("ma-cle") })
        server.stop(0)
        assertEquals(FailureReason.NO_NETWORK, runBlocking { checker.check("ma-cle") })
    }

    @Test
    fun `US-06 le bilan ramene chaque dictee sur 10`() {
        fun dictation(ingredients: Int, review: Review) = Dictation(
            "d$ingredients", Kind.PLAIN, 0, finished = true, text = "x",
            results = mapOf(
                Route.VOICE to RouteResult(
                    DraftRecipe(null, null, null, null, null, List(ingredients) { DraftIngredient("i$it", null, null) }, emptyList(), null),
                    review = review,
                ),
            ),
        )
        val all = listOf(
            dictation(4, Review(4, invented = false, lost = false, minutes = 1)),
            dictation(5, Review(4, invented = true, lost = false, minutes = 2)),
        )
        assertEquals(Summary(2, 9.0, 1, 0, 1.5), all.summary(Route.VOICE))
        assertEquals(null, all.summary(Route.TEXT))
        assertEquals(10, Kind.entries.sumOf { it.target })
    }
}
