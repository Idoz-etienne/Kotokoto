package app.kotokoto.core.dictation

/** Les tentatives faites quand Gemini est indisponible : trois à la suite, puis la personne décide. */
object Attempts {
    const val MAX = 3
    const val WAIT_MS = 120_000L

    /** Attendre ne change rien à une clé refusée, à la limite du jour ou à un téléphone hors ligne. */
    fun triesAgain(reason: FailureReason, attempt: Int): Boolean = reason == FailureReason.BUSY && attempt < MAX
}

/** La demande en cours. [nextAt] est l'heure de cette tentative quand elle attend son tour. */
data class Attempt(val number: Int, val nextAt: Long? = null)
