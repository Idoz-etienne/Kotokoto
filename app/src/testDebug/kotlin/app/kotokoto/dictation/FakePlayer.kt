package app.kotokoto.dictation

import java.io.File

/** Un haut-parleur qui n'avance que quand le test le dit. */
class FakePlayer : Player {
    private var at = 0L
    private var onStop: ((Long) -> Unit)? = null
    val running get() = onStop != null

    override fun play(file: File, from: Long, onStop: (Long) -> Unit): Boolean {
        at = from
        this.onStop = onStop
        return true
    }

    fun plays(seconds: Int) {
        at += seconds * Pcm.BYTES_PER_SECOND.toLong()
    }

    override fun position() = at

    override fun stop() {
        onStop?.also { onStop = null }?.invoke(at)
    }
}
