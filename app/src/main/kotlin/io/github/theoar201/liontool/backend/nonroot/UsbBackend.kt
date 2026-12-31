// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import android.app.PendingIntent
import android.content.*
import android.hardware.usb.*
import androidx.core.content.ContextCompat
import io.github.rhythmcache.adb.AdbClient
import io.github.rhythmcache.adb.auth.FileKeyProvider
import io.github.rhythmcache.dioxamine.core.*
import io.github.rhythmcache.fastboot.*
import io.github.theoar201.liontool.backend.*
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

/** Non-root provider. Opens a fresh connection per operation, so none can go stale. Never calls su. */
class UsbBackend(private val context: Context) {
    private val usb = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val keys = FileKeyProvider(File(context.filesDir, "adbkey"))
    val wireless = mutableListOf<String>()

    private fun match(d: UsbDevice, tool: String) =
        if (tool == "adb") UsbPacketTransport.findAdbInterface(d) else UsbFastbootTransport.findFastbootInterface(d)

    fun devices(tool: String): List<Device> =
        usb.deviceList.values.filter { match(it, tool) != null }.map {
            Device(it.deviceName, if (usb.hasPermission(it)) "usb" else "permission needed")
        } + if (tool == "adb") wireless.map { Device(it, "wireless") } else emptyList()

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

    private suspend fun link(id: String, tool: String): Link {
        val d = usb.deviceList[id] ?: error("Device disconnected. Refresh and select it again.")
        val i = match(d, tool) ?: error("Device changed mode. Refresh and select it again.")
        permit(d)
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

    private suspend fun adb(id: String): AdbClient {
        if (id in wireless) {
            val (host, port) = endpoint(id)
            return if (port == 5555) AdbClient.connectTcp(host, port, keys) else AdbClient.connectTls(host, port, keys)
        }
        val l = link(id, "adb")
        val t = UsbPacketTransport(l.c, l.i, l.input, l.output)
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

    private suspend fun fastboot(id: String): FastbootTransport =
        link(id, "fastboot").let { AndroidUsbFastbootTransport(it.c, it.i, it.input, it.output, 30_000) }

    suspend fun info(tool: String, id: String): Map<String, String> = withContext(Dispatchers.IO) {
        if (tool == "adb") adb(id).use { c ->
            listOf("Serial number" to "ro.serialno", "Manufacturer" to "ro.product.manufacturer",
                "Model" to "ro.product.model", "Product" to "ro.product.name",
                "Android version" to "ro.build.version.release", "SDK" to "ro.build.version.sdk",
                "Build fingerprint" to "ro.build.fingerprint")
                .associate { (label, prop) -> label to c.shell("getprop $prop").stdoutText.trim() }
        } else FastbootClient(fastboot(id)).use { c ->
            val v = c.getAllVars()
            listOf("Serial number" to "serialno", "Product" to "product", "Variant" to "variant",
                "Active slot" to "current-slot", "Bootloader" to "version-bootloader",
                "Unlocked" to "unlocked", "Secure" to "secure")
                .mapNotNull { (label, key) -> v[key]?.let { label to it } }.toMap() +
                v.filterKeys { it.startsWith("partition-size:") }
        }
    }

    suspend fun run(tool: String, id: String, args: List<String>): Result = withContext(Dispatchers.IO) {
        if (tool == "fastboot") {
            val log = StringBuilder()
            fastbootOp(fastboot(id), args) { log.appendLine(it) }
            Result(0, log.toString(), "")
        } else adb(id).use { c ->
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
                "reboot" -> { c.open("reboot:" + args.getOrElse(1) { "" }).readToEnd(); Result(0, "Reboot requested", "") }
                else -> error("${args[0]} is not supported")
            }
        }
    }
}
