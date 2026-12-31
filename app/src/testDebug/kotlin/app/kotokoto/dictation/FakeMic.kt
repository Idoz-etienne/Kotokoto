package app.kotokoto.dictation

import java.io.File

/** Un micro qui n'entend que ce que le test lui donne. */
class FakeMic(var available: Boolean = true) : Recorder {
    private var file: File? = null
    private var onStop: () -> Unit = {}
    val running get() = file != null

    override fun start(file: File, onStop: () -> Unit): Boolean {
        if (!available) return false
        this.file = file
        this.onStop = onStop
        return true
    }

    fun hears(seconds: Int) = file!!.appendBytes(ByteArray(seconds * Pcm.BYTES_PER_SECOND))

    override fun stop() {
        if (file == null) return
        file = null
        onStop()
    }
}
