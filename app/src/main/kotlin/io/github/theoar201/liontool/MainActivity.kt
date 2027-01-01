// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.theoar201.liontool.ui.LionApp
import io.github.theoar201.liontool.util.Settings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.init(applicationContext)
        enableEdgeToEdge()
        setContent { LionApp() }
    }
}
