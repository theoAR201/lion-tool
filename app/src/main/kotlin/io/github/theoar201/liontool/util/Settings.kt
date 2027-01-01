// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.util

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** User preferences, persisted to SharedPreferences and observable from Compose. */
object Settings {
    val timeoutOptions = listOf(1, 2, 5, 10, 30)

    private const val KEY_DARK = "dark"
    private const val KEY_CONFIRM_RISKY = "confirmRisky"
    private const val KEY_AUTO_PERMISSION = "usbPermissionAutoRequest"
    private const val KEY_LOGGER = "loggerEnabled"
    private const val KEY_WAIT_TIMEOUT = "waitTimeoutMinutes"

    private var prefs: SharedPreferences? = null

    var dark by mutableStateOf(true); private set
    var confirmRisky by mutableStateOf(true); private set
    var usbPermissionAutoRequest by mutableStateOf(true); private set
    var loggerEnabled by mutableStateOf(true); private set
    var waitTimeoutMinutes by mutableStateOf(10); private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("liontool", Context.MODE_PRIVATE)
        prefs = p
        dark = p.getBoolean(KEY_DARK, dark)
        confirmRisky = p.getBoolean(KEY_CONFIRM_RISKY, confirmRisky)
        usbPermissionAutoRequest = p.getBoolean(KEY_AUTO_PERMISSION, usbPermissionAutoRequest)
        loggerEnabled = p.getBoolean(KEY_LOGGER, loggerEnabled)
        waitTimeoutMinutes = p.getInt(KEY_WAIT_TIMEOUT, waitTimeoutMinutes).let {
            if (it in timeoutOptions) it else waitTimeoutMinutes
        }
    }

    fun updateDark(value: Boolean) {
        dark = value
        prefs?.edit()?.putBoolean(KEY_DARK, value)?.apply()
    }

    fun updateConfirmRisky(value: Boolean) {
        confirmRisky = value
        prefs?.edit()?.putBoolean(KEY_CONFIRM_RISKY, value)?.apply()
    }

    fun updateUsbPermissionAutoRequest(value: Boolean) {
        usbPermissionAutoRequest = value
        prefs?.edit()?.putBoolean(KEY_AUTO_PERMISSION, value)?.apply()
    }

    fun updateLoggerEnabled(value: Boolean) {
        loggerEnabled = value
        prefs?.edit()?.putBoolean(KEY_LOGGER, value)?.apply()
    }

    fun updateWaitTimeoutMinutes(value: Int) {
        waitTimeoutMinutes = value
        prefs?.edit()?.putInt(KEY_WAIT_TIMEOUT, value)?.apply()
    }
}
