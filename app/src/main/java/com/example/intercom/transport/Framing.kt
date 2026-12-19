package com.example.intercom.transport

/** RFCOMM = stream. Tiap paket: [len hi][len lo][payload]. Satu write() agar tidak terpecah. */
object Framing {
    fun frame(payload: ByteArray): ByteArray {
        require(payload.size <= 0xFFFF)
        val out = ByteArray(2 + payload.size)
        out[0] = (payload.size shr 8).toByte()
        out[1] = payload.size.toByte()
        System.arraycopy(payload, 0, out, 2, payload.size)
        return out
    }
    fun readLength(hi: Byte, lo: Byte): Int = ((hi.toInt() and 0xFF) shl 8) or (lo.toInt() and 0xFF)
}
