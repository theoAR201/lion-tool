// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Space { val xs = 4.dp; val s = 8.dp; val m = 16.dp; val l = 24.dp }

private val Dark = darkColorScheme(
    primary = Color(0xFFE9B44C), onPrimary = Color(0xFF261A00),
    primaryContainer = Color(0xFF453614), onPrimaryContainer = Color(0xFFFFDF9E),
    secondary = Color(0xFFD5C4A1), tertiary = Color(0xFFB4BCC8),
    secondaryContainer = Color(0xFF2D3440), onSecondaryContainer = Color(0xFFE6E9EF),
    background = Color(0xFF111418), surface = Color(0xFF111418),
    surfaceContainerLow = Color(0xFF181C22), surfaceContainer = Color(0xFF1C2128),
    surfaceContainerHigh = Color(0xFF252B34), surfaceContainerHighest = Color(0xFF2D3440),
    onSurface = Color(0xFFEDEFF3), onSurfaceVariant = Color(0xFFB4BCC8),
    outline = Color(0xFF7C8695), outlineVariant = Color(0xFF353D49), error = Color(0xFFFF8A7A),
)
private val Light = lightColorScheme(
    primary = Color(0xFF735000), primaryContainer = Color(0xFFFFDF9E), onPrimaryContainer = Color(0xFF261A00),
    secondary = Color(0xFF6A5D3F), tertiary = Color(0xFF454D59),
    secondaryContainer = Color(0xFFE7E2D8), onSecondaryContainer = Color(0xFF1C1B17),
    background = Color(0xFFF8F9FB), surface = Color(0xFFF8F9FB),
    surfaceContainerLow = Color(0xFFF1F3F6), surfaceContainer = Color(0xFFEBEEF2),
    surfaceContainerHigh = Color(0xFFE2E6EC), surfaceContainerHighest = Color(0xFFD9DEE5),
    onSurface = Color(0xFF181C22), onSurfaceVariant = Color(0xFF454D59), outlineVariant = Color(0xFFC3C9D2),
)

private val base = Typography()
private val Type = base.copy(
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(lineHeight = 24.sp),
    bodySmall = base.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun LionTheme(dark: Boolean, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (dark) Dark else Light, typography = Type,
    shapes = Shapes(small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(10.dp)), content = content)
