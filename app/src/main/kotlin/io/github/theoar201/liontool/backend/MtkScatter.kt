// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend

/** One partition entry from a MediaTek scatter file. [file] is the image path the entry declares, relative to the
 *  scatter file's own folder; it may be blank for entries with no backing image (e.g. "DUMMY" placeholders). */
data class ScatterPartition(val name: String, val file: String, val linearStart: Long, val physicalStart: Long,
    val sizeHint: Long, val isDownload: Boolean)

class ScatterException(message: String) : Exception(message)

/** Parses the classic MediaTek "general" scatter file format (TXT/YAML-like, one block per partition):
 * ```
 * - partition_index: SYS8
 *   partition_name: boot
 *   file_name: boot.img
 *   is_download: true
 *   type: NORMAL_ROM
 *   linear_start_addr: 0x4A0000
 *   physical_start_addr: 0x4A0000
 *   partition_size: 0x4000000
 * ```
 * This is plain text, not an executable format: no code from a scatter file is ever run, only read as data. */
fun parseScatter(text: String): List<ScatterPartition> {
    val blocks = text.split(Regex("(?m)^- ")).drop(1)
        // Real files open with a "- general:" block that describes the chip, not a partition.
        .filter { it.startsWith("partition_index:") }
    if (blocks.isEmpty()) throw ScatterException("No partitions found. Is this a MediaTek scatter file?")
    fun field(block: String, key: String): String? =
        Regex("(?m)^[ \\t]*$key:[ \\t]*(.*?)[ \\t\\r]*$").find(block)?.groupValues?.get(1)?.trim()
    fun hex(v: String?): Long = v?.removePrefix("0x")?.removePrefix("0X")?.toLongOrNull(16) ?: 0L
    return blocks.map { block ->
        val name = field(block, "partition_name") ?: throw ScatterException("Entry with no partition_name")
        ScatterPartition(
            name = name,
            file = field(block, "file_name").orEmpty(),
            linearStart = hex(field(block, "linear_start_addr")),
            physicalStart = hex(field(block, "physical_start_addr")),
            sizeHint = hex(field(block, "partition_size")),
            isDownload = field(block, "is_download")?.equals("true", ignoreCase = true) ?: false,
        )
    }
}

/** Entries actually worth flashing: declared for download, with a real image file attached. */
fun flashable(entries: List<ScatterPartition>) = entries.filter { it.isDownload && it.file.isNotBlank() }
