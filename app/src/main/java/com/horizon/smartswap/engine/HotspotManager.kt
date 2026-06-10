package com.horizon.smartswap.engine

import android.content.Context
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log

/**
 * Manages Wi-Fi hotspot creation via the hidden API (works on Android 6–7).
 *
 * On Android 8+ the hidden setWifiApEnabled API was removed; creating a hotspot
 * requires TETHER_PRIVILEGED permission (system/carrier apps only).
 * For API 26+, both devices should connect to the same Wi-Fi network instead.
 */
object HotspotManager {
    private const val TAG = "HotspotManager"

    fun isHotspotSupported(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O

    @Suppress("DEPRECATION")
    fun startHotspot(context: Context, ssid: String, password: String): Boolean {
        if (!isHotspotSupported()) {
            Log.w(TAG, "Hotspot API unavailable on Android 8+. Use same Wi-Fi network instead.")
            return false
        }
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val cfg = WifiConfiguration().apply {
                SSID = ssid
                preSharedKey = password
                allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
            }
            wm.isWifiEnabled = false
            val m = wm.javaClass.getMethod("setWifiApEnabled", WifiConfiguration::class.java, Boolean::class.java)
            m.invoke(wm, cfg, true) as Boolean
        } catch (e: Exception) {
            Log.e(TAG, "startHotspot failed", e)
            false
        }
    }

    @Suppress("DEPRECATION")
    fun stopHotspot(context: Context): Boolean {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val m = wm.javaClass.getMethod("setWifiApEnabled", WifiConfiguration::class.java, Boolean::class.java)
            m.invoke(wm, null, false) as Boolean
        } catch (e: Exception) {
            Log.e(TAG, "stopHotspot failed", e)
            false
        }
    }
}
