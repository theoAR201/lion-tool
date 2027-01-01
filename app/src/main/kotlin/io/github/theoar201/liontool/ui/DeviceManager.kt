// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.ui

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.rhythmcache.dioxamine.core.*
import io.github.theoar201.liontool.backend.classify
import io.github.theoar201.liontool.backend.nonroot.UsbBackend
import io.github.theoar201.liontool.theme.Space
import io.github.theoar201.liontool.util.Logger
import androidx.compose.ui.Alignment
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

private class UsbState(val backend: UsbBackend, val manager: UsbManager) {
    var devices by mutableStateOf(emptyList<UsbDevice>())
    /** Bumped to redraw after a permission change, which leaves the device list equal. */
    var version by mutableIntStateOf(0)
    fun scan(vm: LionViewModel) {
        devices = manager.deviceList.values.sortedBy { it.deviceName }
        vm.details.keys.retainAll(devices.map { it.deviceName }.toSet())
        version++
    }
}

/** The live USB list, shared by Device manager and Dashboard. */
@Composable
private fun rememberUsb(vm: LionViewModel): UsbState {
    val context = LocalContext.current.applicationContext
    val state = remember { UsbState(UsbBackend(context), context.getSystemService(Context.USB_SERVICE) as UsbManager) }
    DisposableEffect(state) {
        state.scan(vm)
        val stop = state.backend.watch { state.scan(vm) }
        onDispose { stop() }
    }
    return state
}

private fun modeOf(d: UsbDevice) = classify(d.vendorId, d.productId,
    UsbPacketTransport.findAdbInterface(d) != null, UsbFastbootTransport.findFastbootInterface(d) != null)

/** Null until Android grants access to the device. */
private fun serialOf(usb: UsbState, d: UsbDevice) =
    if (usb.manager.hasPermission(d)) runCatching { d.serialNumber }.getOrNull() else null

/** Only ADB and Fastboot can be asked for details. Runs on request, never on its own. */
private fun readDetails(vm: LionViewModel, usb: UsbState, d: UsbDevice) {
    if (vm.reading) return
    val tool = if (modeOf(d).section == 3) "fastboot" else "adb"
    vm.reading = true; vm.readError = ""
    vm.viewModelScope.launch {
        try {
            vm.details[d.deviceName] = usb.backend.info(tool, d.deviceName).filterKeys { !it.startsWith("partition-size:") }
        } catch (e: Exception) { vm.readError = e.message ?: e.toString() }
        finally { vm.reading = false; usb.version++ }
    }
}

@Composable
private fun ReadStatus(vm: LionViewModel) {
    if (vm.reading) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("Reading. Accept any prompt on the target.", style = MaterialTheme.typography.bodySmall)
    }
    if (vm.readError.isNotBlank()) Text(vm.readError, color = MaterialTheme.colorScheme.error)
}

/** Every device on the USB port, in any mode. Only "Read details" talks to a device. */
@Composable
fun DeviceManager(vm: LionViewModel) {
    val usb = rememberUsb(vm)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Button({ vm.readError = ""; usb.scan(vm) }) { Text("Scan for devices") }
        TextButton({ vm.showLogs = true }) { Text("Logs") }
    }
    if (vm.showLogs) LogsDialog(Logger.getLog(), onDismiss = { vm.showLogs = false }, onClear = { Logger.clear() })
    if (usb.devices.isEmpty()) EmptyState("No USB devices",
        "Connect the target over OTG. Wireless ADB devices are managed on the ADB screen.")
    usb.devices.forEach { d ->
        key(d.deviceName, usb.version) {
            val mode = modeOf(d)
            val allowed = usb.manager.hasPermission(d)
            val readable = mode.section == 2 || mode.section == 3
            Panel(mode.label) {
                val basic = listOf(
                    "Name" to (d.productName ?: "Not reported"),
                    "Maker" to (d.manufacturerName ?: "Not reported"),
                    "USB ID" to "%04x:%04x".format(d.vendorId, d.productId),
                    "Serial" to (serialOf(usb, d) ?: if (allowed) "Not reported" else "Needs permission"),
                )
                ReadoutGrid(basic + vm.details[d.deviceName].orEmpty().filterKeys { it != "Serial number" }.toList())
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    mode.section?.let { s ->
                        Button({ vm.section = s }) { Text(if (readable) "Open ${mode.label}" else "Open preview screen") }
                    }
                    if (readable) TextButton({ readDetails(vm, usb, d) }, enabled = !vm.reading) { Text("Read details") }
                    else if (!allowed) TextButton({
                        vm.viewModelScope.launch {
                            vm.readError = runCatching { usb.backend.identify(d.deviceName) }.exceptionOrNull()?.message.orEmpty()
                            usb.scan(vm)
                        }
                    }) { Text("Allow access") }
                }
            }
        }
    }
    ReadStatus(vm)
}

@Composable
fun DashboardDevice(vm: LionViewModel) {
    val usb = rememberUsb(vm)
    val d = usb.devices.firstOrNull { modeOf(it).section != null } ?: usb.devices.firstOrNull()
    key(d?.deviceName, usb.version) {
        val info = d?.let { vm.details[it.deviceName] }.orEmpty()
        val mode = d?.let { modeOf(it) }
        Panel {
            StatusChip(if (d == null) "Disconnected" else "USB connected")
            val model = info["Model"] ?: info["Product"] ?: d?.productName
            Text(if (d == null) "No USB device connected" else model ?: "Unnamed device", style = MaterialTheme.typography.headlineSmall)
            ReadoutGrid(listOf(
                "Model" to (model ?: "Not available"),
                "Mode" to (mode?.label ?: "Not available"),
                "Serial" to (info["Serial number"] ?: d?.let { serialOf(usb, it) } ?: "Not available"),
                "App" to "0.1.0",
            ))
            if (d != null && (mode?.section == 2 || mode?.section == 3))
                TextButton({ readDetails(vm, usb, d) }, enabled = !vm.reading) { Text("Read details") }
            ReadStatus(vm)
            Button({ vm.section = 1 }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small) { Text("Open device manager") }
        }
    }
}
