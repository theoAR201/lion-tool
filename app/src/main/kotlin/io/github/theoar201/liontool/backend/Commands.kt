// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend

data class Device(val serial: String, val state: String)

private fun need(value: String, pattern: String, what: String): String {
    require(Regex(pattern).matches(value)) { "Enter a valid $what" }
    return value
}
private fun partition(v: String) = need(v, "[A-Za-z0-9_-]{1,64}", "partition name")
private fun pkg(v: String) = need(v, """[A-Za-z]\w*(\.\w+)+""", "package name")
private fun text(v: String, what: String) = v.also { require(it.isNotBlank()) { "Enter a $what" } }

private fun size(v: String) = need(v.trim(), "[0-9]{1,18}", "size in bytes")

/** Turns CLI-style "getvar product" into the wire form "getvar:product". Others, such as "oem x", pass as typed. */
private fun wire(command: String): String {
    val words = command.trim().removePrefix("fastboot ").trim()
    val name = words.substringBefore(' ')
    return if (name in listOf("getvar", "erase", "set_active") && ' ' in words) "$name:${words.substringAfter(' ').trim()}" else words
}

/** Arguments after `-s SERIAL`. [input] maps a field label to its text or local file path. */
fun adbArgs(action: String, input: (String) -> String, pullDir: String): List<String> = when (action) {
    "Run command" -> listOf("shell", text(input("Command"), "command"))
    "Install app" -> listOf("install", "-r", text(input("APK file"), "APK file"))
    "List packages" -> listOf("shell", "pm", "list", "packages")
    "Uninstall package" -> listOf("uninstall", pkg(input("Package name")))
    "Push file" -> listOf("push", text(input("Local file"), "local file"), text(input("Remote path"), "remote path"))
    "Pull file" -> listOf("pull", text(input("Remote path"), "remote path"), pullDir)
    "Start logcat" -> listOf("logcat", "-d", "-t", "500") +
        input("Logcat filter").split(' ').filter { it.isNotBlank() }.let { if (it.isEmpty()) it else it + "*:S" }
    "Read properties" -> listOf("shell", "getprop")
    "Reboot system" -> listOf("reboot")
    "Reboot recovery" -> listOf("reboot", "recovery")
    "Reboot bootloader" -> listOf("reboot", "bootloader")
    "Reboot fastbootd" -> listOf("reboot", "fastboot")
    "Reboot sideload" -> listOf("reboot", "sideload")
    "Sideload package" -> listOf("sideload", text(input("OTA package"), "OTA package"))
    "Enable TCP port 5555" -> listOf("tcpip", "5555")
    else -> throw IllegalArgumentException("$action is not supported")
}

/** Arguments for the MediaTek screen. [input] maps a field label to its text or local file path, as in [adbArgs].
 *  Building the argument list validates its inputs even for actions the backend does not execute yet (see
 *  BACKENDS.md), so a bad partition name or missing file is still caught before anything is attempted. */
fun mtkArgs(action: String, input: (String) -> String): List<String> = when (action) {
    "Connect" -> listOfNotNull("connect", input("Download Agent").takeIf { it.isNotBlank() })
    "Read partition" -> listOf("read", partition(input("Partition name")))
    "Write partition" -> listOf("write", partition(input("Partition name")), text(input("Image"), "image file"))
    "Erase partition" -> listOf("erase", partition(input("Partition name")))
    "Flash firmware" -> listOf("flash", text(input("Scatter file"), "scatter file"))
    else -> throw IllegalArgumentException("$action is not supported")
}

fun fastbootArgs(action: String, input: (String) -> String): List<String> = when (action) {
    "Write partition" -> listOf("flash", partition(input("Partition name")), text(input("Image"), "image file"))
    "Erase partition" -> listOf("erase", partition(input("Partition name")))
    "Boot image once" -> listOf("boot", text(input("Boot image"), "boot image"))
    "Reboot system" -> listOf("reboot")
    "Reboot bootloader" -> listOf("reboot", "bootloader")
    "Reboot recovery" -> listOf("reboot", "recovery")
    "Reboot fastbootd" -> listOf("reboot", "fastboot")
    "Unlock bootloader" -> listOf("flashing", "unlock")
    "Lock bootloader" -> listOf("flashing", "lock")
    "Continue boot" -> listOf("continue")
    "Set active slot" -> listOf("set_active", need(input("Slot (a or b)").trim().lowercase(), "[ab]", "slot, a or b"))
    "Create logical partition" -> listOf("create", partition(input("Partition name")), size(input("Size in bytes")))
    "Resize logical partition" -> listOf("resize", partition(input("Partition name")), size(input("Size in bytes")))
    "Delete logical partition" -> listOf("delete", partition(input("Partition name")))
    "Read all variables" -> listOf("getvars")
    "Send command" -> listOf("raw", wire(text(input("Fastboot command"), "command")))
    else -> throw IllegalArgumentException("$action is not supported")
}
