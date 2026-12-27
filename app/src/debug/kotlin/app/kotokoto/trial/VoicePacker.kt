package app.kotokoto.trial

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import app.kotokoto.core.dictation.DictationInput
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Prépare le son pour Gemini, qui accepte 20 Mo par demande : dix minutes de son brut dépassent
 * cette limite une fois encodées. Compressées en M4A, elles pèsent environ 4 Mo.
 */
class VoicePacker(private val folder: File) {

    /** Le format compressé d'abord, ou le WAV si le téléphone n'arrive pas à compresser. */
    fun pack(pcm: File): DictationInput.Voice {
        val file = File.createTempFile("voix", null, folder)
        return try {
            compress(pcm, file)
            DictationInput.Voice(file.readBytes(), "audio/m4a")
        } catch (_: IOException) {
            wav(pcm, file)
        } catch (_: IllegalStateException) {
            wav(pcm, file)
        } catch (_: IllegalArgumentException) {
            wav(pcm, file)
        } finally {
            file.delete()
        }
    }

    private fun wav(pcm: File, file: File): DictationInput.Voice {
        Pcm.toWav(pcm, file)
        return DictationInput.Voice(file.readBytes(), "audio/wav")
    }

    private fun compress(pcm: File, target: File) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Pcm.RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val muxer = MediaMuxer(target.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                pcm.inputStream().buffered().use { encode(it, codec, muxer) }
                muxer.stop()
            } finally {
                muxer.release()
            }
        } finally {
            codec.release()
        }
    }

    private fun encode(sound: InputStream, codec: MediaCodec, muxer: MediaMuxer) {
        val info = MediaCodec.BufferInfo()
        val deadline = System.nanoTime() + MAX_NANOS
        var sent = 0L
        var allSent = false
        var track = -1
        while (true) {
            check(System.nanoTime() < deadline) { "Compression trop longue" }
            if (!allSent) {
                val index = codec.dequeueInputBuffer(WAIT_MICROS)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index)!!
                    // Un nombre pair d'octets : chaque échantillon en occupe deux.
                    val chunk = sound.readUpTo(buffer.remaining() / 2 * 2)
                    buffer.put(chunk)
                    allSent = chunk.isEmpty()
                    codec.queueInputBuffer(
                        index,
                        0,
                        chunk.size,
                        sent * 1_000_000 / Pcm.BYTES_PER_SECOND,
                        if (allSent) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0,
                    )
                    sent += chunk.size
                }
            }
            val index = codec.dequeueOutputBuffer(info, WAIT_MICROS)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.outputFormat)
                muxer.start()
            } else if (index >= 0) {
                val isSetup = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !isSetup) {
                    check(track >= 0) { "Son compressé avant son format" }
                    muxer.writeSampleData(track, codec.getOutputBuffer(index)!!, info)
                }
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
    }

    private fun InputStream.readUpTo(size: Int): ByteArray {
        val bytes = ByteArray(size)
        var filled = 0
        while (filled < size) {
            val read = read(bytes, filled, size - filled)
            if (read < 0) break
            filled += read
        }
        return bytes.copyOf(filled - filled % 2)
    }

    private companion object {
        const val BIT_RATE = 48_000
        const val WAIT_MICROS = 10_000L
        const val MAX_NANOS = 60_000_000_000L
    }
}
