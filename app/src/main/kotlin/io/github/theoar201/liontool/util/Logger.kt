// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.util

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Logger {
    private const val TAG = "LionTool"
    private const val MAX_LINES = 500
    private val format = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val lines = ArrayDeque<String>()
    /** Bumped on every change so Compose recomposes; log calls come from background threads. */
    private var version by mutableIntStateOf(0)

    private fun add(message: String) {
        if (!Settings.loggerEnabled) return
        synchronized(lines) {
            lines.addLast("${format.format(Date())}  $message")
            while (lines.size > MAX_LINES) lines.removeFirst()
        }
        version++
    }

    fun d(message: String) {
        add(message)
        Log.d(TAG, message)
    }

    fun i(message: String) {
        add(message)
        Log.i(TAG, message)
    }

    fun w(message: String) {
        add(message)
        Log.w(TAG, message)
    }

    fun e(message: String, throwable: Throwable? = null) {
        add(message)
        Log.e(TAG, message, throwable)
    }

    fun clear() {
        synchronized(lines) { lines.clear() }
        version++
    }

    fun getLog(): String {
        version
        return synchronized(lines) { lines.joinToString("\n") }
    }
}
