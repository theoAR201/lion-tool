// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.theoar201.liontool.backend.nonroot

/**
 * JNI bindings for Penumbra (MediaTek BROM / Preloader / Download Agent protocol),
 * built into libpenumbra_da.so by the penumbra-android-build repository's CI.
 *
 * The native side exports these names and Rust shims forward them to the C bridge.
 */
object PenumbraNative {
    init {
        System.loadLibrary("penumbra_da")
    }

    external fun setCallbacks(host: PenumbraHost?): Int

    /** [da], [pl] and [auth] may be null. [outInfo] receives hw code, hw subcode, connection type. */
    external fun connect(da: ByteArray?, pl: ByteArray?, auth: ByteArray?, outInfo: IntArray): Int

    /** [out] receives storage kind (0 unknown, 1 eMMC, 2 UFS) and partition count. */
    external fun enterDaMode(out: IntArray): Int

    external fun getPartitions(): Array<PenumbraPartition>?

    external fun readPartition(name: String, handle: Long): Int
    external fun writePartition(name: String, size: Long, handle: Long): Int
    external fun erasePartition(name: String): Int
    external fun flashScatter(scatter: ByteArray): Int

    /** 0 normal, 1 fastboot, 2 meta, 3 test, 4 home screen. */
    external fun reboot(mode: Int): Int
    external fun shutdown(): Int
    external fun closeSession(): Int
    external fun reset(): Int
    external fun lastError(): String
    external fun version(): String
}
