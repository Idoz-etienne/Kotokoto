package app.kotokoto.dictation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.concurrent.thread

interface Player {
    /**
     * Fait entendre [file] à partir de l'octet [from]. [onStop] est appelé une seule fois avec l'octet atteint, à la fin,
     * à l'arrêt demandé ou quand une autre app prend le son. Renvoie `false` si le son n'est pas disponible.
     */
    fun play(file: File, from: Long, onStop: (Long) -> Unit): Boolean

    /** L'octet entendu en ce moment. */
    fun position(): Long

    fun stop()
}

class SpeakerPlayer(context: Context) : Player {

    private val audio = context.getSystemService(AudioManager::class.java)

    @Volatile
    private var session: Session? = null

    override fun play(file: File, from: Long, onStop: (Long) -> Unit): Boolean {
        stop()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change -> if (change < 0) stop() }
            .build()
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(Pcm.RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(Pcm.BYTES_PER_SECOND)
                .build()
        } catch (_: UnsupportedOperationException) {
            return false
        }
        if (track.state != AudioTrack.STATE_INITIALIZED || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            track.release()
            return false
        }
        session = Session(track, file, from) {
            audio.abandonAudioFocusRequest(focus)
            onStop(it)
        }.also { it.begin() }
        return true
    }

    override fun position(): Long = session?.position ?: 0

    override fun stop() {
        session?.end()
        session = null
    }

    private class Session(private val track: AudioTrack, private val file: File, private val from: Long, private val onStop: (Long) -> Unit) {

        @Volatile
        private var running = true

        @Volatile
        var position = from
            private set
        private lateinit var worker: Thread

        fun begin() {
            worker = thread(name = "reecoute") {
                try {
                    RandomAccessFile(file, "r").use { sound ->
                        sound.seek(from)
                        track.play()
                        feed(sound)
                    }
                } catch (_: IOException) {
                    // La dictée vient d'être supprimée : le silence suffit.
                } finally {
                    track.release()
                    onStop(position)
                }
            }
        }

        /** Le téléphone reçoit de petits morceaux : la pause est immédiate, et la position reste juste. */
        private fun feed(sound: RandomAccessFile) {
            val buffer = ByteArray(Pcm.BYTES_PER_SECOND / 10)
            var pending = 0
            var at = 0
            var ended = false
            var still = 0
            while (running) {
                if (at == pending && !ended) {
                    // Chaque échantillon occupe deux octets.
                    pending = sound.read(buffer).coerceAtLeast(0) / 2 * 2
                    at = 0
                    if (pending == 0) {
                        ended = true
                        track.stop()
                    }
                }
                val written = if (ended) 0 else track.write(buffer, at, pending - at, AudioTrack.WRITE_NON_BLOCKING)
                if (written < 0) return
                at += written
                val heard = from + (track.playbackHeadPosition.toLong() and 0xFFFFFFFFL) * 2
                still = if (heard > position) 0 else still + 1
                position = maxOf(position, heard)
                if (ended && (position >= sound.filePointer / 2 * 2 || still > MAX_STILL)) {
                    // Entendu jusqu'au bout, même si le téléphone ne compte pas les derniers échantillons.
                    position = file.length()
                    return
                }
                if (written == 0) Thread.sleep(STEP_MS)
            }
        }

        fun end() {
            running = false
            if (Thread.currentThread() != worker) worker.join(1_000)
        }
    }

    private companion object {
        const val STEP_MS = 20L
        const val MAX_STILL = 50
    }
}
