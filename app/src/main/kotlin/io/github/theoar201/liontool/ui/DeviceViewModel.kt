// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.theoar201.liontool.backend.*
import java.io.File
import io.github.theoar201.liontool.backend.nonroot.UsbBackend
import io.github.theoar201.liontool.util.Logger
import kotlinx.coroutines.*

data class Pending(val tool: String, val action: String, val serial: String, val args: List<String>, val summary: String,
    val label: String = serial, val usbSerial: String? = null)

class DeviceViewModel(app: Application) : AndroidViewModel(app) {
    private val usb = UsbBackend(app)
    private val unwatch = usb.watch {
        devices = usb.devices(tool)
        if (devices.none { it.serial == selected }) { selected = null; info = emptyMap() }
    }
    override fun onCleared() = unwatch()
    fun pair(address: String, code: String, onPaired: () -> Unit) = launch(true) {
        output = "Pairing..."
        usb.pair(address.trim(), code.trim())
        onPaired()
        output = "Paired. Add the port from the main Wireless debugging screen, then tap Connect."
    }
    fun connect(address: String) = launch(true) {
        output = "Connecting..."
        usb.connectWireless(address.trim())
        devices = usb.devices("adb")
        selected = address.trim()
        picking = false
        info = emptyMap()
        loadInfo()
        output = "Connected."
    }
    val wirelessTargets get() = usb.wireless
    var tool by mutableStateOf("")
    /** True while the user has reopened the device picker. */
    var picking by mutableStateOf(false)
    val connected get() = devices.any { it.serial == selected && it.state != "permission needed" }
    var devices by mutableStateOf(emptyList<Device>()); private set
    var selected by mutableStateOf<String?>(null); private set
    var info by mutableStateOf(emptyMap<String, String>()); private set
    var output by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var cancellable by mutableStateOf(false); private set
var loggerString by mutableStateOf(Logger.getLog())
    var showLogs by mutableStateOf(false)
    var pending by mutableStateOf<Pending?>(null)
    val history = mutableStateListOf<String>()
    val uris = mutableStateMapOf<String, Uri>()
    private var job: Job? = null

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
        devices = usb.devices(tool)
        selected = devices.firstOrNull { it.serial == selected }?.serial ?: devices.singleOrNull()?.serial
        output = if (devices.isEmpty()) "No devices found" else ""
        loadInfo()
    }

    fun select(serial: String) = launch(true) { picking = false; selected = serial; info = emptyMap(); loadInfo() }

    private suspend fun loadInfo() {
        val d = devices.firstOrNull { it.serial == selected } ?: return
        info = mapOf("Connection" to d.state, "Serial number" to d.serial)
        info = mapOf("Connection" to d.state) + usb.info(tool, d.serial)
        devices = devices.map { if (it.serial == d.serial && it.state == "permission needed") it.copy(state = "usb") else it }
    }

    private fun copy(uri: Uri): String {
        // A picked folder (tree URI) is passed through as-is: the backend reads the scatter and images inside it
        // through the content resolver, and an SD-card card tree cannot be copied into the cache anyway.
        if (android.provider.DocumentsContract.isTreeUri(uri)) return uri.toString()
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
        // Like the CLI tools: MediaTek Connect can be started with nothing plugged in, then waits for a device.
        val waitDevice = serial == null && tool == "mtk" && action == "Connect"
        if ((serial == null && !waitDevice) || busy) {
            if (serial == null && !waitDevice) output = "Refresh and select a device first"
            return
        }
        launch(waitDevice || action == "Connect") {
            var chosen = serial
            if (chosen == null) {
                output = "Waiting for a MediaTek device in BROM or Preloader mode. Plug it in over OTG now."
                chosen = usb.waitFor("mtk")
                devices = usb.devices(tool)
                selected = chosen
                output = "MediaTek device found. Requesting USB access..."
            }
            val paths = withContext(Dispatchers.IO) { files.mapValues { copy(it.value) } }
            val input = { label: String -> paths[label] ?: fields[label].orEmpty() }
            val pull = getApplication<Application>().getExternalFilesDir(null)!!.path
            val args = when (tool) { "adb" -> adbArgs(action, input, pull); "mtk" -> mtkArgs(action, input); else -> fastbootArgs(action, input) }
            val p = Pending(tool, action, chosen, args, args.joinToString(" ") { it.substringAfterLast("/picked/") })
            val target = usb.identify(chosen)
            devices = usb.devices(tool)
            val checked = p.copy(label = target.first, usbSerial = target.second)
            if (destructive) pending = checked else execute(checked)
        }
    }

    fun confirm() { val p = pending ?: return; pending = null; launch(false) { execute(p) } }

    private suspend fun execute(p: Pending) {
        cancellable = p.action in listOf("Run command", "List packages", "Start logcat", "Read properties", "Read all variables", "Connect")
        if (p.action == "Run command") history.add(0, p.args.last())
        output = "Running: ${p.action}"
        val seconds = when { p.action == "Connect" -> 180L; cancellable -> 60L; else -> 900L }
        val r = if (cancellable) withTimeoutOrNull(seconds * 1000) { usb.run(p.tool, p.serial, p.args, p.usbSerial) } ?: Result(124, "", "")
            else usb.run(p.tool, p.serial, p.args, p.usbSerial) // no overall limit: never cut off a long write
        output = (if (r.ok) "Done (exit 0)" else if (r.code == 124) "Timed out" else "Failed (exit ${r.code})") + "\n" + r.text
    }
}
