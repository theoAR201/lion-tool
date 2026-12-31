// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend

data class Device(val serial: String, val state: String)

fun parseDevices(text: String) = text.lines().mapNotNull {
    Regex("""^([A-Za-z0-9._:-]+)\s+(device|unauthorized|offline|recovery|sideload|fastboot|fastbootd|no permissions.*)$""")
        .find(it.trim())?.destructured?.let { (s, state) -> Device(s, state) }
}

fun parseVars(text: String): Map<String, String> = text.lines().mapNotNull {
    val line = it.removePrefix("(bootloader) ").trim()
    val i = line.lastIndexOf(':')
    if (i <= 0 || line.startsWith("Finished")) null else line.take(i).trim() to line.drop(i + 1).trim()
}.toMap()

private fun need(value: String, pattern: String, what: String): String {
    require(Regex(pattern).matches(value)) { "Enter a valid $what" }
    return value
}
private fun partition(v: String) = need(v, "[A-Za-z0-9_-]{1,64}", "partition name")
private fun pkg(v: String) = need(v, """[A-Za-z]\w*(\.\w+)+""", "package name")
private fun text(v: String, what: String) = v.also { require(it.isNotBlank()) { "Enter a $what" } }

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
    else -> throw IllegalArgumentException("$action is not supported")
}

fun fastbootArgs(action: String, input: (String) -> String): List<String> = when (action) {
    "Write partition" -> listOf("flash", partition(input("Partition name")), text(input("Image"), "image file"))
    "Erase partition" -> listOf("erase", partition(input("Partition name")))
    "Boot image once" -> listOf("boot", text(input("Boot image"), "boot image"))
    "Flash firmware" -> listOf("update", text(input("Firmware package"), "firmware package"))
    "Reboot system" -> listOf("reboot")
    "Reboot bootloader" -> listOf("reboot", "bootloader")
    "Reboot recovery" -> listOf("reboot", "recovery")
    "Reboot fastbootd" -> listOf("reboot", "fastboot")
    "Unlock bootloader" -> listOf("flashing", "unlock")
    "Lock bootloader" -> listOf("flashing", "lock")
    else -> throw IllegalArgumentException("$action is not supported")
}
