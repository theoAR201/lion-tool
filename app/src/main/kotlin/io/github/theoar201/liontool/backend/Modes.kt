// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend

/** What a USB device appears to be. [section] is the index of the screen that handles it. */
data class Mode(val label: String, val section: Int? = null)

/** ADB and Fastboot are told apart by interface; boot ROM and download modes by USB vendor and product ID. */
fun classify(vendor: Int, product: Int, adb: Boolean, fastboot: Boolean): Mode = when {
    fastboot -> Mode("Fastboot", 3)
    adb -> Mode("ADB", 2)
    vendor == 0x0E8D && product == 0x0003 -> Mode("MediaTek BROM", 4)
    vendor == 0x0E8D && product == 0x2000 -> Mode("MediaTek Preloader", 4)
    vendor == 0x05C6 && product == 0x9008 -> Mode("Qualcomm EDL (9008)", 5)
    vendor == 0x04E8 && product == 0x685D -> Mode("Samsung Download mode", 6)
    vendor == 0x1782 && product == 0x4D00 -> Mode("Unisoc download mode", 7)
    else -> Mode("Unrecognized mode")
}
