// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

import java.nio.ByteBuffer

/**
 * Callback surface used by the native Penumbra bridge (libpenumbra_da.so).
 * Penumbra's MediaTek protocol runs inside Rust and calls back here for USB transfers,
 * file reads/writes and progress updates. The JNI side caches the method IDs of this
 * class by name and signature, so do not rename these methods or change their types.
 */
open class PenumbraHost {
    open fun open(): Int = 0
    open fun close(): Int = 0

    /** Fill [len] bytes from the device into [buf]; returns bytes read or -1 on error. */
    open fun readExact(buf: ByteBuffer, len: Int): Int = -1

    /** Send [len] bytes from [buf] to the device; returns 0 on success or -1 on error. */
    open fun writeAll(buf: ByteBuffer, len: Int): Int = -1

    open fun flush(): Int = 0
    open fun setTimeout(ms: Long): Int = 0
    open fun getTimeout(): Long = 1000L

    /** 0 = BROM, 1 = Preloader, 2 = DA. */
    open fun getConnectionType(): Int = 0
    open fun setConnectionType(type: Int): Int = 0

    open fun ctrlOut(type: Int, request: Int, value: Int, index: Int, data: ByteBuffer?, len: Int): Int = -1
    open fun ctrlIn(type: Int, request: Int, value: Int, index: Int, buf: ByteBuffer, len: Int): Int = -1
    open fun getBaudrate(): Int = 115200
    open fun getPortName(): String = "mtk-usb"
    open fun reenumerate(vid: Int, pid: Int): Int = 0

    open fun progress(current: Long, total: Long) {}

    /** Open an image the scatter file refers to; returns a handle or -1. */
    open fun openRead(name: String): Long = -1L
    open fun fileSize(handle: Long): Long = -1L
    open fun readChunk(handle: Long, buf: ByteBuffer, len: Int): Int = -1
    open fun closeRead(handle: Long): Int = 0

    /** Open an output file for DA readback; returns a handle or -1. */
    open fun openWrite(name: String): Long = -1L
    open fun writeChunk(handle: Long, buf: ByteBuffer, len: Int): Int = -1
    open fun closeWrite(handle: Long): Int = 0
}
