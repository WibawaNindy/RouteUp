package com.example.intercom.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Baca file lagu (mp3, aac, m4a, ogg, flac, wav) dengan MediaCodec bawaan Android,
 * lalu ubah ke PCM 48 kHz stereo 16-bit per frame 20 ms. Tanpa library tambahan.
 */
class MusicDecoder(ctx: Context, uri: Uri) {
    private val extractor = MediaExtractor()
    private val codec: MediaCodec
    private val info = MediaCodec.BufferInfo()
    private var inputDone = false
    private var outputDone = false

    private var srcRate: Int
    private var srcCh: Int
    private var srcFloat = false
    private var step: Double
    private var t = 0.0                  // posisi interpolasi linear antar sampel sumber
    private var pL = 0f
    private var pR = 0f

    // Ring buffer sampel stereo hasil konversi (L,R,L,R,...).
    private val ring = ShortArray(1 shl 16)
    private val mask = ring.size - 1
    private var head = 0
    private var size = 0

    val durationMs: Long
    var framesOut = 0L
        private set
    val positionMs: Long get() = framesOut * 1000 / MUSIC_RATE

    init {
        extractor.setDataSource(ctx, uri, null)
        var fmt: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                extractor.selectTrack(i); fmt = f; break
            }
        }
        requireNotNull(fmt) { "Tidak ada jalur audio" }
        durationMs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) / 1000 else 0L
        srcRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        srcCh = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        step = srcRate.toDouble() / MUSIC_RATE
        codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(fmt, null, null, 0)
        codec.start()
    }

    /** Isi [out] dengan 960 frame stereo (1920 short). false jika lagu sudah habis. */
    fun read(out: ShortArray): Boolean {
        val need = MUSIC_FRAME * 2
        while (size < need && !outputDone) pump()
        if (size == 0) return false
        val n = minOf(size, need)
        for (i in 0 until n) out[i] = ring[(head + i) and mask]
        head = (head + n) and mask
        size -= n
        for (i in n until need) out[i] = 0
        framesOut += MUSIC_FRAME
        return true
    }

    private fun pump() {
        if (!inputDone) {
            val ix = codec.dequeueInputBuffer(0)
            if (ix >= 0) {
                val buf = codec.getInputBuffer(ix)!!
                val n = extractor.readSampleData(buf, 0)
                if (n < 0) {
                    codec.queueInputBuffer(ix, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    inputDone = true
                } else {
                    codec.queueInputBuffer(ix, 0, n, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
        }
        val ox = codec.dequeueOutputBuffer(info, 10_000)
        when {
            ox == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                val f = codec.outputFormat
                srcRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                srcCh = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                srcFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                step = srcRate.toDouble() / MUSIC_RATE
            }
            ox >= 0 -> {
                if (info.size > 0) {
                    val ob = codec.getOutputBuffer(ox)!!
                    ob.position(info.offset)
                    ob.limit(info.offset + info.size)
                    ob.order(ByteOrder.nativeOrder())
                    convert(ob)
                }
                codec.releaseOutputBuffer(ox, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
            }
        }
    }

    private fun convert(ob: ByteBuffer) {
        if (srcFloat) {
            val fb = ob.asFloatBuffer()
            val frames = fb.remaining() / srcCh
            repeat(frames) {
                val l = fb.get()
                val r = if (srcCh > 1) fb.get() else l
                for (k in 2 until srcCh) fb.get()      // kanal ke-3 dst dibuang
                push(l, r)
            }
        } else {
            val sb = ob.asShortBuffer()
            val frames = sb.remaining() / srcCh
            repeat(frames) {
                val l = sb.get() / 32768f
                val r = if (srcCh > 1) sb.get() / 32768f else l
                for (k in 2 until srcCh) sb.get()
                push(l, r)
            }
        }
    }

    /** Resample linear sederhana (mis. 44.1 kHz -> 48 kHz). Cukup untuk MVP. */
    private fun push(cL: Float, cR: Float) {
        while (t < 1.0) {
            val a = t.toFloat()
            put(pL + (cL - pL) * a, pR + (cR - pR) * a)
            t += step
        }
        t -= 1.0
        pL = cL; pR = cR
    }

    private fun put(l: Float, r: Float) {
        if (size + 2 > ring.size) return        // pengaman; tidak mungkin terjadi pada pemakaian normal
        ring[(head + size) and mask] = s16(l); size++
        ring[(head + size) and mask] = s16(r); size++
    }

    private fun s16(x: Float): Short = (x * 32767f).coerceIn(-32768f, 32767f).toInt().toShort()

    fun close() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { extractor.release() }
    }
}
