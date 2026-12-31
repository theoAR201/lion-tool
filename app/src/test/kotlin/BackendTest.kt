import io.github.theoar201.liontool.backend.*
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class BackendTest {
    private val sh = Executor(listOf("sh", "-c"))
    @Test fun devices() = assertEquals(listOf(Device("abc", "device"), Device("x1", "unauthorized")),
        parseDevices("List of devices attached\nabc\tdevice\nx1\tunauthorized\n"))
    @Test fun vars() = assertEquals("a", parseVars("(bootloader) current-slot: a\nFinished. Total time: 1s")["current-slot"])
    @Test fun badPartition() { assertThrows(IllegalArgumentException::class.java) {
        fastbootArgs("Erase partition") { "boot; reboot" } } }
    @Test fun quoting() = runBlocking { assertEquals("a'; id #", sh.run("printf %s " + quote("a'; id #"), 5).out.trim()) }
    @Test fun exitAndStderr() = runBlocking { val r = sh.run("echo no >&2; exit 3", 5)
        assertEquals(3, r.code); assertEquals("no", r.err.trim()) }
    @Test fun timeout() = runBlocking { assertEquals(124, sh.run("exec sleep 30", 1).code) }
    @Test fun cancel() = runBlocking { val j = launch { sh.run("exec sleep 30", 30) }; delay(300)
        withTimeout(5000) { j.cancelAndJoin() } }
    @Test fun rejectsNonElf() { val f = File.createTempFile("bin", "").apply { writeText("#!/bin/sh\n" + "x".repeat(20)) }
        assertNotNull(verifyBinary(f, sha256(f))) }
}
