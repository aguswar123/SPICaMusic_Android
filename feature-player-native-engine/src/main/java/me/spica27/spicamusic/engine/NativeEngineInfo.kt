// SPDX-License-Identifier: GPL-3.0-only
package me.spica27.spicamusic.engine

/** Reports the native libraries of the C++ engine. Not used by playback yet. */
object NativeEngineInfo {
    /** Returns null if the native library cannot be loaded. */
    fun describe(): String? =
        try {
            System.loadLibrary("spica_engine")
            nativeDescribe()
        } catch (_: UnsatisfiedLinkError) {
            null
        }

    private external fun nativeDescribe(): String
}
