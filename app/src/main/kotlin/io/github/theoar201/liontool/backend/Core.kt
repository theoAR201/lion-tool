// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

data class Result(val code: Int, val out: String, val err: String) {
    val ok get() = code == 0
    val text get() = listOf(out, err).filter { it.isNotBlank() }.joinToString("\n").trim()
}

fun quote(arg: String) = "'" + arg.replace("'", "'\\''") + "'"

/** Runs one script. toybox `timeout` inside the script stops the child even if the su client dies. */
class Executor(private val shell: List<String> = listOf("su", "-c")) {
    suspend fun run(script: String, seconds: Long): Result = coroutineScope {
        val p = try {
            ProcessBuilder(shell + script).start()
        } catch (e: java.io.IOException) {
            return@coroutineScope Result(127, "", "Cannot start root shell: ${e.message}")
        }
        fun read(s: java.io.InputStream) = async(Dispatchers.IO) {
            runCatching {
                val buf = StringBuilder()
                s.bufferedReader().forEachLine { if (buf.length < 200_000) buf.appendLine(it) }
                buf.toString()
            }.getOrDefault("")
        }
        val out = read(p.inputStream)
        val err = read(p.errorStream)
        try {
            val done = runInterruptible(Dispatchers.IO) { p.waitFor(seconds + 5, TimeUnit.SECONDS) }
            if (!done) p.destroyForcibly()
            Result(if (done) p.exitValue() else 124, out.await(), err.await())
        } finally {
            if (p.isAlive) p.destroyForcibly()
        }
    }
}

fun sha256(f: File): String = f.inputStream().use { input ->
    val md = MessageDigest.getInstance("SHA-256")
    val b = ByteArray(65536)
    while (true) { val n = input.read(b); if (n < 0) break; md.update(b, 0, n) }
    md.digest().joinToString("") { "%02x".format(it) }
}

/** Null when the file is the expected AArch64 ELF, otherwise the reason it is not. */
fun verifyBinary(f: File, expected: String): String? {
    if (!f.isFile) return "${f.name} is missing"
    val head = f.inputStream().use { s -> ByteArray(20).also { s.read(it) } }
    if (head[0] != 0x7f.toByte() || String(head, 1, 3) != "ELF" || head[18] != 0xB7.toByte())
        return "${f.name} is not an ARM64 executable"
    return if (sha256(f) == expected) null else "${f.name} failed its checksum"
}
