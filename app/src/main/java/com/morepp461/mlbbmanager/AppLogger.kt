package com.morepp461.mlbbmanager

import android.util.Log

/**
 * Centralized local diagnostics. Logs never leave the device.
 */
internal object AppLogger {
    private const val TAG = "MLBBManager"

    fun info(message: String) {
        Log.i(TAG, message)
    }

    fun error(message: String, throwable: Throwable) {
        Log.e(TAG, message, throwable)
    }
}
