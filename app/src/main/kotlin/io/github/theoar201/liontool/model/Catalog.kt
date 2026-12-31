// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.model

sealed interface Item {
    data class Info(val label: String) : Item
    data class Input(val label: String) : Item
    data class FilePick(val label: String) : Item
    data class Action(val label: String, val destructive: Boolean = false) : Item
}
data class Tab(val title: String, val items: List<Item>)
data class Section(val title: String, val tabs: List<Tab>)

private fun info(vararg s: String) = s.map { Item.Info(it) }
private fun files(vararg s: String) = s.map { Item.FilePick(it) }
private fun acts(vararg s: String) = s.map { Item.Action(it) }
private fun risky(vararg s: String) = s.map { Item.Action(it, true) }
private fun device(vararg extra: String) = Tab("Device", info("Connection", "Model", *extra))
private fun partitions() = Tab("Partitions", listOf(Item.Input("Partition name")) + files("Image") +
    acts("Read partition") + risky("Write partition", "Erase partition"))

val sections = listOf(
    Section("Dashboard", emptyList()),
    Section("Device manager", listOf(Tab("Devices", info("Connection", "USB permission", "Root") + acts("Scan for devices")))),
    Section("ADB", listOf(
        device("Android version"),
        Tab("Shell", listOf(Item.Input("Command")) + acts("Run command")),
        Tab("Apps", files("APK file") + Item.Input("Package name") + acts("Install app", "List packages") + risky("Uninstall package")),
        Tab("Files", files("Local file") + Item.Input("Remote path") + acts("Push file", "Pull file")),
        Tab("Logs", listOf(Item.Input("Logcat filter")) + acts("Start logcat", "Read properties")),
        Tab("Sideload", files("OTA package") + risky("Sideload package")),
        Tab("Tools", acts("Take screenshot") + risky("Enable TCP port 5555")),
        Tab("Reboot", acts("Reboot system", "Reboot recovery", "Reboot bootloader", "Reboot fastbootd", "Reboot sideload")))),
    Section("Fastboot", listOf(
        device("Bootloader", "Active slot"),
        partitions().let { t -> t.copy(items = t.items.filter { it != Item.Action("Read partition") }) },
        Tab("Firmware", files("Boot image") + acts("Boot image once")),
        Tab("Reboot", acts("Reboot system", "Reboot bootloader", "Reboot recovery", "Reboot fastbootd")),
        Tab("Lock state", risky("Unlock bootloader", "Lock bootloader")),
        Tab("Slots", listOf(Item.Input("Slot (a or b)")) + acts("Continue boot") + risky("Set active slot")),
        Tab("Logical", listOf(Item.Input("Partition name"), Item.Input("Size in bytes")) +
            risky("Create logical partition", "Resize logical partition", "Delete logical partition")),
        Tab("Console", listOf(Item.Input("Fastboot command")) + acts("Read all variables") + risky("Send command")))),
    Section("MediaTek", listOf(
        device("Chipset"),
        Tab("Boot", info("BROM", "Preloader") + files("Download Agent") + acts("Connect")),
        partitions(),
        Tab("Firmware", files("Scatter file") + risky("Flash firmware")))),
    Section("Qualcomm EDL", listOf(
        device("Sahara state"),
        Tab("Firehose", files("Programmer") + acts("Send programmer")),
        Tab("Storage", info("Storage type", "LUN") + acts("Read GPT")),
        partitions(),
        Tab("Firmware", files("rawprogram XML", "patch XML") + risky("Flash firmware")))),
    Section("Samsung", listOf(
        Tab("Download Mode", info("Connection", "Model", "Firmware") + acts("Detect device", "Read PIT") + files("PIT file")),
        Tab("Flash", files("BL", "AP", "CP", "CSC", "HOME_CSC") + risky("Flash firmware")))),
    Section("Unisoc", listOf(
        device("BootROM"),
        Tab("Loaders", files("FDL1", "FDL2") + acts("Send loaders")),
        partitions(),
        Tab("Firmware", files("PAC firmware") + risky("Flash firmware")))),
    Section("Operations", emptyList()),
    Section("Settings", emptyList()),
)
