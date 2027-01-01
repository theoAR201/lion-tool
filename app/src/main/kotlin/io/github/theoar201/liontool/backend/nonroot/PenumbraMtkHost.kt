// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer

/**
 * Android USB Host implementation of Penumbra's port and file callbacks.
 *
 * Bulk transfers go through [UsbDeviceConnection] on the endpoints already claimed for
 * the MediaTek download interface. Files for scatter flashing are resolved through
 * [source]; readback files written by the DA go to [readbackDir].
 */
class PenumbraMtkHost(
    private val connection: UsbDeviceConnection,
    private val input: UsbEndpoint,
    private val output: UsbEndpoint,
    initialConnectionType: Int,
) : PenumbraHost() {

    @Volatile var connectionType: Int = initialConnectionType
    @Volatile private var timeoutMs: Int = 1_000
    @Volatile var cancelled: Boolean = false
    @Volatile var progressCurrent: Long = 0L
    @Volatile var progressTotal: Long = 0L

    var source: MtkFileSource? = null
    var readbackDir: File? = null

    private val lock = Any()
    private var nextHandle = 1L
    private val reads = HashMap<Long, Pair<InputStream, Long>>()
    private val writes = HashMap<Long, OutputStream>()

    fun cancel() { cancelled = true }

    fun resetCancel() { cancelled = false }

    private fun timeout(): Int = timeoutMs.coerceIn(1, Int.MAX_VALUE)

    override fun open(): Int = if (cancelled) -1 else 0

    /** The owner closes the connection; the session layer only drops the session. */
    override fun close(): Int = 0

    override fun flush(): Int = 0


    override fun setTimeout(ms: Long): Int {
        timeoutMs = ms.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        return 0
    }

    override fun getTimeout(): Long = timeoutMs.toLong()

    override fun getConnectionType(): Int = connectionType

    override fun setConnectionType(type: Int): Int {
        connectionType = type
        return 0
    }

    override fun getBaudrate(): Int = 115200

    override fun getPortName(): String = "mtk-usb"

    override fun reenumerate(vid: Int, pid: Int): Int = 0

    override fun readExact(buf: ByteBuffer, len: Int): Int {
        if (len <= 0) return 0
        val chunk = ByteArray(minOf(len, USB_CHUNK))
        var total = 0
        while (total < len) {
            if (cancelled) return -1
            val want = minOf(chunk.size, len - total)
            val n = connection.bulkTransfer(input, chunk, 0, want, timeout())
            if (n <= 0) return -1
            buf.put(chunk, 0, n)
            total += n
        }
        return total
    }

    override fun writeAll(buf: ByteBuffer, len: Int): Int {
        if (len <= 0) return 0
        val chunk = ByteArray(minOf(len, USB_CHUNK))
        var total = 0
        while (total < len) {
            if (cancelled) return -1
            val size = minOf(chunk.size, len - total)
            buf.get(chunk, 0, size)
            var off = 0
            while (off < size) {
                if (cancelled) return -1
                val n = connection.bulkTransfer(output, chunk, off, size - off, timeout())
                if (n <= 0) return -1
                off += n
            }
            total += size
        }
        return 0
    }

    override fun ctrlOut(type: Int, request: Int, value: Int, index: Int, data: ByteBuffer?, len: Int): Int {
        val arr = if (data != null && len > 0) ByteArray(len).also { data.get(it, 0, len) } else ByteArray(0)
        return if (connection.controlTransfer(type, request, value, index, arr, arr.size, timeout()) >= 0) 0 else -1
    }

    override fun ctrlIn(type: Int, request: Int, value: Int, index: Int, buf: ByteBuffer, len: Int): Int {
        if (len <= 0) return 0
        val arr = ByteArray(len)
        val n = connection.controlTransfer(type, request, value, index, arr, arr.size, timeout())
        if (n < 0) return -1
        buf.put(arr, 0, n)
        return n
    }

    override fun progress(current: Long, total: Long) {
        progressCurrent = current
        progressTotal = total
    }

    // ---- file callbacks ----

    fun openInput(file: File): Long = addRead(file.inputStream(), file.length())

    fun openOutput(file: File): Long {
        file.absoluteFile.parentFile?.mkdirs()
        return addWrite(file.outputStream())
    }

    private fun addRead(stream: InputStream, size: Long): Long = synchronized(lock) {
        val handle = nextHandle++
        reads[handle] = stream to size
        handle
    }

    private fun addWrite(stream: OutputStream): Long = synchronized(lock) {
        val handle = nextHandle++
        writes[handle] = stream
        handle
    }

    override fun openRead(name: String): Long {
        val s = source?.openRead(name)
        if (s != null) {
            val size = source?.sizeOf(name) ?: -1L
            if (size >= 0) return addRead(s, size)
            runCatching { s.close() }
            return -1L
        }
        // Readback files written earlier in the same flash are looked up here too.
        val dir = readbackDir ?: return -1L
        val file = safeChild(dir, name) ?: return -1L
        return if (file.isFile) addRead(file.inputStream(), file.length()) else -1L
    }

    override fun fileSize(handle: Long): Long = synchronized(lock) { reads[handle]?.second ?: -1L }

    override fun readChunk(handle: Long, buf: ByteBuffer, len: Int): Int {
        if (len <= 0) return 0
        val stream = synchronized(lock) { reads[handle]?.first } ?: return -1
        val arr = ByteArray(len)
        val n = try { stream.read(arr) } catch (e: Exception) { return -1 }
        return when {
            n < 0 -> 0
            n == 0 -> 0
            else -> { buf.put(arr, 0, n); n }
        }
    }

    override fun closeRead(handle: Long): Int {
        val entry = synchronized(lock) { reads.remove(handle) }
        runCatching { entry?.first?.close() }
        return 0
    }

    override fun openWrite(name: String): Long {
        val dir = readbackDir ?: return -1L
        val file = safeChild(dir, name) ?: return -1L
        file.absoluteFile.parentFile?.mkdirs()
        return runCatching { addWrite(file.outputStream()) }.getOrDefault(-1L)
    }

    override fun writeChunk(handle: Long, buf: ByteBuffer, len: Int): Int {
        if (len <= 0) return 0
        val stream = synchronized(lock) { writes[handle] } ?: return -1
        val arr = ByteArray(len)
        buf.get(arr, 0, len)
        return try {
            stream.write(arr)
            len
        } catch (e: Exception) {
            -1
        }
    }

    override fun closeWrite(handle: Long): Int {
        val stream = synchronized(lock) { writes.remove(handle) }
        runCatching { stream?.close() }
        return 0
    }

    fun closeFiles() {
        val readList: List<InputStream>
        val writeList: List<OutputStream>
        synchronized(lock) {
            readList = reads.values.map { it.first }
            reads.clear()
            writeList = writes.values.toList()
            writes.clear()
        }
        readList.forEach { runCatching { it.close() } }
        writeList.forEach { runCatching { it.close() } }
    }

    private fun safeChild(base: File, name: String): File? {
        if (name.isBlank()) return null
        if (name.startsWith("/") || name.contains("..")) return null
        return runCatching { File(base, name) }.getOrNull()
    }

    private companion object {
        const val USB_CHUNK = 16 * 1024
    }
}

/** A live Penumbra session for one USB device: the USB connection, its interface and the host callbacks. */
class PenumbraSession(
    val deviceId: String,
    val connection: UsbDeviceConnection,
    private val iface: UsbInterface,
    val host: PenumbraMtkHost,
) {
    fun close() {
        runCatching { PenumbraNative.closeSession() }
        runCatching { PenumbraNative.reset() }
        host.closeFiles()
        runCatching { connection.releaseInterface(iface) }
        runCatching { connection.close() }
    }
}
