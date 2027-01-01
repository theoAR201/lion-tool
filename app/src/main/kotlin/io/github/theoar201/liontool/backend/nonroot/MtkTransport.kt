// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import io.github.rhythmcache.dioxamine.core.UsbPacketTransport
import java.io.Closeable

/**
 * Raw USB transport for MediaTek BROM and Preloader mode, and for a Download Agent once one is running.
 *
 * This talks to the device the same way [UsbBackend] already talks ADB and Fastboot: through Android's own USB
 * Host API ([UsbDeviceConnection.bulkTransfer] on an interface claimed with [UsbDeviceConnection.claimInterface]),
 * so no root is needed. MediaTek's BROM and Preloader expose a bulk endpoint pair that Android's non-root USB host
 * API can claim.
 *
 * This class keeps the lightweight BROM handshake and hardware-code read used for device detection and for the
 * fallback Connect path. The full protocol (Preloader handshake, Download Agent upload, partition and scatter
 * operations) runs through [PenumbraNative] on the same endpoints, with [PenumbraMtkHost] doing the transfers.
 * Neither path implements authentication-bypass exploits (no Kamakiri, Carbonara, Heapbait, or anything that
 * corrupts device memory or forges a signature); on a device with Secure Boot / DAA enabled the Download Agent
 * upload needs a valid auth file, as in Penumbra itself.
 */
class MtkTransport(private val connection: UsbDeviceConnection, private val iface: UsbInterface,
    private val input: UsbEndpoint, private val output: UsbEndpoint, private val timeoutMs: Int = 1_000) : Closeable {

    /** BROM and Preloader are CDC serial devices (bulk pair on the CDC data interface, class 0x0A); some firmware
     *  uses a vendor interface (0xFF) instead. Matching is limited to MediaTek's download-mode USB IDs, so an
     *  ADB phone or a USB serial adapter is never offered. OEM-specific vendor IDs are not covered. */
    companion object {
        private val DOWNLOAD_PIDS = setOf(0x0003, 0x2000, 0x2001, 0x201D, 0x20FF, 0x3000, 0x6000)

        /** CDC line setup (921600 8N1, DTR and RTS), as mtkclient does before the handshake. Best effort: a
         *  device without a CDC control interface is left as it is. */
        fun configureCdcSerial(connection: UsbDeviceConnection, device: UsbDevice) {
            val control = (0 until device.interfaceCount).map { device.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_COMM } ?: return
            runCatching { connection.claimInterface(control, true) }
            val coding = byteArrayOf(0x00, 0x10, 0x0E, 0x00, 0, 0, 8)
            connection.controlTransfer(0x21, 0x20, 0, control.id, coding, coding.size, 1000)
            connection.controlTransfer(0x21, 0x22, 3, control.id, null, 0, 1000)
        }

        fun findMtkInterface(device: UsbDevice): UsbInterface? {
            if (device.vendorId != 0x0E8D || device.productId !in DOWNLOAD_PIDS) return null
            val usable = (0 until device.interfaceCount).map { device.getInterface(it) }
                // Android's ADB and Fastboot interfaces are vendor class with subclass 0x42.
                .filterNot { it.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC && it.interfaceSubclass == 0x42 }
                .filter { UsbPacketTransport.findAdbEndpoints(it) != null }
            return usable.firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_CDC_DATA }
                ?: usable.firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC }
        }
    }

    fun configureSerial(device: UsbDevice) = configureCdcSerial(connection, device)

    private fun write(data: ByteArray) {
        val n = connection.bulkTransfer(output, data, data.size, timeoutMs)
        check(n == data.size) { "USB write failed (sent $n of ${data.size} bytes)" }
    }

    /** One whole USB packet. Asking for fewer bytes than the device sent would lose the rest. */
    private fun receive(): ByteArray {
        val buf = ByteArray(maxOf(input.maxPacketSize, 512))
        val n = connection.bulkTransfer(input, buf, buf.size, timeoutMs)
        check(n > 0) { "USB read failed" }
        return buf.copyOf(n)
    }

    private val brom = BromProtocol(::write, ::receive)

    suspend fun handshake(): Boolean = brom.handshake()

    fun hwCode(): Int? = brom.hwCode()

    override fun close() {
        runCatching { connection.releaseInterface(iface) }
        connection.close()
    }
}
