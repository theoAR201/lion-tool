// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.theoar201.liontool.model.*
import io.github.theoar201.liontool.theme.*
import io.github.theoar201.liontool.util.Logger
import io.github.theoar201.liontool.util.Settings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LionApp(vm: LionViewModel = viewModel()) = LionTheme(vm.dark) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val activity = LocalContext.current as? ComponentActivity
    // System bar icons must follow the in-app theme, not the system one.
    LaunchedEffect(vm.dark) {
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (vm.dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity?.enableEdgeToEdge(style, style)
    }
    LaunchedEffect(vm.notice) {
        vm.notice?.let {
            val result = snackbar.showSnackbar("Preview logged: $it", "View", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.section = 8
            vm.notice = null
        }
    }
    BackHandler(vm.section != 0) { vm.section = 0 }
    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }
    val menu: @Composable () -> Unit = {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
            Text("Lion Tool", Modifier.padding(Space.m), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineSmall)
            sections.forEachIndexed { i, s ->
                val group = when (i) { 2 -> "Protocols"; 4 -> "Chipsets and vendors"; 8 -> "Workspace"; else -> null }
                group?.let {
                    HorizontalDivider(Modifier.padding(vertical = Space.s))
                    Text(it, Modifier.padding(horizontal = Space.m, vertical = Space.xs),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                NavigationDrawerItem({ Text(s.title) }, vm.section == i, { vm.section = i; scope.launch { drawer.close() } },
                    shape = MaterialTheme.shapes.small)
            }
        }
    }
    BoxWithConstraints {
    val wide = maxWidth >= 840.dp
    val content: @Composable () -> Unit = {
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = {
            TopAppBar({ Text(sections[vm.section].title) }, navigationIcon = {
                if (!wide) IconButton({ scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Open navigation") }
            })
        }) { pad ->
            AnimatedContent(vm.section, Modifier.padding(pad).fillMaxSize(), label = "section") { index ->
                val section = sections[index]
                val tab = vm.tabs[index] ?: 0
                Column {
                    if (section.tabs.size > 1) SecondaryScrollableTabRow(tab, edgePadding = Space.s) {
                        section.tabs.forEachIndexed { i, t -> Tab(tab == i, { vm.tabs[index] = i }, text = { Text(t.title) }) }
                    }
                    Crossfade(tab, label = "tab") { current ->
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Alignment.TopCenter) {
                            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(Space.m),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                when (section.title) {
                                    "Dashboard" -> Dashboard(vm)
                                    "Device manager" -> DeviceManager(vm)
                                    "Operations" -> Operations(vm)
                                    "Settings" -> Settings(vm)
                                    else -> Tool(vm, index, current) { pending = it }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (wide) PermanentNavigationDrawer({ PermanentDrawerSheet(Modifier.width(260.dp)) { menu() } }) { content() }
    else ModalNavigationDrawer({ ModalDrawerSheet(Modifier.width(300.dp)) { menu() } }, drawerState = drawer) { content() }
    }
    pending?.let { name ->
        AlertDialog({ pending = null },
            title = { Text("Preview this operation?") },
            text = { Text("$name can destroy data on a real device. This preview changes nothing.") },
            confirmButton = { TextButton({ vm.preview(name, true); pending = null }) { Text("Add preview") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } })
    }
}

private fun stages(title: String) = when (title) {
    "ADB" -> listOf("USB debugging", "Authorize", "Shell")
    "Fastboot" -> listOf("Bootloader", "Unlock check", "Flash")
    "MediaTek" -> listOf("BROM", "Preloader", "Agent")
    "Qualcomm EDL" -> listOf("Sahara", "Firehose", "Storage")
    "Samsung" -> listOf("Download", "PIT", "Flash")
    "Unisoc" -> listOf("BootROM", "FDL1", "FDL2")
    else -> emptyList()
}

@Composable
private fun Tool(vm: LionViewModel, index: Int, tab: Int, confirm: (String) -> Unit) {
    val section = sections[index]
    val items = section.tabs[tab].items
    val device: DeviceViewModel = viewModel(key = "backend-" + section.title)
    val live = when (section.title) { "ADB" -> "adb"; "Fastboot" -> "fastboot"; "MediaTek" -> "mtk"; else -> null }
    live?.let { device.tool = it }
    fun key(item: Item) = "$index/$tab/$item"
    fun act(a: Item.Action) {
        if (live == null) { vm.preview(section.title + ": " + a.label); return }
        val text = items.filterIsInstance<Item.Input>().associate { it.label to vm.values[key(it)].orEmpty() }
        val files = items.filterIsInstance<Item.FilePick>()
            .mapNotNull { f -> device.uris[key(f)]?.let { f.label to it } }.toMap()
        device.request(a.label, a.destructive, text, files)
    }
    if (live == null) StatusChip("No device. Preview only, nothing is sent.")
    else DevicePanel(device)
    if (live == null && stages(section.title).isNotEmpty()) Stages(stages(section.title))
    val name = section.tabs[tab].title
    if (name == "Reboot") {
        items.filterIsInstance<Item.Action>().forEach { a ->
            val detail = when (a.label) {
                "Reboot system" -> "Start Android normally"
                "Reboot recovery" -> "Open the recovery menu"
                "Reboot bootloader" -> "Enter bootloader mode"
                "Reboot sideload" -> "Wait for an OTA package from this app"
                else -> "Userspace fastboot for logical partitions"
            }
            Destination(a.label, detail, preview = live == null) { act(a) }
        }
        return
    }
    val slots = section.title == "Samsung" && name == "Flash"
    val info = items.filterIsInstance<Item.Info>()
    if (info.isNotEmpty()) Panel("Device information") { ReadoutGrid(info.map { it.label to (device.info[it.label]?.takeIf { live != null } ?: "Not available") }) }
    val fields = items.filter { it is Item.Input || it is Item.FilePick }
    if (fields.isNotEmpty()) Panel(if (slots) "Firmware slots, ${fields.count { !vm.values[key(it)].isNullOrBlank() }} of ${fields.size} filled"
        else if (name == "Loaders") "Load order" else if (fields.any { it is Item.FilePick }) "Files and parameters" else "Parameters") {
        fields.forEach { item ->
            val k = key(item)
            if (item is Item.Input) OutlinedTextField(vm.values[k] ?: "", { vm.values[k] = it }, Modifier.fillMaxWidth(),
                label = { Text(item.label) }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace))
            else if (item is Item.FilePick) FileSelector(item.label, vm.values[k], { vm.values[k] = it },
                folder = item.folder,
                onUri = { u -> if (u == null) device.uris.remove(key(item)) else device.uris[key(item)] = u },
                badge = if (slots) item.label else if (name == "Loaders") "${fields.indexOf(item) + 1}" else null,
                hint = if (!slots) null else when (item.label) {
                    "BL" -> "Bootloader"
                    "AP" -> "System and recovery"
                    "CP" -> "Modem"
                    "CSC" -> "Region files, wipes data"
                    else -> "Region files, keeps data"
                })
        }
    }
    if (live == null && (name == "Shell" || name == "Logs")) {
        val typed = fields.firstOrNull()?.let { vm.values[key(it)] }.orEmpty()
        Console(if (name == "Logs") "logcat $typed" else typed)
    }
    val actions = items.filterIsInstance<Item.Action>()
    fun has(item: Item) = !vm.values[key(item)].isNullOrBlank()
    fun ready(action: String) = if (live != null && (device.busy ||
        (device.selected == null && !(live == "mtk" && action == "Connect")))) false else when (action) {
        "Write partition" -> fields.all { has(it) }
        "Erase partition", "Uninstall package", "Set active slot", "Send command", "Read partition",
        "Create logical partition", "Resize logical partition" -> fields.filterIsInstance<Item.Input>().all { has(it) }
        "Delete logical partition" -> has(fields.first())
        // The Download Agent, Preloader and auth files are optional when connecting; DA actions need no field.
        "Unlock bootloader", "Lock bootloader", "Connect", "Enter DA mode", "List partitions", "Shutdown" -> true
        else -> fields.isEmpty() || fields.any { has(it) }
    }
    val safe = actions.filter { !it.destructive }
    safe.forEachIndexed { i, a ->
        val run = { act(a) }
        val mod = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        if (i == 0) Button(run, mod, shape = MaterialTheme.shapes.small) { Text(if (live == null) "Preview: " + a.label else a.label) }
        else FilledTonalButton(run, mod, shape = MaterialTheme.shapes.small) { Text(if (live == null) "Preview: " + a.label else a.label) }
    }
    val risky = actions.filter { it.destructive }
    if (risky.isNotEmpty()) Panel("Changes device data") {
        if (risky.any { !ready(it.label) }) Text("Complete the required fields or files to enable.", style = MaterialTheme.typography.bodySmall)
        risky.forEach { a ->
            val name = section.title + ": " + a.label
            OutlinedButton({ if (live != null) act(a) else if (vm.confirmRisky) confirm(name) else vm.preview(name, true) },
                Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = ready(a.label), shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text(if (live == null) "Preview: " + a.label else a.label) }
        }
    }
    if (live != null) {
        if (name == "Shell" && device.history.isNotEmpty()) Panel("Command history") {
            val field = items.filterIsInstance<Item.Input>().first()
            device.history.distinct().take(5).forEach { c -> TextButton({ vm.values[key(field)] = c }) { Text(c) } }
        }
        if (device.connected && device.output.isNotBlank()) Panel("Output") {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(device.output.take(20_000), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            TextButton({ device.clear() }, enabled = !device.busy) { Text("Clear output") }
        }
    }
}

/** One compact row once a device is ready, so the tools get the screen. */
@Composable
private fun ConnectedCard(d: DeviceViewModel) = Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(d.info["Model"] ?: d.info["Product"] ?: "Device", style = MaterialTheme.typography.titleMedium)
            Text("Connected: " + d.selected.orEmpty(), style = MaterialTheme.typography.bodySmall)
        }
        TextButton({ d.picking = true }, enabled = !d.busy) { Text("Change") }
    }
    if (d.tool == "adb" && d.selected !in d.wirelessTargets) TextButton(
        { d.request("Enable TCP port 5555", true, emptyMap(), emptyMap()) }, enabled = !d.busy
    ) { Text("Enable wireless on port 5555") }
    if (d.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (d.busy && d.cancellable) TextButton({ d.cancel() }) { Text("Cancel") }
}

/** Hidden until asked for. Pairing is a one-time step, so Connect is the default. */
@Composable
private fun Wireless(d: DeviceViewModel) {
    var open by rememberSaveable { mutableStateOf(false) }
    var pairing by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf("") }
    var pairAddress by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    TextButton({ open = !open }) { Text(if (open) "Hide wireless" else "Connect over Wi-Fi") }
    if (!open) return
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        FilterChip(!pairing, { pairing = false }, { Text("Connect") })
        FilterChip(pairing, { pairing = true }, { Text("Pair new device") })
    }
    Text(if (pairing) "On the target: Wireless debugging, Pair device with pairing code. Keep that dialog open."
        else "Use the IP:port on the target's main Wireless debugging screen.", style = MaterialTheme.typography.bodySmall)
    if (pairing) {
        OutlinedTextField(pairAddress, { pairAddress = it }, Modifier.fillMaxWidth(), label = { Text("Pairing IP:port") }, singleLine = true)
        OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { Text("6-digit code") }, singleLine = true)
        Button({ d.pair(pairAddress, code) { code = ""; address = pairAddress.substringBeforeLast(':') + ":"; pairing = false } },
            enabled = !d.busy && pairAddress.isNotBlank() && code.isNotBlank()) { Text("Pair") }
    } else {
        OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text("IP:port") }, singleLine = true)
        Button({ d.connect(address) }, enabled = !d.busy && address.isNotBlank()) { Text("Connect") }
    }
}

@Composable
private fun DevicePanel(d: DeviceViewModel) {
    if (d.connected && !d.picking) ConnectedCard(d) else Panel("Connect a device") {
        d.devices.forEach { FilterChip(d.selected == it.serial, { d.select(it.serial) }, { Text(it.serial + ", " + it.state) }, enabled = !d.busy) }
        if (d.devices.isEmpty()) Text(if (d.tool == "mtk")
            "Plug in over USB OTG and tap Refresh, or tap Connect below first and it will wait for the device."
            else "Plug in over USB OTG, then tap Refresh.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Button({ d.refresh() }, enabled = !d.busy) { Text("Refresh") }
            if (d.busy && d.cancellable) TextButton({ d.cancel() }) { Text("Cancel") }
            if (d.connected) TextButton({ d.picking = false }) { Text("Done") }
        }
        if (d.tool == "adb") Wireless(d)
        if (d.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (d.output.isNotBlank()) Text(d.output.take(500), style = MaterialTheme.typography.bodySmall)
    }
    d.pending?.let { p ->
        AlertDialog({ d.pending = null },
            title = { Text(p.action + "?") },
            text = { Text("Device: ${p.label}\nCommand: ${p.tool} ${p.summary}\n\nThis can erase data or stop the device from booting.") },
            confirmButton = { TextButton({ d.confirm() }) { Text(p.action) } },
            dismissButton = { TextButton({ d.pending = null }) { Text("Cancel") } })
    }
}

@Composable
private fun Dashboard(vm: LionViewModel) {
    DashboardDevice(vm)
    Text("Service modes", style = MaterialTheme.typography.titleMedium)
    BoxWithConstraints {
        val columns = if (maxWidth < 340.dp || LocalDensity.current.fontScale > 1.3f) 1 else if (maxWidth < 600.dp) 2 else 3
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            (1..7).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    row.forEach { i ->
                        val title = sections[i].title
                        Surface({ vm.section = i }, Modifier.weight(1f).heightIn(min = 88.dp),
                            shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Column(Modifier.padding(12.dp)) {
                                Text(title, style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary)
                                Text(stages(title).joinToString(", ").ifEmpty { "Connection and permissions" },
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Panel("Recent activity") {
        if (vm.history.isEmpty()) Text("Nothing yet. Preview an action to see it here.")
        else {
            vm.history.take(3).forEach { LogRow(it) }
            TextButton({ vm.section = 8 }) { Text("View all") }
        }
    }
}

@Composable
private fun LogRow(op: Operation) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(op.time, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column {
        Text(op.name, style = MaterialTheme.typography.titleSmall)
        Text(if (op.risky) "Destructive action, preview only" else "Preview only",
            style = MaterialTheme.typography.bodySmall,
            color = if (op.risky) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Operations(vm: LionViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var riskyOnly by rememberSaveable { mutableStateOf(false) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search history") }, singleLine = true)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        FilterChip(!riskyOnly, { riskyOnly = false }, { Text("All") })
        FilterChip(riskyOnly, { riskyOnly = true }, { Text("Destructive") })
    }
    val shown = vm.history.filter { it.name.contains(query, ignoreCase = true) && (!riskyOnly || it.risky) }
    Panel("${shown.size} of ${vm.history.size} operations") {
        if (shown.isEmpty()) Text(if (vm.history.isEmpty()) "Preview an action to start the log." else "No matches. Change the search or filter.")
        shown.forEachIndexed { i, op ->
            if (i > 0) HorizontalDivider()
            LogRow(op)
        }
    }
    if (vm.history.isNotEmpty()) TextButton({ clearing = true }) { Text("Clear history") }
    if (clearing) AlertDialog({ clearing = false },
        title = { Text("Clear history?") },
        text = { Text("All logged previews will be removed.") },
        confirmButton = { TextButton({ vm.history.clear(); clearing = false }) { Text("Clear history") } },
        dismissButton = { TextButton({ clearing = false }) { Text("Cancel") } })
}

@Composable
private fun Settings(vm: LionViewModel) {
    var showLogs by remember { mutableStateOf(false) }
    Panel("USB") {
        Toggle("Ask for USB permission automatically", Settings.usbPermissionAutoRequest) {
            Settings.updateUsbPermissionAutoRequest(it)
        }
        Hint("Request access as soon as a supported device is plugged in, instead of waiting for you to tap Allow access.")
    }
    Panel("Device discovery") {
        Text("Wait for device", style = MaterialTheme.typography.titleSmall)
        Settings.timeoutOptions.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { min ->
                    FilterChip(selected = Settings.waitTimeoutMinutes == min,
                        onClick = { Settings.updateWaitTimeoutMinutes(min) },
                        label = { Text(if (min == 1) "1 min" else "$min min") })
                }
            }
        }
        Hint("How long Connect keeps waiting for a device to be plugged in.")
    }
    Panel("Logging") {
        Toggle("Record logs", Settings.loggerEnabled) { Settings.updateLoggerEnabled(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            OutlinedButton({ showLogs = true }) { Text("View logs") }
            TextButton({ Logger.clear() }) { Text("Clear logs") }
        }
        Hint("USB attach/detach, device access and commands are recorded here.")
    }
    Panel("Preferences") {
        Toggle("Dark theme", vm.dark) { vm.dark = it }
        Toggle("Confirm destructive actions", vm.confirmRisky) { vm.confirmRisky = it }
    }
    Panel("About") {
        ReadoutGrid(listOf("Version" to "0.1.0", "License" to "GPL-3.0-or-later"))
        Text("Open-source credits and third-party licenses are in THIRD_PARTY_LICENSES.md in the repository.",
            style = MaterialTheme.typography.bodySmall)
    }
    if (showLogs) LogsDialog(Logger.getLog(), onDismiss = { showLogs = false }, onClear = { Logger.clear() })
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Toggle(label: String, on: Boolean, set: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f)); Switch(on, set)
}
