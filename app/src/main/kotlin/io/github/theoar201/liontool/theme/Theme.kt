// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object Space { val s = 8.dp; val m = 16.dp }

private val Dark = darkColorScheme(
    primary = Color(0xFFE8B04B), onPrimary = Color(0xFF2A1C00),
    background = Color(0xFF14181D), surface = Color(0xFF14181D),
    surfaceVariant = Color(0xFF1E242C), outlineVariant = Color(0xFF323B46),
)
private val Light = lightColorScheme(primary = Color(0xFF7A5200))

@Composable
fun LionTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
