// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

/**
 * What "Connect" found on a MediaTek device: BROM or Preloader, plus its hardware code if BROM/Preloader answered.
 * Unlike ADB and Fastboot, which answer every command on a fresh connection, MediaTek's Download Agent is a
 * stateful session: once a DA is running, it stays resident and handles further commands on the same link, the
 * same way SP Flash Tool, mtkclient and Penumbra's `antumbra` keep one session open across several operations
 * rather than re-handshaking BROM each time. [daLoaded] records whether a user-supplied DA has been handed off
 * this session; see BACKENDS.md for why handing one off and the data-mode commands after it are not implemented yet.
 */
data class MtkInfo(val mode: String, val hwCode: Int?, val daLoaded: Boolean = false) {
    val hwCodeHex get() = hwCode?.let { "0x%04X".format(it) }
}
