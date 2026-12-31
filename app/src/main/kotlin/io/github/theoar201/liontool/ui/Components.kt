// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.theoar201.liontool.theme.Space

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) = OutlinedCard(
    Modifier.fillMaxWidth(), border = BorderStroke(Space.s / 8, MaterialTheme.colorScheme.outlineVariant)
) { Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s), content = content) }

@Composable
fun InfoRow(label: String, value: String = "Not available") = Row(Modifier.fillMaxWidth()) {
    Text(label, Modifier.weight(1f))
    Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun FileSelector(label: String, selected: String?, onPick: (String) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onPick(it.lastPathSegment?.substringAfterLast('/') ?: "Selected file") }
    }
    OutlinedButton({ picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
        Text(if (selected == null) "Choose $label" else "$label: $selected")
    }
}
