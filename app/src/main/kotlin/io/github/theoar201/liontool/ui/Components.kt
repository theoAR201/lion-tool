// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.theoar201.liontool.theme.Space

@Composable
fun Panel(title: String? = null, content: @Composable ColumnScope.() -> Unit) = Surface(
    Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer
) {
    Column(Modifier.animateContentSize().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        content()
    }
}

/** Label above value, so long values wrap instead of squeezing the label. */
@Composable
fun Readout(label: String, value: String = "Not available", modifier: Modifier = Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleMedium)
}

@Composable
fun ReadoutGrid(items: List<Pair<String, String>>) = items.chunked(2).forEach { row ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        row.forEach { Readout(it.first, it.second, Modifier.weight(1f)) }
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
fun StatusChip(text: String) = Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Box(Modifier.size(Space.s).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** The connection sequence a protocol goes through. All stages are idle in this preview. */
@Composable
fun Stages(steps: List<String>) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
    steps.forEachIndexed { i, step ->
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)))
            Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun FileSelector(label: String, selected: String?, onPick: (String) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onPick(it.lastPathSegment?.substringAfterLast('/') ?: "Selected file") }
    }
    Surface({ picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(selected ?: "No file chosen", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (selected == null) "Choose" else "Change", color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge)
        }
    }
}
