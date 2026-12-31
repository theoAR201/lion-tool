// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel

/** In-memory preview state only. Nothing here touches a device. */
class LionViewModel : ViewModel() {
    var section by mutableIntStateOf(0)
    var dark by mutableStateOf(true)
    var confirmRisky by mutableStateOf(true)
    val tabs = mutableStateMapOf<Int, Int>()
    val values = mutableStateMapOf<String, String>()
    val history = mutableStateListOf<String>()
    fun preview(action: String) = history.add(0, action)
}
