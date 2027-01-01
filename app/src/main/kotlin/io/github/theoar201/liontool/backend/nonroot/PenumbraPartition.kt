// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

/** One partition reported by the MediaTek DA. [kind]: 0 eMMC, 1 UFS, 2 unknown. */
data class PenumbraPartition(val name: String, val address: Long, val size: Long, val kind: Int) {
    val kindName: String get() = when (kind) {
        0 -> "eMMC"
        1 -> "UFS"
        else -> "Unknown"
    }
}
