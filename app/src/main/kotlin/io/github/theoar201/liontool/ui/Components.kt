// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 theoAR201
package io.github.theoar201.liontool.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.provider.OpenableColumns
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
fun ReadoutGrid(items: List<Pair<String, String>>) = items.chunked(if (LocalDensity.current.fontScale > 1.3f) 1 else 2).forEach { row ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        row.forEach { Readout(it.first, it.second, Modifier.weight(1f)) }
        if (row.size == 1 && LocalDensity.current.fontScale <= 1.3f) Spacer(Modifier.weight(1f))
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

/** The connection sequence a protocol goes through. All stages are shown idle. */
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
fun FileSelector(label: String, selected: String?, onPick: (String) -> Unit, badge: String? = null, hint: String? = null,
    folder: Boolean = false, onUri: (android.net.Uri?) -> Unit = {}) {
    val context = LocalContext.current
    val chosen = selected?.takeIf { it.isNotBlank() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val name = runCatching {
                context.contentResolver.query(it, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull()
            onPick(name ?: "Selected file")
            onUri(it)
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = runCatching {
                android.provider.DocumentsContract.getTreeDocumentId(it).substringAfter(':').substringAfterLast('/')
            }.getOrNull()?.ifBlank { null }
            onPick(name ?: "Selected folder")
            onUri(it)
        }
    }
    Surface({ if (folder) folderPicker.launch(null) else picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            badge?.let {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(it, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(chosen ?: hint ?: if (folder) "No folder chosen" else "No file chosen", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (chosen != null) TextButton({ onPick(""); onUri(null) }) { Text("Clear") }
            else Text("Choose", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Terminal-style area for shell and log tabs. It only echoes what was typed. */
@Composable
fun Console(prompt: String) = Surface(Modifier.fillMaxWidth().heightIn(min = 180.dp), shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text("$ $prompt", fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
        Text("No output. Nothing runs in this preview.", fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A reboot target: where the device goes, shown as one tappable row. */
@Composable
fun Destination(title: String, detail: String, preview: Boolean, onClick: () -> Unit) = Surface(onClick, Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
    Row(Modifier.heightIn(min = 72.dp).padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        if (preview) Text("Preview", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun EmptyState(title: String, body: String) = Column(Modifier.fillMaxWidth().padding(vertical = Space.l),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s)) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}
