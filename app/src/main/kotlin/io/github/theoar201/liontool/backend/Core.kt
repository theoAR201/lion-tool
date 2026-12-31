// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend

data class Result(val code: Int, val out: String, val err: String) {
    val ok get() = code == 0
    val text get() = listOf(out, err).filter { it.isNotBlank() }.joinToString("\n").trim()
}

fun quote(arg: String) = "'" + arg.replace("'", "'\\''") + "'"
