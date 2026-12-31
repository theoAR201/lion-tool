// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.Closeable
import kotlinx.coroutines.delay

/**
 * Raw USB transport for MediaTek BROM and Preloader mode, and for a Download Agent once one is running.
 *
 * This talks to the device the same way [UsbBackend] already talks ADB and Fastboot: through Android's own USB
 * Host API ([UsbDeviceConnection.bulkTransfer] on an interface claimed with [UsbDeviceConnection.claimInterface]).
 * No root, no native code, no libusb, no JNI. MediaTek's BROM/Preloader/DA endpoint exposes a single vendor-specific
 * bulk interface (class 0xFF), which is exactly the shape Android's non-root USB host API is built for.
 *
 * What this class implements is the publicly documented MediaTek BROM handshake and command framing used by every
 * MediaTek flashing tool (SP Flash Tool, mtkclient, Penumbra) to talk to an already-reachable BROM, Preloader or DA:
 * synchronising with the boot ROM, reading its hardware code, and sending/receiving plain command-and-response
 * frames. It deliberately does NOT implement any BROM or DA authentication-bypass exploit (no Kamakiri, Carbonara,
 * Heapbait, or anything that corrupts device memory or forges a signature). On a device with Secure Boot / DAA
 * enabled, this transport can reach BROM and read its hardware code, but cannot get past an unauthorized Download
 * Agent handoff; see BACKENDS.md.
 */
class MtkTransport(private val connection: UsbDeviceConnection, private val iface: UsbInterface,
    private val input: UsbEndpoint, private val output: UsbEndpoint, private val timeoutMs: Int = 10_000) : Closeable {

    /** Vendor-specific class 0xFF, one bulk IN and one bulk OUT endpoint: how BROM, Preloader and every MediaTek
     *  DA present themselves over USB. There is no interface subclass/protocol worth matching on beyond that.
     *  Endpoint discovery reuses [io.github.rhythmcache.dioxamine.core.UsbPacketTransport.findAdbEndpoints], the
     *  same generic two-bulk-endpoint finder [UsbBackend] already uses for Fastboot; its name is ADB-specific but
     *  the logic (first bulk IN, first bulk OUT) is not. */
    companion object {
        fun findMtkInterface(device: UsbDevice): UsbInterface? =
            (0 until device.interfaceCount).map { device.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC }
    }

    fun write(data: ByteArray) {
        val n = connection.bulkTransfer(output, data, data.size, timeoutMs)
        check(n == data.size) { "USB write failed (sent $n of ${data.size} bytes)" }
    }

    fun read(length: Int): ByteArray {
        val buf = ByteArray(length)
        val n = connection.bulkTransfer(input, buf, length, timeoutMs)
        check(n >= 0) { "USB read failed" }
        return buf.copyOf(n)
    }

    fun readExactly(length: Int): ByteArray {
        val out = ByteArray(length)
        var got = 0
        while (got < length) {
            val chunk = read(length - got)
            if (chunk.isEmpty()) error("Device stopped responding")
            chunk.copyInto(out, got)
            got += chunk.size
        }
        return out
    }

    /**
     * The BROM handshake: four magic bytes, each echoed back as its bitwise complement. This is how every MediaTek
     * flashing tool establishes that BROM (or Preloader, which answers the same way) is listening, before any
     * command is sent. It proves nothing about security state and bypasses nothing; a device with Secure Boot
     * enabled answers it exactly the same as one without.
     */
    suspend fun handshake(): Boolean {
        for (magic in byteArrayOf(0xA0.toByte(), 0x0A, 0x50, 0x05)) {
            write(byteArrayOf(magic))
            val echoed = runCatching { readExactly(1) }.getOrNull() ?: return false
            val complement = ((magic.toInt() xor 0xFF) and 0xFF).toByte()
            if (echoed.getOrNull(0) != complement) return false
            delay(5)
        }
        return true
    }

    /** GET_HW_CODE (0xFD): asks BROM/Preloader which chipset this is. Two bytes, big-endian, e.g. 0x0717 for an
     *  MT6797. Returns null if the device doesn't answer like BROM/Preloader at all. */
    fun hwCode(): Int? = runCatching {
        write(byteArrayOf(0xFD.toByte()))
        val echo = readExactly(1)
        check(echo[0] == 0xFD.toByte()) { "Unexpected echo for GET_HW_CODE" }
        val code = readExactly(2)
        ((code[0].toInt() and 0xFF) shl 8) or (code[1].toInt() and 0xFF)
    }.getOrNull()

    override fun close() {
        runCatching { connection.releaseInterface(iface) }
        connection.close()
    }
}
