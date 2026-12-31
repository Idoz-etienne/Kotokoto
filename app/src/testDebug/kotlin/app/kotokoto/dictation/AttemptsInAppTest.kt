package app.kotokoto.dictation

import app.kotokoto.core.dictation.Attempt
import app.kotokoto.core.dictation.DraftRecipe
import app.kotokoto.core.dictation.FailureReason
import app.kotokoto.core.dictation.GeminiAnswer
import app.kotokoto.core.dictation.Voice
import java.net.ServerSocket
import java.time.Clock
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** US-18, sans écran : trois tentatives espacées de 2 minutes quand Gemini est indisponible. */
@RunWith(RobolectricTestRunner::class)
class AttemptsInAppTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.Default)
    private val clock = AtomicLong(1_000)
    private val asked = AtomicInteger()
    private val mic = FakeMic()
    @Volatile private var answer: GeminiAnswer = GeminiAnswer.Failure(FailureReason.BUSY)
    private val recipe = DraftRecipe("Crumble", servings = null, prepMinutes = null, cookMinutes = null, ingredients = emptyList(), steps = emptyList(), note = null)
    private lateinit var dictations: Dictations

    @Before
    fun dictate() {
        dictations = Dictations(
            DictationStore(folder.root, Clock.systemUTC()),
            mic,
            FakePlayer(),
            { Voice(it.readBytes(), "audio/test") },
            { _, _ ->
                asked.incrementAndGet()
                answer
            },
            { null },
            FakeVault().apply { key = "cle" },
            scope,
            clock::get,
        )
        dictations.listen()
        mic.hears(3)
    }

    @After
    fun stop() = scope.cancel()

    private fun waitsFor(attempt: Attempt?) = runBlocking { withTimeout(5_000) { dictations.attempt.first { it == attempt } } }

    @Test
    fun `US-18 trois tentatives, puis trois autres a la demande`() {
        repeat(2) { round ->
            if (round == 0) dictations.finish() else dictations.format()
            waitsFor(Attempt(2, clock.get() + 120_000))
            assertEquals(120, dictations.secondsLeft())
            clock.addAndGet(119_000)
            assertEquals(1, dictations.secondsLeft())
            Thread.sleep(700)
            assertEquals("Trop tôt", round * 3 + 1, asked.get())
            clock.addAndGet(1_000)
            waitsFor(Attempt(3, clock.get() + 120_000))
            // Un long passage en arrière-plan : la tentative en retard part au retour.
            clock.addAndGet(3_600_000)
            waitsFor(null)
            assertEquals(round * 3 + 3, asked.get())
            assertEquals(FailureReason.BUSY, dictations.current.value?.failure)
        }
    }

    @Test
    fun `US-18 la deuxieme tentative peut reussir`() {
        dictations.finish()
        waitsFor(Attempt(2, clock.get() + 120_000))
        answer = GeminiAnswer.Draft(recipe)
        clock.addAndGet(120_000)
        waitsFor(null)
        assertEquals(recipe, dictations.current.value?.recipe)
        assertNull(dictations.current.value?.failure)
        assertEquals(2, asked.get())
    }

    @Test
    fun `US-18 la limite du jour n est pas redemandee`() {
        answer = GeminiAnswer.Failure(FailureReason.DAILY_LIMIT)
        dictations.finish()
        waitsFor(null)
        assertEquals(1, asked.get())
    }

    @Test
    fun `US-18 supprimer la dictee arrete les tentatives`() {
        dictations.finish()
        waitsFor(Attempt(2, clock.get() + 120_000))
        dictations.delete()
        clock.addAndGet(120_000)
        Thread.sleep(700)
        assertNull(dictations.attempt.value)
        assertEquals(1, asked.get())
    }

    @Test
    fun `US-18 un Gemini qui ne repond pas n est pas pris pour un reseau absent`() = ServerSocket(0).use { silent ->
        val client = HttpGeminiClient("http://127.0.0.1:${silent.localPort}/", patience = 200)
        val answer = runBlocking { client.format("cle", Voice(ByteArray(10), "audio/test")) }
        assertEquals(GeminiAnswer.Failure(FailureReason.BUSY), answer)
    }
}
