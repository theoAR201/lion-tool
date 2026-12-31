import io.github.rhythmcache.fastboot.FastbootTransport
import io.github.theoar201.liontool.backend.nonroot.fastbootOp
import io.github.theoar201.liontool.backend.nonroot.abortOnCancel
import io.github.theoar201.liontool.backend.fastbootArgs
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class FastbootOpsTest {
    private class Fake(vararg replies: String) : FastbootTransport {
        val sent = mutableListOf<String>()
        private val queue = ArrayDeque(replies.toList())
        override fun write(buffer: ByteArray, offset: Int, length: Int) { sent += String(buffer, offset, length) }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val b = queue.removeFirst().toByteArray(); b.copyInto(buffer, offset); return b.size
        }
        override fun close() {}
    }
    @Test fun cancelUnblocksIo() = runBlocking {
        val gate = java.util.concurrent.CountDownLatch(1)
        val job = launch(Dispatchers.Default) { abortOnCancel({ gate.countDown() }) { gate.await() } }
        delay(200); withTimeout(5000) { job.cancelAndJoin() }
    }
    @Test fun infoThenOkay() = runBlocking {
        val t = Fake("INFOerasing", "OKAY"); val log = mutableListOf<String>()
        fastbootOp(t, listOf("erase", "cache")) { log += it }
        assertEquals(listOf("erase:cache"), t.sent); assertEquals(listOf("erasing"), log)
    }
    @Test fun failIsNotRetried() {
        val t = Fake("FAILlocked")
        assertThrows(Exception::class.java) { runBlocking { fastbootOp(t, listOf("erase", "boot")) {} } }
        assertEquals(1, t.sent.size)
    }
    @Test fun consoleUsesWireForm() = runBlocking {
        val t = Fake("OKAYraven")
        fastbootOp(t, fastbootArgs("Send command") { "fastboot getvar product" }) {}
        assertEquals(listOf("getvar:product"), t.sent)
    }
    @Test fun slotIsValidated() {
        assertEquals(listOf("set_active", "b"), fastbootArgs("Set active slot") { "B" })
        assertThrows(IllegalArgumentException::class.java) { fastbootArgs("Set active slot") { "c" } }
    }
}
