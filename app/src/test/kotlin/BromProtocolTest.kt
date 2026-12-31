import io.github.theoar201.liontool.backend.nonroot.BromProtocol
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BromProtocolTest {
    private fun protocol(vararg packets: IntArray): BromProtocol {
        val queue = ArrayDeque(packets.map { p -> ByteArray(p.size) { p[it].toByte() } })
        return BromProtocol({}, { queue.removeFirstOrNull() ?: error("timeout") })
    }
    private val echoes = arrayOf(intArrayOf(0x5F), intArrayOf(0xF5), intArrayOf(0xAF), intArrayOf(0xFA))

    @Test fun handshake() = assertTrue(runBlocking { protocol(*echoes).handshake() })

    @Test fun handshakeSkipsReady() =
        assertTrue(runBlocking { protocol("READY".map { it.code }.toIntArray(), *echoes).handshake() })

    @Test fun handshakeSilentDevice() = assertFalse(runBlocking { protocol().handshake(2) })

    @Test fun hwCodeInOnePacket() = assertEquals(0x0766, protocol(intArrayOf(0xFD, 0x07, 0x66, 0, 0)).hwCode())

    @Test fun hwCodeSplitPackets() =
        assertEquals(0x0766, protocol(intArrayOf(0xFD), intArrayOf(0x07, 0x66), intArrayOf(0, 0)).hwCode())

    @Test fun hwCodeBadStatus() = assertNull(protocol(intArrayOf(0xFD, 0x07, 0x66, 0, 1)).hwCode())
}
