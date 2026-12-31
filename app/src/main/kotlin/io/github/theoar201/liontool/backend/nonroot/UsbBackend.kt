// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import android.app.PendingIntent
import android.content.*
import android.hardware.usb.*
import androidx.core.content.ContextCompat
import io.github.rhythmcache.adb.AdbClient
import io.github.rhythmcache.adb.FileKeyProvider
import io.github.rhythmcache.dioxamine.core.*
import io.github.rhythmcache.fastboot.*
import io.github.theoar201.liontool.backend.*
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex

/** ADB and Fastboot backend. Opens a fresh connection per operation, so none can go stale. Never calls su. */
class UsbBackend(private val context: Context) {
    private val usb = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val keys = FileKeyProvider(File(context.filesDir, "adbkey"), identityComment = "lion-tool")
    val wireless = mutableListOf<String>()

    @Volatile private var abort: (() -> Unit)? = null
    @Volatile private var activeId: String? = null
    @Volatile private var lost = false

    /** Calls [onChange] on USB attach/detach and aborts the operation on a removed device. */
    fun watch(onChange: () -> Unit): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                @Suppress("DEPRECATION")
                val d = i.getParcelableExtra<UsbDevice>(UsbManager.EXTRA_DEVICE)
                if (i.action == UsbManager.ACTION_USB_DEVICE_DETACHED && d?.deviceName == activeId) {
                    lost = true
                    abort?.let { stop -> Thread { runCatching(stop) }.start() }
                }
                onChange()
            }
        }
        val filter = IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        return { context.unregisterReceiver(receiver) }
    }

    /** Text for the confirmation dialog, plus the USB serial to re-check before running. */
    suspend fun identify(id: String): Pair<String, String?> {
        if (id in wireless) return "Wireless $id" to null
        val d = usb.deviceList[id] ?: error("Device disconnected")
        permit(d)
        val serial = d.serialNumber
        return "${d.productName ?: "USB device"}, serial ${serial ?: "not reported ($id)"}" to serial
    }

    private suspend fun <T> session(id: String, block: suspend () -> T): T {
        check(inUse.tryLock()) { "Another operation is using the connection. Wait for it to finish." }
        activeId = id; lost = false; abort = null
        try {
            val result = abortOnCancel({ abort?.invoke() }, block)
            check(!lost) { "Device disconnected during the operation" }
            return result
        } finally { activeId = null; abort = null; inUse.unlock() }
    }

    private companion object { val inUse = Mutex() }

    private fun match(d: UsbDevice, tool: String) = when (tool) {
        "adb" -> UsbPacketTransport.findAdbInterface(d)
        "fastboot" -> UsbFastbootTransport.findFastbootInterface(d)
        "mtk" -> MtkTransport.findMtkInterface(d)
        else -> null
    }

    fun devices(tool: String): List<Device> =
        usb.deviceList.values.filter { match(it, tool) != null }.map {
            Device(it.deviceName, if (usb.hasPermission(it)) "usb" else "permission needed")
        } + if (tool == "adb") wireless.map { Device(it, "wireless") } else emptyList()

    /** Last "Connect" result per device name, for the MediaTek Device tab. Unlike ADB/Fastboot info, this isn't
     *  re-read automatically: BROM/Preloader have no properties to read until Connect has run. */
    val mtkInfo = mutableMapOf<String, MtkInfo>()

    private suspend fun permit(d: UsbDevice) {
        if (usb.hasPermission(d)) return
        val action = context.packageName + ".USB_PERMISSION"
        val granted = withTimeout(60_000) {
            suspendCancellableCoroutine { cont ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context, i: Intent) {
                        context.unregisterReceiver(this)
                        if (cont.isActive) cont.resume(usb.hasPermission(d))
                    }
                }
                ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
                cont.invokeOnCancellation { runCatching { context.unregisterReceiver(receiver) } }
                usb.requestPermission(d, PendingIntent.getBroadcast(context, 0,
                    Intent(action).setPackage(context.packageName), PendingIntent.FLAG_MUTABLE))
            }
        }
        check(granted) { "USB permission denied" }
    }

    private class Link(val c: UsbDeviceConnection, val i: UsbInterface, val input: UsbEndpoint, val output: UsbEndpoint)

    private suspend fun link(id: String, tool: String, expected: String? = null): Link {
        val d = usb.deviceList[id] ?: error("Device disconnected. Refresh and select it again.")
        val i = match(d, tool) ?: error("Device changed mode. Refresh and select it again.")
        permit(d)
        check(expected == null || d.serialNumber == expected) { "A different device is connected. Nothing was sent." }
        val (input, output) = UsbPacketTransport.findAdbEndpoints(i) ?: error("No bulk endpoints")
        val c = usb.openDevice(d) ?: error("Cannot open USB device")
        if (!c.claimInterface(i, true)) { c.close(); error("USB interface is busy") }
        return Link(c, i, input, output)
    }

    private fun endpoint(address: String): Pair<String, Int> {
        val port = address.substringAfterLast(':', "").toIntOrNull()
        require(port != null && port in 1..65535) { "Enter address as IP:port" }
        return address.substringBeforeLast(':') to port
    }

    private suspend fun adb(id: String, expected: String? = null): AdbClient {
        if (id in wireless) {
            val (host, port) = endpoint(id)
            val client = if (port == 5555) AdbClient.connectTcp(host, port, keys) else AdbClient.connectTls(host, port, keys)
            abort = { client.close() }
            return client
        }
        val l = link(id, "adb", expected)
        val t = UsbPacketTransport(l.c, l.i, l.input, l.output)
        abort = { t.close() }
        return try { AdbClient.connect(t, keys) } catch (e: Throwable) { t.close(); throw e }
    }

    suspend fun connectWireless(address: String) = withContext(Dispatchers.IO) {
        endpoint(address)
        if (address !in wireless) wireless.add(address)
        try { adb(address).close() } catch (e: Throwable) { wireless.remove(address); throw e }
    }

    suspend fun pair(address: String, code: String) = withContext(Dispatchers.IO) {
        val (host, port) = endpoint(address)
        AdbClient.pairTls(host, port, code, keys).getOrThrow()
        Unit
    }

    private suspend fun fastboot(id: String, expected: String? = null): FastbootTransport {
        val l = link(id, "fastboot", expected)
        val t = AndroidUsbFastbootTransport(l.c, l.i, l.input, l.output, 120_000)
        abort = { t.close() }
        return t
    }

    private suspend fun mtk(id: String, expected: String? = null): MtkTransport {
        val l = link(id, "mtk", expected)
        val t = MtkTransport(l.c, l.i, l.input, l.output)
        usb.deviceList[id]?.let(t::configureSerial)
        abort = { t.close() }
        return t
    }

    suspend fun info(tool: String, id: String): Map<String, String> = withContext(Dispatchers.IO) { session(id) {
        if (tool == "mtk") {
            val i = mtkInfo[id]
            if (i == null) mapOf("Model" to "Not connected yet. Tap Connect on the Boot tab.")
            else mapOf("Model" to i.mode) + (i.hwCodeHex?.let { mapOf("Chipset" to it) } ?: emptyMap()) +
                mapOf("Download Agent" to if (i.daLoaded) "Loaded" else "Not loaded")
        } else if (tool == "adb") adb(id).use { c ->
            listOf("Serial number" to "ro.serialno", "Manufacturer" to "ro.product.manufacturer",
                "Model" to "ro.product.model", "Product" to "ro.product.name",
                "Android version" to "ro.build.version.release", "SDK" to "ro.build.version.sdk",
                "Security patch" to "ro.build.version.security_patch",
                "Build fingerprint" to "ro.build.fingerprint")
                .associate { (label, prop) -> label to runCatching { c.shell("getprop $prop").stdoutText.trim() }.getOrDefault("") }
                .filterValues { it.isNotEmpty() }
        } else FastbootClient(fastboot(id)).use { c ->
            val v = c.getAllVars()
            listOf("Serial number" to "serialno", "Product" to "product", "Variant" to "variant",
                "Active slot" to "current-slot", "Bootloader" to "version-bootloader",
                "Unlocked" to "unlocked", "Secure" to "secure")
                .mapNotNull { (label, key) -> v[key]?.let { label to it } }.toMap() +
                v.filterKeys { it.startsWith("partition-size:") }
        }
    } }

    suspend fun run(tool: String, id: String, args: List<String>, expected: String? = null): Result = withContext(Dispatchers.IO) { session(id) {
        if (tool == "fastboot") {
            val log = StringBuilder()
            fastbootOp(fastboot(id, expected), args) { log.appendLine(it) }
            Result(0, log.toString(), "")
        } else if (tool == "mtk") mtk(id, expected).use { t -> mtkOp(id, t, args) }
        else adb(id, expected).use { c ->
            suspend fun shell(cmd: String) = c.shell(cmd).let { Result(it.exitCode, it.stdoutText, it.stderrText) }
            when (args[0]) {
                "shell" -> shell(args.drop(1).joinToString(" "))
                "logcat" -> shell(args.joinToString(" ") { quote(it) })
                "uninstall" -> shell("pm uninstall " + quote(args[1]))
                    .let { if (it.out.contains("Success")) it else it.copy(code = 1) }
                "install" -> { c.install.install(File(args.last())).collect(); Result(0, "Installed", "") }
                "push" -> { File(args[1]).inputStream().use { c.sync.push(it, args[2]) }; Result(0, "Pushed to ${args[2]}", "") }
                "pull" -> {
                    val target = File(args[2], File(args[1]).name)
                    val part = File(target.path + ".part")
                    try { part.outputStream().use { c.sync.pull(args[1], it) } }
                    catch (e: Throwable) { part.delete(); throw e }
                    check(part.renameTo(target)) { "Cannot save ${target.name}" }
                    Result(0, "Saved to ${target.path}", "")
                }
                "sideload" -> {
                    var done = 0f
                    c.sideload.sideload(File(args[1])).collect { done = it.percentage }
                    if (done >= 100f) Result(0, "Package sent. Check the device screen for the install result.", "")
                    else Result(1, "", "Transfer ended at ${done.toInt()}%. Check the device screen.")
                }
                "tcpip" -> c.tcpip(args[1].toInt()).let {
                    Result(if (it.startsWith("Error") || it.startsWith("Timeout")) 1 else 0, it, "")
                }
                "reboot" -> { c.open("reboot:" + args.getOrElse(1) { "" }).readToEnd(); Result(0, "Reboot requested", "") }
                else -> error("${args[0]} is not supported")
            }
        }
} }

    /** "connect" performs the BROM/Preloader handshake and reports what answered: real, read-only, non-destructive.
     *  The data-moving actions ("read", "write", "erase", "flash") are accepted by [mtkArgs] and validated, but
     *  this backend does not execute them yet. See BACKENDS.md: doing so needs the MediaTek Download Agent command
     *  protocol verified against real hardware first, because a wrong partition write there bricks a real device. */
    private suspend fun mtkOp(id: String, t: MtkTransport, args: List<String>): Result = when (args[0]) {
        "connect" -> {
            val shook = t.handshake()
            if (!shook) { mtkInfo.remove(id); Result(1, "", "No response to the BROM handshake. Reconnect the device over OTG while holding its download-mode key combo.") }
            else {
                val code = t.hwCode()
                val mode = if (code != null) "BROM or Preloader" else "Unknown (handshake answered, GET_HW_CODE did not)"
                mtkInfo[id] = MtkInfo(mode, code)
                val da = args.getOrNull(1)
                if (da == null) Result(0, "Connected. ${code?.let { "Hardware code 0x%04X.".format(it) } ?: ""}".trim(), "")
                else Result(1, "", "Connected (hardware code ${code?.let { "0x%04X".format(it) } ?: "unknown"}), " +
                    "but sending a Download Agent and the data-mode commands after it are not implemented yet. See BACKENDS.md.")
            }
        }
        "read", "write", "erase", "flash" -> Result(1, "",
            "Not implemented yet: ${args[0]} needs the MediaTek Download Agent command protocol, which has not been verified against hardware. See BACKENDS.md.")
        else -> error("${args[0]} is not supported")
    }
}
