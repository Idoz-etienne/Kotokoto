package app.kotokoto.dictation

import android.Manifest
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread

/** Son brut : 16 bits, un canal, 16 kHz. Assez pour une voix, sans peser trop lourd. */
object Pcm {
    const val RATE = 16_000
    const val BYTES_PER_SECOND = RATE * 2
    const val MAX_SECONDS = 600
    const val MAX_BYTES = MAX_SECONDS.toLong() * BYTES_PER_SECOND

    fun seconds(file: File): Int = (file.length() / BYTES_PER_SECOND).toInt()

    /** Copie le son brut dans un fichier WAV, qui a le même contenu précédé d'un en-tête. */
    fun toWav(pcm: File, wav: File) {
        val size = (pcm.length() - pcm.length() % 2).toInt()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray())
            putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(BYTES_PER_SECOND).putShort(2).putShort(16)
            put("data".toByteArray()).putInt(size)
        }
        DataOutputStream(wav.outputStream().buffered()).use { out ->
            out.write(header.array())
            pcm.inputStream().use { it.copyTo(out) }
        }
    }
}

interface Recorder {
    /**
     * Ajoute à la fin de [file] ce que le micro entend. [onStop] est appelé une seule fois,
     * quelle que soit la cause de l'arrêt. Renvoie `false` si le micro n'est pas disponible.
     */
    fun start(file: File, onStop: () -> Unit): Boolean

    fun stop()
}

/** Chaque morceau de son est écrit aussitôt : une coupure ne fait perdre qu'une fraction de seconde. */
class MicRecorder(context: Context) : Recorder {

    private val audio = context.getSystemService(AudioManager::class.java)

    @Volatile
    private var session: Session? = null

    // L'écran demande l'autorisation avant d'appeler start.
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    override fun start(file: File, onStop: () -> Unit): Boolean {
        stop()
        val minimum = AudioRecord.getMinBufferSize(Pcm.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minimum <= 0) return false
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                Pcm.RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minimum, Pcm.BYTES_PER_SECOND),
            )
        } catch (_: SecurityException) {
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }
        // Une sonnerie ou une autre app qui prend le son met la dictée en pause.
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { change -> if (change < 0) stop() }
            .build()
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            record.release()
            return false
        }
        record.startRecording()
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            record.release()
            audio.abandonAudioFocusRequest(focus)
            return false
        }
        session = Session(record, file) {
            audio.abandonAudioFocusRequest(focus)
            onStop()
        }.also { it.begin() }
        return true
    }

    override fun stop() {
        session?.end()
        session = null
    }

    private class Session(private val record: AudioRecord, private val file: File, private val onStop: () -> Unit) {

        @Volatile
        private var running = true
        private lateinit var worker: Thread

        fun begin() {
            worker = thread(name = "dictee") {
                val buffer = ByteArray(Pcm.BYTES_PER_SECOND / 10)
                try {
                    FileOutputStream(file, true).use { out ->
                        while (running && file.length() < Pcm.MAX_BYTES) {
                            val read = record.read(buffer, 0, buffer.size)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                        }
                        out.fd.sync()
                    }
                } catch (_: IOException) {
                    // Plus de place : ce qui est déjà écrit est gardé, et la dictée passe en pause.
                } finally {
                    record.stop()
                    record.release()
                    onStop()
                }
            }
        }

        fun end() {
            running = false
            if (Thread.currentThread() != worker) worker.join(1_000)
        }
    }
}
