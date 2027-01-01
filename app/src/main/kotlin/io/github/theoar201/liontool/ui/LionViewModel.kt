// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import io.github.theoar201.liontool.util.Settings

data class Operation(val name: String, val time: String, val risky: Boolean)

/** In-memory preview state only. Nothing here touches a device. */
class LionViewModel : ViewModel() {
    var section by mutableIntStateOf(0)
    var dark: Boolean
        get() = Settings.dark
        set(value) = Settings.updateDark(value)
    var confirmRisky: Boolean
        get() = Settings.confirmRisky
        set(value) = Settings.updateConfirmRisky(value)
    val tabs = mutableStateMapOf<Int, Int>()
    val values = mutableStateMapOf<String, String>()
    val history = mutableStateListOf<Operation>()
    var notice by mutableStateOf<String?>(null)
    /** Details read from USB devices, by device name. */
    val details = mutableStateMapOf<String, Map<String, String>>()
    var reading by mutableStateOf(false)
    var readError by mutableStateOf("")
    var showLogs by mutableStateOf(false)

    fun preview(action: String, risky: Boolean = false) {
        val time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
        history.add(0, Operation(action, time, risky))
        notice = action
    }
}
