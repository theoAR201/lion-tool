// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.theoar201.liontool.BuildConfig
import io.github.theoar201.liontool.backend.*
import java.io.File
import io.github.theoar201.liontool.backend.nonroot.UsbBackend
import kotlinx.coroutines.*

data class Pending(val tool: String, val action: String, val serial: String, val args: List<String>, val summary: String, val root: Boolean,
    val label: String = serial, val usbSerial: String? = null)

class DeviceViewModel(app: Application) : AndroidViewModel(app) {
    private val exec = Executor()
    private val usb = UsbBackend(app)
    private val unwatch = usb.watch {
        if (!root) {
            devices = usb.devices(tool)
            if (devices.none { it.serial == selected }) { selected = null; info = emptyMap() }
        }
    }
    override fun onCleared() = unwatch()
    var root by mutableStateOf(false); private set
    fun useRoot(value: Boolean) {
        if (busy) return
        root = value; devices = emptyList(); selected = null; info = emptyMap(); output = ""; pending = null
    }
    fun wireless(address: String, code: String) = launch(true) {
        if (code.isBlank()) { usb.connectWireless(address.trim()); devices = usb.devices("adb"); output = "Connected. Select the device." }
        else { usb.pair(address.trim(), code.trim()); output = "Paired. Now connect using the connection port." }
    }
    var tool by mutableStateOf("")
    var devices by mutableStateOf(emptyList<Device>()); private set
    var selected by mutableStateOf<String?>(null); private set
    var info by mutableStateOf(emptyMap<String, String>()); private set
    var output by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var cancellable by mutableStateOf(false); private set
    var pending by mutableStateOf<Pending?>(null)
    val history = mutableStateListOf<String>()
    val uris = mutableStateMapOf<String, Uri>()
    private var job: Job? = null

    private suspend fun call(tool: String, args: List<String>, seconds: Long): Result {
        val context = getApplication<Application>()
        val bin = File(context.applicationInfo.nativeLibraryDir, "lib$tool.so")
        val hash = if (tool == "adb") BuildConfig.ADB_SHA256 else BuildConfig.FASTBOOT_SHA256
        withContext(Dispatchers.IO) { verifyBinary(bin, hash) }?.let { return Result(126, "", it) }
        val home = quote(context.filesDir.path)
        val path = quote(bin.path)
        val start = if (tool == "adb") "$path start-server >/dev/null 2>&1; " else ""
        return exec.run("export HOME=$home TMPDIR=$home; ${start}exec timeout $seconds $path " +
            args.joinToString(" ") { quote(it) }, seconds)
    }

    private fun launch(canCancel: Boolean, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        cancellable = canCancel
        job = viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { output = "Cancelled. The device may still finish the command."; throw e }
            catch (e: Exception) { output = e.message ?: e.toString() }
            finally { busy = false }
        }
    }

    fun cancel() { if (cancellable) job?.cancel() }

    fun clear() { output = "" }

    fun refresh() = launch(true) {
        info = emptyMap()
        if (!root) {
            devices = usb.devices(tool)
            selected = devices.firstOrNull { it.serial == selected }?.serial ?: devices.singleOrNull()?.serial
            output = if (devices.isEmpty()) "No devices found" else ""
            loadInfo()
            return@launch
        }
        val r = call(tool, listOf("devices"), 20)
        devices = if (r.ok) parseDevices(r.out) else emptyList()
        selected = devices.firstOrNull { it.serial == selected }?.serial ?: devices.singleOrNull()?.serial
        output = if (!r.ok) "Exit ${r.code}\n${r.text}" else if (devices.isEmpty()) "No devices found" else ""
        loadInfo()
    }

    fun select(serial: String) = launch(true) { selected = serial; info = emptyMap(); loadInfo() }

    private suspend fun loadInfo() {
        val d = devices.firstOrNull { it.serial == selected } ?: return
        val base = mapOf("Connection" to d.state, "Serial number" to d.serial)
        info = base
        if (!root) {
            info = mapOf("Connection" to d.state) + usb.info(tool, d.serial)
            devices = devices.map { if (it.serial == d.serial && it.state == "permission needed") it.copy(state = "usb") else it }
            return
        }
        if (tool == "adb" && d.state == "device") {
            val keys = listOf("Manufacturer" to "ro.product.manufacturer", "Model" to "ro.product.model",
                "Product" to "ro.product.name", "Android version" to "ro.build.version.release",
                "SDK" to "ro.build.version.sdk", "Build fingerprint" to "ro.build.fingerprint")
            val r = call(tool, listOf("-s", d.serial, "shell", keys.joinToString("; ") { "getprop ${it.second}" }), 20)
            if (r.ok) info = base + keys.map { it.first }.zip(r.out.lines()) else output = r.text
        } else if (tool == "fastboot") {
            val r = call(tool, listOf("-s", d.serial, "getvar", "all"), 30)
            val v = parseVars(r.text)
            if (r.ok) info = base + listOf("Product" to "product", "Variant" to "variant", "Active slot" to "current-slot",
                "Bootloader" to "version-bootloader", "Unlocked" to "unlocked", "Secure" to "secure")
                .mapNotNull { (label, key) -> v[key]?.let { label to it } } else output = r.text
        }
    }

    private fun copy(uri: Uri): String {
        val context = getApplication<Application>()
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        val dir = File(context.cacheDir, "picked/${uri.hashCode()}").apply { mkdirs() }
        val file = File(dir, File(name ?: "file").name)
        context.contentResolver.openInputStream(uri)!!.use { i -> file.outputStream().use { i.copyTo(it) } }
        return file.path
    }

    /** Builds the command once, so what the dialog shows is exactly what runs. */
    fun request(action: String, destructive: Boolean, fields: Map<String, String>, files: Map<String, Uri>) {
        val serial = selected
        if (serial == null || busy) { if (serial == null) output = "Refresh and select a device first"; return }
        launch(false) {
            val paths = withContext(Dispatchers.IO) { files.mapValues { copy(it.value) } }
            val input = { label: String -> paths[label] ?: fields[label].orEmpty() }
            val pull = getApplication<Application>().getExternalFilesDir(null)!!.path
            val args = if (tool == "adb") adbArgs(action, input, pull) else fastbootArgs(action, input)
            val p = Pending(tool, action, serial, args, args.joinToString(" ") { it.substringAfterLast("/picked/") }, root)
            val target = if (root) serial to null else usb.identify(serial)
            val checked = p.copy(label = target.first, usbSerial = target.second)
            if (destructive) pending = checked else execute(checked)
        }
    }

    fun confirm() { val p = pending ?: return; pending = null; launch(false) { execute(p) } }

    private suspend fun execute(p: Pending) {
        cancellable = p.action in listOf("Run command", "List packages", "Start logcat", "Read properties")
        if (p.action == "Run command") history.add(0, p.args.last())
        output = "Running: ${p.action}"
        val seconds = if (cancellable) 60L else 900L
        val r = if (p.root) call(p.tool, listOf("-s", p.serial) + p.args, seconds)
            else if (cancellable) withTimeoutOrNull(seconds * 1000) { usb.run(p.tool, p.serial, p.args, p.usbSerial) } ?: Result(124, "", "")
            else usb.run(p.tool, p.serial, p.args, p.usbSerial) // no overall limit: never cut off a long write
        output = (if (r.ok) "Done (exit 0)" else if (r.code == 124) "Timed out" else "Failed (exit ${r.code})") + "\n" + r.text
    }
}
