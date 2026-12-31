// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.theoar201.liontool.model.*
import io.github.theoar201.liontool.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LionApp(vm: LionViewModel = viewModel()) = LionTheme(vm.dark) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    BackHandler(vm.section != 0) { vm.section = 0 }
    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }
    ModalNavigationDrawer(drawerState = drawer, drawerContent = {
        ModalDrawerSheet {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(Space.s)) {
                sections.forEachIndexed { i, s ->
                    NavigationDrawerItem({ Text(s.title) }, vm.section == i, { vm.section = i; scope.launch { drawer.close() } })
                }
            }
        }
    }) {
        Scaffold(topBar = {
            TopAppBar({ Text(sections[vm.section].title) }, navigationIcon = {
                IconButton({ scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Open navigation") }
            })
        }) { pad ->
            AnimatedContent(vm.section, Modifier.padding(pad).fillMaxSize(), label = "section") { index ->
                val section = sections[index]
                val tab = vm.tabs[index] ?: 0
                Column {
                    if (section.tabs.size > 1) ScrollableTabRow(tab) {
                        section.tabs.forEachIndexed { i, t -> Tab(tab == i, { vm.tabs[index] = i }, text = { Text(t.title) }) }
                    }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.m),
                        verticalArrangement = Arrangement.spacedBy(Space.m)) {
                        when (section.title) {
                            "Dashboard" -> Dashboard(vm)
                            "Operations" -> Operations(vm)
                            "Settings" -> Settings(vm)
                            else -> {
                                Text("Preview only. No device is connected and nothing is sent.")
                                Panel {
                                    section.tabs[tab].items.forEach { item ->
                                        val key = "$index/$tab/" + item.toString()
                                        when (item) {
                                            is Item.Info -> InfoRow(item.label)
                                            is Item.Input -> OutlinedTextField(vm.values[key] ?: "", { vm.values[key] = it },
                                                Modifier.fillMaxWidth(), label = { Text(item.label) }, singleLine = true)
                                            is Item.FilePick -> FileSelector(item.label, vm.values[key]) { vm.values[key] = it }
                                            is Item.Action -> {
                                                // Actions stay disabled until the fields and files on this tab are filled.
                                                val ready = !item.destructive || section.tabs[tab].items
                                                    .filter { it is Item.FilePick || it is Item.Input }
                                                    .any { !vm.values["$index/$tab/" + it.toString()].isNullOrBlank() }
                                                Button({
                                                    val name = section.title + ": " + item.label
                                                    if (item.destructive && vm.confirmRisky) pending = name else vm.preview(name)
                                                }, Modifier.fillMaxWidth(), enabled = ready) { Text("Preview: " + item.label) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    pending?.let { name ->
        AlertDialog({ pending = null },
            title = { Text("Preview this operation?") },
            text = { Text("$name can destroy data on a real device. This preview changes nothing.") },
            confirmButton = { TextButton({ vm.preview(name); pending = null }) { Text("Add preview") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } })
    }
}

@Composable
private fun Dashboard(vm: LionViewModel) {
    Panel {
        Text("No device connected", style = MaterialTheme.typography.headlineSmall)
        InfoRow("Model"); InfoRow("Root access", "Not checked")
    }
    Text("Tools", style = MaterialTheme.typography.titleMedium)
    sections.forEachIndexed { i, s ->
        if (i in 1..7) OutlinedButton({ vm.section = i }, Modifier.fillMaxWidth()) { Text("Open " + s.title) }
    }
    Text("Recent activity", style = MaterialTheme.typography.titleMedium)
    Panel { if (vm.history.isEmpty()) Text("Nothing yet. Preview an action to see it here.") else vm.history.take(3).forEach { Text(it) } }
}

@Composable
private fun Operations(vm: LionViewModel) {
    var query by remember { mutableStateOf("") }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search history") }, singleLine = true)
    val shown = vm.history.filter { it.contains(query, ignoreCase = true) }
    if (shown.isEmpty()) Text("No matching operations.")
    shown.forEach { Panel { Text(it); Text("Preview only, not executed", style = MaterialTheme.typography.bodySmall) } }
    if (vm.history.isNotEmpty()) TextButton({ vm.history.clear() }) { Text("Clear history") }
}

@Composable
private fun Settings(vm: LionViewModel) {
    Panel {
        Toggle("Dark theme", vm.dark) { vm.dark = it }
        Toggle("Confirm destructive actions", vm.confirmRisky) { vm.confirmRisky = it }
    }
    Panel { InfoRow("Version", "0.1.0"); InfoRow("License", "GPL-3.0-or-later") }
}

@Composable
private fun Toggle(label: String, on: Boolean, set: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f)); Switch(on, set)
}
