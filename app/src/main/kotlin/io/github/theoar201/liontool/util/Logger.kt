package io.github.theoar201.liontool.util

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Locale

object Logger {
    private val tag = "LionTool"
    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val logList = mutableListOf<String>()

    fun d(message: String) {
        val entry = "$dateFormat: $message"
        logList.add(entry)
        Log.d(tag, message)
    }

    fun i(message: String) {
        val entry = "$dateFormat: $message"
        logList.add(entry)
        Log.i(tag, message)
    }

    fun w(message: String) {
        val entry = "$dateFormat: $message"
        logList.add(entry)
        Log.w(tag, message)
    }

    fun e(message: String, throwable: Throwable? = null) {
        val entry = "$dateFormat: $message"
        logList.add(entry)
        Log.e(tag, message, throwable)
    }

    fun clear() {
        logList.clear()
    }

    fun getLog(): String = logList.joinToString("\n")
}
