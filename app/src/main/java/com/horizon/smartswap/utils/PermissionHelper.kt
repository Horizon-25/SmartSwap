package com.horizon.smartswap.utils

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

object PermissionHelper {
    const val REQUEST_CODE = 1001

    // Stored so TransferActivity can forward onRequestPermissionsResult here
    private var pendingCallback: (() -> Unit)? = null

    fun requestStoragePermissions(activity: Activity, onGranted: () -> Unit) {
        val needed = mutableListOf<String>()

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            addIfMissing(activity, Manifest.permission.WRITE_EXTERNAL_STORAGE, needed)
        }
        addIfMissing(activity, Manifest.permission.READ_EXTERNAL_STORAGE, needed)
        addIfMissing(activity, Manifest.permission.READ_CONTACTS, needed)
        addIfMissing(activity, Manifest.permission.READ_CALL_LOG, needed)
        addIfMissing(activity, Manifest.permission.READ_SMS, needed)
        addIfMissing(activity, Manifest.permission.CAMERA, needed)

        if (needed.isEmpty()) {
            // All already granted — fire immediately
            onGranted()
        } else {
            // Store callback and wait for the result
            pendingCallback = onGranted
            ActivityCompat.requestPermissions(activity, needed.toTypedArray(), REQUEST_CODE)
        }
    }

    // Call this from TransferActivity.onRequestPermissionsResult()
    fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        if (requestCode != REQUEST_CODE) return
        // Fire onGranted regardless of deny — app degrades gracefully for
        // missing permissions rather than being completely blocked
        pendingCallback?.invoke()
        pendingCallback = null
    }

    private fun addIfMissing(activity: Activity, permission: String, list: MutableList<String>) {
        if (ContextCompat.checkSelfPermission(activity, permission) != PackageManager.PERMISSION_GRANTED)
            list.add(permission)
    }
}