// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import io.github.rhythmcache.fastboot.*
import java.io.File
import kotlinx.coroutines.*

/** Runs [abort] as soon as the caller is cancelled, to unblock a thread stuck in blocking I/O. */
suspend fun <T> abortOnCancel(abort: () -> Unit, block: suspend () -> T): T = coroutineScope {
    var finished = false
    val watcher = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
        try { awaitCancellation() } finally { if (!finished) runCatching(abort) }
    }
    try { block().also { finished = true } } finally { watcher.cancel() }
}

/** Runs one command from [io.github.theoar201.liontool.backend.fastbootArgs] exactly once. */
suspend fun fastbootOp(transport: FastbootTransport, args: List<String>, log: (String) -> Unit) {
    val connection = FastbootConnection(transport)
    FastbootClient(connection).use { c ->
        when (args[0]) {
            "flash" -> c.flash(args[1], File(args[2]), onInfo = log)
            "erase" -> c.erase(args[1], log)
            "boot" -> c.boot(File(args[1]), onInfo = log)
            "reboot" -> c.reboot(args.getOrNull(1)?.let { t -> FastbootClient.RebootTarget.entries.first { it.wire == t } }
                ?: FastbootClient.RebootTarget.SYSTEM, log)
            "flashing" -> connection.rawCommand("flashing ${args[1]}", onInfo = log)
            "continue" -> c.continueBoot(log)
            "set_active" -> c.setActive(args[1], log)
            "create" -> c.createLogicalPartition(args[1], args[2].toLong())
            "resize" -> c.resizeLogicalPartition(args[1], args[2].toLong())
            "delete" -> c.deleteLogicalPartition(args[1])
            "getvars" -> c.getAllVars().forEach { (k, v) -> log("$k: $v") }
            "raw" -> c.rawCommand(args[1], log).response.let { if (it.isNotBlank()) log(it) }
            else -> throw IllegalArgumentException("${args[0]} is not supported")
        }
    }
}
