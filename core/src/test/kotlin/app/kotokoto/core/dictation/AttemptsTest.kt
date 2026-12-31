package app.kotokoto.core.dictation

import org.junit.Assert.assertEquals
import org.junit.Test

class AttemptsTest {

    @Test
    fun `US-18 Gemini indisponible est redemande deux fois`() {
        assertEquals(listOf(true, true, false), (1..3).map { Attempts.triesAgain(FailureReason.BUSY, it) })
    }

    @Test
    fun `US-18 les autres echecs ne sont jamais redemandes tout seuls`() {
        val retried = FailureReason.entries.filter { Attempts.triesAgain(it, 1) }
        assertEquals(listOf(FailureReason.BUSY), retried)
    }
}
