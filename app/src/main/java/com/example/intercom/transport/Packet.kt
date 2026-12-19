package com.example.intercom.transport

import java.nio.ByteBuffer

/**
 * Isi payload: [type 1B] lalu data.
 * AUDIO/MUSIC: [seq 2B][opus...]. PING/PONG: [nanoTime 8B]. CONTROL: [cmd 1B][...].
 */
object Packet {
    const val AUDIO: Byte = 0
    const val PING: Byte = 1
    const val PONG: Byte = 2
    const val MUSIC: Byte = 3
    const val CONTROL: Byte = 4

    private fun frame(type: Byte, seq: Int, opus: ByteArray, len: Int): ByteArray =
        ByteBuffer.allocate(3 + len).put(type).putShort(seq.toShort()).put(opus, 0, len).array()

    fun audio(seq: Int, opus: ByteArray, len: Int) = frame(AUDIO, seq, opus, len)
    fun music(seq: Int, opus: ByteArray, len: Int) = frame(MUSIC, seq, opus, len)

    fun ping(ts: Long): ByteArray = ByteBuffer.allocate(9).put(PING).putLong(ts).array()
    fun pong(ts: Long): ByteArray = ByteBuffer.allocate(9).put(PONG).putLong(ts).array()

    fun seqOf(p: ByteArray): Int = ((p[1].toInt() and 0xFF) shl 8) or (p[2].toInt() and 0xFF)
    fun opusOf(p: ByteArray): ByteArray = p.copyOfRange(3, p.size)
    fun tsOf(p: ByteArray): Long = ByteBuffer.wrap(p, 1, 8).long
}
