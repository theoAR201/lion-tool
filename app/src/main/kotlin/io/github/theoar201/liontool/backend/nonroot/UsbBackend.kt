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
import io.github.theoar201.liontool.util.Logger
import io.github.theoar201.liontool.util.Settings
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

    /** Calls [onChange] on USB attach/detach, permission changes and aborts the operation on a removed device. */
    fun watch(onChange: () -> Unit): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                @Suppress("DEPRECATION")
                val d = i.getParcelableExtra<UsbDevice>(UsbManager.EXTRA_DEVICE)
                Logger.d("USB ${i.action?.substringAfterLast('.')}: ${d?.deviceName ?: "unknown"}")
                if (i.action == UsbManager.ACTION_USB_DEVICE_DETACHED && d?.deviceName == activeId) {
                    lost = true
                    abort?.let { stop -> Thread { runCatching(stop) }.start() }
                }
                if (i.action == UsbManager.ACTION_USB_DEVICE_ATTACHED && d != null &&
                    Settings.usbPermissionAutoRequest && !usb.hasPermission(d) && supported(d)) {
                    Logger.d("Requesting USB permission for ${d.productName ?: d.deviceName}")
                    runCatching { usb.requestPermission(d, permissionIntent()) }
                        .onFailure { Logger.e("USB permission request failed: ${it.message}") }
                }
                onChange()
            }
        }
        val filter = IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        filter.addAction(permissionAction)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        return { context.unregisterReceiver(receiver) }
    }

    private val permissionAction get() = context.packageName + ".USB_PERMISSION"

    private fun permissionIntent() = PendingIntent.getBroadcast(context, 0,
        Intent(permissionAction).setPackage(context.packageName), PendingIntent.FLAG_MUTABLE)

    private fun supported(d: UsbDevice) =
        match(d, "adb") != null || match(d, "fastboot") != null || match(d, "mtk") != null

    /** Text for the confirmation dialog, plus the USB serial to re-check before running. */
    suspend fun identify(id: String): Pair<String, String?> {
        if (id in wireless) return "Wireless $id" to null
        val d = usb.deviceList[id] ?: error("Device disconnected")
        Logger.d("Identify $id")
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

    /** Waits until a device for [tool] is attached and returns its id, like the CLI tools do before connecting. */
    suspend fun waitFor(tool: String, timeoutMs: Long = Settings.waitTimeoutMinutes * 60_000L): String = withContext(Dispatchers.IO) {
        fun find(): UsbDevice? = usb.deviceList.values.firstOrNull { match(it, tool) != null }
        find()?.let { Logger.d("$tool device found: ${it.deviceName}"); return@withContext it.deviceName }
        Logger.d("Waiting for $tool device")
        try {
            withTimeout(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    val lock = Any()
                    var done = false
                    lateinit var receiver: BroadcastReceiver
                    fun arrive() {
                        val d = find() ?: return
                        synchronized(lock) { if (done) return else done = true }
                        runCatching { context.unregisterReceiver(receiver) }
                        if (cont.isActive) cont.resume(d.deviceName)
                    }
                    receiver = object : BroadcastReceiver() {
                        override fun onReceive(c: Context, i: Intent) = arrive()
                    }
                    context.registerReceiver(receiver, IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED), ContextCompat.RECEIVER_EXPORTED)
                    cont.invokeOnCancellation { runCatching { context.unregisterReceiver(receiver) } }
                    arrive()
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException("No MediaTek device appeared within ${timeoutMs / 60_000} minutes.")
        }
    }

    /** Last "Connect" result per device name, for the MediaTek Device tab. Unlike ADB/Fastboot info, this isn't
     *  re-read automatically: BROM/Preloader have no properties to read until Connect has run. */
    val mtkInfo = mutableMapOf<String, MtkInfo>()

    /** The active Penumbra session (BROM / Preloader / DA) kept between MediaTek operations. */
    private var penumbra: PenumbraSession? = null

    private suspend fun permit(d: UsbDevice) {
        if (usb.hasPermission(d)) return
        val granted = withTimeout(60_000) {
            suspendCancellableCoroutine { cont ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context, i: Intent) {
                        context.unregisterReceiver(this)
                        if (cont.isActive) cont.resume(usb.hasPermission(d))
                    }
                }
                ContextCompat.registerReceiver(context, receiver, IntentFilter(permissionAction), ContextCompat.RECEIVER_NOT_EXPORTED)
                cont.invokeOnCancellation { runCatching { context.unregisterReceiver(receiver) } }
                usb.requestPermission(d, permissionIntent())
            }
        }
        check(granted) { "USB permission denied" }
    }

    private class Link(val c: UsbDeviceConnection, val i: UsbInterface, val input: UsbEndpoint, val output: UsbEndpoint)

    private suspend fun link(id: String, tool: String, expected: String? = null): Link {
        Logger.d("Open $tool link: $id")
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

    private fun closePenumbra() {
        penumbra?.let { runCatching { it.close() } }
        penumbra = null
    }

    /** PID -> Penumbra connection type: 0 BROM, 1 Preloader, 2 DA. Same table as Penumbra's own port lookup. */
    private fun connectionTypeFor(d: UsbDevice): Int = when (d.vendorId to d.productId) {
        0x0E8D to 0x0003, 0x0FCE to 0xF200, 0x0FCE to 0xD1E9, 0x0FCE to 0xD1E2,
        0x0FCE to 0xD1EC, 0x0FCE to 0xD1DD -> 0
        0x0E8D to 0x2001 -> 2
        else -> 1
    }

    private fun modeName(type: Int) = when (type) {
        0 -> "BROM"
        1 -> "Preloader"
        else -> "Download Agent"
    }

    private fun parseFlags(args: List<String>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        var i = 0
        while (i + 1 < args.size) {
            map[args[i]] = args[i + 1]
            i += 2
        }
        return map
    }

    private fun nativeFailure(prefix: String) = Result(1, "", "$prefix failed: ${PenumbraNative.lastError().ifBlank { "unknown error" }}")

    private suspend fun mtkConnect(id: String, daPath: String, plPath: String, authPath: String, expected: String?): Result {
        closePenumbra()
        mtkInfo.remove(id)
        val l = link(id, "mtk", expected)
        val device = usb.deviceList[id]
        val host = PenumbraMtkHost(l.c, l.input, l.output, device?.let(::connectionTypeFor) ?: 1)
        val session = PenumbraSession(id, l.c, l.i, host)
        val stage = modeName(host.getConnectionType())
        runCatching { device?.let { MtkTransport.configureCdcSerial(l.c, it) } }
        if (PenumbraNative.setCallbacks(host) != 0) {
            val msg = PenumbraNative.lastError()
            session.close()
            return Result(1, "", "Cannot prepare the Penumbra bridge: $msg")
        }
        val da = runCatching { if (daPath.isBlank()) null else File(daPath).readBytes() }.getOrElse {
            session.close(); return Result(1, "", "Cannot read the Download Agent file: ${it.message}")
        }
        val pl = runCatching { if (plPath.isBlank()) null else File(plPath).readBytes() }.getOrElse {
            session.close(); return Result(1, "", "Cannot read the Preloader file: ${it.message}")
        }
        val auth = runCatching { if (authPath.isBlank()) null else File(authPath).readBytes() }.getOrElse {
            session.close(); return Result(1, "", "Cannot read the auth file: ${it.message}")
        }
        val info = IntArray(3)
        abort = { host.cancel() }
        val rc = try { PenumbraNative.connect(da, pl, auth, info) } finally { abort = null }
        if (rc != 0) {
            val msg = PenumbraNative.lastError()
            session.close()
            return Result(1, "", "Connected to the $stage USB port, but the handshake failed: ${msg.ifBlank { "unknown error" }}")
        }
        penumbra = session
        mtkInfo[id] = MtkInfo(stage, info[0], hwSubcode = info[1])
        val base = "Connected in $stage mode: hardware code 0x%04X, sub code 0x%04X".format(info[0], info[1])
        if (da == null) return Result(0, "$base. Choose a Download Agent and tap Enter DA mode to load it.", "")
        val entered = enterDaStage(session)
        return if (entered.ok) Result(0, base + "\n" + entered.out, "") else Result(entered.code, base, entered.err)
    }

    private fun enterDaStage(s: PenumbraSession): Result {
        val out = IntArray(2)
        if (PenumbraNative.enterDaMode(out) != 0) return nativeFailure("Loading the Download Agent")
        val storage = when (out[0]) {
            1 -> "eMMC"
            2 -> "UFS"
            else -> "unknown"
        }
        s.host.setConnectionType(2)
        val old = mtkInfo[s.deviceId] ?: MtkInfo("DA", null)
        mtkInfo[s.deviceId] = old.copy(mode = "Download Agent", daLoaded = true, storage = storage, partitions = out[1])
        return Result(0, "Download Agent running. Storage: $storage, ${out[1]} partitions.", "")
    }

    private fun ensureDa(s: PenumbraSession): Result? =
        if (mtkInfo[s.deviceId]?.daLoaded == true) null else enterDaStage(s).takeIf { !it.ok }

    private fun withPenumbra(id: String, block: (PenumbraSession) -> Result): Result {
        val s = penumbra?.takeIf { it.deviceId == id }
            ?: return Result(1, "", "Not connected yet. Tap Connect on the Boot tab.")
        if (usb.deviceList[id] == null) {
            closePenumbra()
            mtkInfo.remove(id)
            return Result(1, "", "Device disconnected. Plug it back in and tap Connect again.")
        }
        s.host.resetCancel()
        abort = { s.host.cancel() }
        return try { block(s) } finally { abort = null }
    }

    private fun listPartitionsStage(s: PenumbraSession): Result {
        ensureDa(s)?.let { return it }
        val parts = PenumbraNative.getPartitions() ?: return nativeFailure("Reading the partition table")
        val text = parts.joinToString("\n") { "%s  %s  size 0x%X (%d)  addr 0x%X".format(it.name, it.kindName, it.size, it.size, it.address) }
        return Result(0, "${parts.size} partitions\n$text", "")
    }

    private fun readPartitionStage(s: PenumbraSession, name: String): Result {
        if (name.isBlank()) return Result(1, "", "Enter a partition name.")
        ensureDa(s)?.let { return it }
        val dir = File(context.getExternalFilesDir(null), "mtk").apply { mkdirs() }
        val out = File(dir, name.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".img")
        val handle = s.host.openOutput(out)
        if (handle < 0) return Result(1, "", "Cannot create ${out.path}")
        val rc = PenumbraNative.readPartition(name, handle)
        s.host.closeWrite(handle)
        if (rc != 0) return nativeFailure("Reading $name")
        return Result(0, "Saved $name to ${out.path} (${out.length()} bytes)", "")
    }

    private fun writePartitionStage(s: PenumbraSession, name: String, imagePath: String): Result {
        if (name.isBlank()) return Result(1, "", "Enter a partition name.")
        val file = File(imagePath)
        if (!file.isFile) return Result(1, "", "Choose an image file to write.")
        ensureDa(s)?.let { return it }
        val handle = s.host.openInput(file)
        if (handle < 0) return Result(1, "", "Cannot open ${file.path}")
        val rc = PenumbraNative.writePartition(name, file.length(), handle)
        s.host.closeRead(handle)
        if (rc != 0) return nativeFailure("Writing $name")
        return Result(0, "Wrote ${file.length()} bytes to $name", "")
    }

    private fun erasePartitionStage(s: PenumbraSession, name: String): Result {
        if (name.isBlank()) return Result(1, "", "Enter a partition name.")
        ensureDa(s)?.let { return it }
        if (PenumbraNative.erasePartition(name) != 0) return nativeFailure("Erasing $name")
        return Result(0, "Erased $name", "")
    }

    private fun flashStage(s: PenumbraSession, spec: String): Result {
        if (spec.isBlank()) return Result(1, "", "Choose the firmware folder with the scatter file.")
        ensureDa(s)?.let { return it }
        val source = MtkFileSource(context, spec)
        val scatter = runCatching { source.scatter() }.getOrElse {
            return Result(1, "", it.message ?: "Cannot read the scatter file")
        }
        val readback = File(context.getExternalFilesDir(null), "mtk/readback").apply { mkdirs() }
        s.host.resetCancel()
        s.host.progressCurrent = 0L
        s.host.progressTotal = 0L
        s.host.source = source
        s.host.readbackDir = readback
        val rc = try { PenumbraNative.flashScatter(scatter) } finally { s.host.source = null }
        if (rc != 0) return nativeFailure("Flashing the firmware")
        return Result(0, "Firmware flashed (${s.host.progressCurrent} / ${s.host.progressTotal} bytes). Readback files, if any, are in ${readback.path}", "")
    }

    private fun rebootStage(s: PenumbraSession, mode: Int): Result {
        val label = when (mode) {
            0 -> "system"
            1 -> "fastboot"
            2 -> "Meta mode"
            3 -> "test mode"
            else -> "home screen"
        }
        if (PenumbraNative.reboot(mode) != 0) return nativeFailure("Reboot")
        closePenumbra()
        mtkInfo.remove(s.deviceId)
        return Result(0, "Device is rebooting to $label.", "")
    }

    private fun shutdownStage(s: PenumbraSession): Result {
        if (PenumbraNative.shutdown() != 0) return nativeFailure("Shutdown")
        closePenumbra()
        mtkInfo.remove(s.deviceId)
        return Result(0, "Device powered off.", "")
    }

    /** MediaTek actions. "connect" runs Penumbra's BROM/Preloader handshake and, when a Download Agent is
     *  supplied, uploads it and enters DA mode; the session stays open for the partition, firmware, reboot and
     *  shutdown actions on the same USB link. */
    private suspend fun mtkOp(id: String, args: List<String>, expected: String?): Result = when (args[0]) {
        "connect" -> {
            val opts = parseFlags(args.drop(1))
            mtkConnect(id, opts["--da"].orEmpty(), opts["--pl"].orEmpty(), opts["--auth"].orEmpty(), expected)
        }
        "enter-da" -> withPenumbra(id) { enterDaStage(it) }
        "partitions" -> withPenumbra(id) { listPartitionsStage(it) }
        "read" -> withPenumbra(id) { readPartitionStage(it, args.getOrElse(1) { "" }) }
        "write" -> withPenumbra(id) { writePartitionStage(it, args.getOrElse(1) { "" }, args.getOrElse(2) { "" }) }
        "erase" -> withPenumbra(id) { erasePartitionStage(it, args.getOrElse(1) { "" }) }
        "flash" -> withPenumbra(id) { flashStage(it, args.getOrElse(1) { "" }) }
        "reboot" -> withPenumbra(id) { rebootStage(it, args.getOrElse(1) { "0" }.toIntOrNull() ?: 0) }
        "shutdown" -> withPenumbra(id) { shutdownStage(it) }
        "close" -> { closePenumbra(); mtkInfo.remove(id); Result(0, "Session closed.", "") }
        else -> error("${args[0]} is not supported")
    }

    suspend fun info(tool: String, id: String): Map<String, String> = withContext(Dispatchers.IO) { session(id) {
        if (tool == "mtk") {
            // Selecting a MediaTek device asks Android for USB access right away, so the system prompt
            // appears before the first Connect instead of in the middle of a connection attempt.
            usb.deviceList[id]?.let { permit(it) }
            val i = mtkInfo[id]
            if (i == null) mapOf("Model" to "Not connected yet. Tap Connect on the Boot tab.")
            else buildMap {
                put("Model", i.mode)
                i.hwCodeHex?.let { put("Chipset", it) }
                i.hwSubcodeHex?.let { put("HW subcode", it) }
                put("Download Agent", if (i.daLoaded) "Loaded" else "Not loaded")
                i.storage?.let { put("Storage", it) }
                i.partitions?.let { put("Partitions", it.toString()) }
            }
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
        Logger.d("$tool ${args.joinToString(" ")}")
        if (tool == "fastboot") {
            val log = StringBuilder()
            fastbootOp(fastboot(id, expected), args) { log.appendLine(it) }
            Result(0, log.toString(), "")
        } else if (tool == "mtk") mtkOp(id, args, expected)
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
}
