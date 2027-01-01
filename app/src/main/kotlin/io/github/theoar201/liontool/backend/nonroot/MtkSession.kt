// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

/**
 * State of the MediaTek connection kept across operations.
 *
 * The Download Agent is a resident program: once uploaded it handles every following
 * command on the same USB link, the way SP Flash Tool, mtkclient and Penumbra's `antumbra`
 * keep one session open across several operations. [mode] is the current connection
 * stage (BROM, Preloader or DA), [daLoaded] says whether a Download Agent is running,
 * and [storage]/[partitions] are filled in after the DA starts.
 */
data class MtkInfo(
    val mode: String,
    val hwCode: Int?,
    val daLoaded: Boolean = false,
    val hwSubcode: Int? = null,
    val storage: String? = null,
    val partitions: Int? = null,
) {
    val hwCodeHex get() = hwCode?.let { "0x%04X".format(it) }
    val hwSubcodeHex get() = hwSubcode?.let { "0x%04X".format(it) }
}
