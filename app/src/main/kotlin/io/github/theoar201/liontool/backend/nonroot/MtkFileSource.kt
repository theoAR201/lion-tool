// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.InputStream

/**
 * Resolves image files named in a MediaTek scatter file.
 *
 * [spec] is either a folder picked through Android's folder picker (a tree URI, the scatter
 * .txt and the images live in it) or the path of a scatter file on local storage, in which
 * case images are looked up next to it.
 */
class MtkFileSource(private val context: Context, spec: String) {
    private val treeUri: Uri? = spec.takeIf { it.startsWith("content://") }?.let { Uri.parse(it) }
    private val scatterFile: File? = if (treeUri == null && spec.isNotBlank()) File(spec) else null
    private val baseDir: File? = scatterFile?.absoluteFile?.parentFile
    private var entries: Map<String, TreeEntry>? = null

    private data class TreeEntry(val documentId: String, val size: Long)

    private sealed interface Resolved {
        data class Local(val file: File) : Resolved
        data class Tree(val uri: Uri, val size: Long) : Resolved
    }

    private fun treeEntries(): Map<String, TreeEntry> {
        entries?.let { return it }
        val tree = treeUri ?: return emptyMap()
        val map = LinkedHashMap<String, TreeEntry>()
        runCatching {
            val root = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, root)
            context.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val size = if (c.isNull(2)) -1L else c.getLong(2)
                    map.putIfAbsent(name, TreeEntry(id, size))
                }
            }
        }
        entries = map
        return map
    }

    private fun treeLookup(name: String): TreeEntry? {
        val map = treeEntries()
        return map[name] ?: map.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    }

    private fun localFile(base: File, name: String): File? {
        val candidate = runCatching { File(base, name).canonicalFile }.getOrNull() ?: return null
        val root = runCatching { base.canonicalFile }.getOrNull() ?: return null
        return candidate.takeIf { it.path.startsWith(root.path + File.separator) }
    }

    private fun resolve(name: String): Resolved? {
        if (name.isBlank()) return null
        val base = baseDir
        if (base != null) {
            localFile(base, name)?.takeIf { it.isFile }?.let { return Resolved.Local(it) }
            localFile(base, File(name).name)?.takeIf { it.isFile }?.let { return Resolved.Local(it) }
            return null
        }
        val tree = treeUri ?: return null
        val entry = treeLookup(name) ?: treeLookup(File(name).name) ?: return null
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, entry.documentId)
        return Resolved.Tree(uri, entry.size)
    }

    /** Reads the scatter text. When [spec] is a folder, picks the scatter .txt inside it. */
    fun scatter(): ByteArray {
        val tree = treeUri
        if (tree != null) {
            val names = treeEntries().keys
            val name = names.firstOrNull { it.startsWith("scatter", true) && it.endsWith(".txt", true) }
                ?: names.firstOrNull { it.endsWith(".txt", true) }
                ?: error("No scatter .txt file found in the selected folder")
            val entry = treeLookup(name) ?: error("Cannot read $name")
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, entry.documentId)
            return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Cannot open $name")
        }
        val file = scatterFile ?: error("No scatter file selected")
        return file.readBytes()
    }

    fun sizeOf(name: String): Long = when (val r = resolve(name)) {
        is Resolved.Local -> r.file.length()
        is Resolved.Tree -> if (r.size >= 0) r.size else countBytes(r.uri)
        null -> -1L
    }

    fun openRead(name: String): InputStream? = when (val r = resolve(name)) {
        is Resolved.Local -> runCatching { r.file.inputStream() }.getOrNull()
        is Resolved.Tree -> runCatching { context.contentResolver.openInputStream(r.uri) }.getOrNull()
        null -> null
    }

    private fun countBytes(uri: Uri): Long = runCatching {
        context.contentResolver.openInputStream(uri)?.use { s ->
            var total = 0L
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = s.read(buf)
                if (n <= 0) break
                total += n
            }
            total
        } ?: -1L
    }.getOrDefault(-1L)
}
