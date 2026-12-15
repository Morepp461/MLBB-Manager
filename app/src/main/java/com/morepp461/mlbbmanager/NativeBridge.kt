package com.morepp461.mlbbmanager

/**
 * JNI boundary for the Rust simulation core.
 * The library is packaged by the Android CI workflow for supported ABIs.
 */
object NativeBridge {
    val isAvailable: Boolean = runCatching {
        System.loadLibrary("mlbb_core")
        true
    }.getOrDefault(false)

    external fun simulateMatch(homeStrength: Int, awayStrength: Int, seed: Long): Int
}
