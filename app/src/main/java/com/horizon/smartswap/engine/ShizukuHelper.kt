package com.horizon.smartswap.engine

import android.content.pm.PackageManager
import android.os.Build
import rikka.shizuku.Shizuku

object ShizukuHelper {

    /**
     * Checks if the Shizuku service is running and reachable.
     * Returns false on devices below API 24 (Shizuku not supported).
     */
    fun isAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        return try {
            Shizuku.pingBinder()
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Checks if our app has been granted Shizuku permission.
     */
    fun hasPermission(): Boolean {
        if (!isAvailable()) return false
        return if (Shizuku.isPreV11() || Shizuku.getVersion() < 11) {
            false
        } else {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Requests Shizuku permission (only call when hasPermission() is false).
     * @param requestCode to identify the result in the listener.
     */
    fun requestPermission(requestCode: Int = 1234) {
        if (isAvailable() && !hasPermission()) {
            Shizuku.requestPermission(requestCode)
        }
    }

    // The shell‑execution method is removed for now because `Shizuku.newProcess`
    // is private in this API version. When you need to run shell commands,
    // you can use ShizukuBinder. For the current backup logic, only the
    // permission check is required.
}{