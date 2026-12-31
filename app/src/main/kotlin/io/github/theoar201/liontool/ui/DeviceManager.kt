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
import io.github.rhythmcache.dioxamine.core.*
import io.github.theoar201.liontool.backend.classify
import io.github.theoar201.liontool.backend.nonroot.UsbBackend
import io.github.theoar201.liontool.theme.Space
import kotlinx.coroutines.launch

/** Every device on the USB port, in any mode. Detection only: nothing is sent to the device. */
@Composable
fun DeviceManager(vm: LionViewModel) {
    val context = LocalContext.current
    val usb = remember { context.getSystemService(Context.USB_SERVICE) as UsbManager }
    val backend = remember { UsbBackend(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var devices by remember { mutableStateOf(emptyList<UsbDevice>()) }
    var error by remember { mutableStateOf("") }
    // Bumped to redraw after a permission change, which leaves the device list equal.
    var version by remember { mutableIntStateOf(0) }
    fun scan() { devices = usb.deviceList.values.sortedBy { it.deviceName }; version++ }
    DisposableEffect(Unit) {
        scan()
        val stop = backend.watch { scan() }
        onDispose { stop() }
    }

    Button({ error = ""; scan() }) { Text("Scan for devices") }
    if (devices.isEmpty()) EmptyState("No USB devices",
        "Connect the target over OTG. Wireless ADB devices are managed on the ADB screen.")
    devices.forEach { d ->
        key(d.deviceName, version) {
            val mode = classify(d.vendorId, d.productId,
                UsbPacketTransport.findAdbInterface(d) != null, UsbFastbootTransport.findFastbootInterface(d) != null)
            val allowed = usb.hasPermission(d)
            Panel(mode.label) {
                ReadoutGrid(listOf(
                    "Name" to (d.productName ?: "Not reported"),
                    "Maker" to (d.manufacturerName ?: "Not reported"),
                    "USB ID" to "%04x:%04x".format(d.vendorId, d.productId),
                    // Android refuses to reveal the serial without permission.
                    "Serial" to if (!allowed) "Needs permission" else runCatching { d.serialNumber }.getOrNull() ?: "Not reported",
                ))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    mode.section?.let { s ->
                        Button({ vm.section = s }) { Text(if (s <= 3) "Open ${mode.label}" else "Open preview screen") }
                    }
                    if (!allowed) TextButton({
                        scope.launch {
                            error = runCatching { backend.identify(d.deviceName) }.exceptionOrNull()?.message.orEmpty()
                            scan()
                        }
                    }) { Text("Allow access") }
                }
            }
        }
    }
    if (error.isNotBlank()) Text(error, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error)
}
