package com.example.intercom.audio

import org.concentus.OpusApplication
import org.concentus.OpusDecoder
import org.concentus.OpusEncoder
import org.concentus.OpusSignal

const val SAMPLE_RATE = 16000
const val FRAME_SAMPLES = 320          // 20 ms @ 16 kHz
const val FRAME_BYTES = FRAME_SAMPLES * 2

class OpusEnc(kbps: Int = 20) {
    private val enc = OpusEncoder(SAMPLE_RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply {
        setBitrate(kbps * 1000)
        setSignalType(OpusSignal.OPUS_SIGNAL_VOICE)
        setComplexity(5)
    }
    fun encode(pcm: ShortArray, out: ByteArray): Int = enc.encode(pcm, 0, FRAME_SAMPLES, out, 0, out.size)
}

class OpusDec {
    private val dec = OpusDecoder(SAMPLE_RATE, 1)
    fun decode(data: ByteArray, out: ShortArray): Int = dec.decode(data, 0, data.size, out, 0, FRAME_SAMPLES, false)
    /** Packet loss concealment: decoder menebak frame hilang. */
    fun conceal(out: ShortArray): Int = dec.decode(null, 0, 0, out, 0, FRAME_SAMPLES, false)
}
