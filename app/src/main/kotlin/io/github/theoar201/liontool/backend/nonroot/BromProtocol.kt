// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import kotlinx.coroutines.delay

/** BROM/Preloader framing without any Android types, so it can be unit tested. [receive] returns one USB packet
 *  and throws if nothing arrives. Read-only: only the sync handshake and GET_HW_CODE are sent. */
class BromProtocol(private val write: (ByteArray) -> Unit, private val receive: () -> ByteArray) {
    private val pending = ArrayDeque<Byte>()

    private fun readByte(): Byte {
        if (pending.isEmpty()) receive().forEach { pending.addLast(it) }
        return pending.removeFirstOrNull() ?: error("Device stopped responding")
    }

    /** Four magic bytes, each answered by its bitwise complement. Restarts from the first byte on a bad or
     *  missing reply, because Preloader can send unrelated text (such as "READY") before it answers. */
    suspend fun handshake(attempts: Int = 10): Boolean {
        repeat(attempts) {
            pending.clear()
            val answered = runCatching {
                byteArrayOf(0xA0.toByte(), 0x0A, 0x50, 0x05).all { magic ->
                    write(byteArrayOf(magic))
                    readByte() == (magic.toInt() xor 0xFF).toByte()
                }
            }.getOrDefault(false)
            if (answered) return true
            delay(10)
        }
        return false
    }

    /** GET_HW_CODE (0xFD): the command is echoed, then 2 bytes of hardware code and 2 bytes of status, both
     *  big-endian. Null on a wrong echo, a short reply or a non-zero status. */
    fun hwCode(): Int? = runCatching {
        write(byteArrayOf(0xFD.toByte()))
        check(readByte() == 0xFD.toByte()) { "Unexpected echo for GET_HW_CODE" }
        fun word() = ((readByte().toInt() and 0xFF) shl 8) or (readByte().toInt() and 0xFF)
        val code = word()
        check(word() == 0) { "GET_HW_CODE returned an error status" }
        code
    }.getOrNull()
}
