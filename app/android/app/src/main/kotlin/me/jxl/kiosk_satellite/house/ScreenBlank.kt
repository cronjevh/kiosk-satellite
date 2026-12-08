package me.jxl.kiosk_satellite.house

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import me.jxl.kiosk_satellite.KioskAdminReceiver
import me.jxl.kiosk_satellite.KioskLock

/**
 * Blank the panel via DevicePolicyManager.lockNow — the same path Kiosk Satellite
 * uses when it is device owner / device admin.
 */
object ScreenBlank {
    private const val TAG = "ScreenBlank"

    fun lockNow(context: Context): Boolean = try {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, KioskAdminReceiver::class.java)
        if (!dpm.isAdminActive(admin) && !dpm.isDeviceOwnerApp(context.packageName)) {
            Log.w(TAG, "not device admin/owner; cannot lockNow")
            return false
        }
        KioskLock.noteAppScreenOff()
        dpm.lockNow()
        true
    } catch (e: Exception) {
        Log.w(TAG, "lockNow failed: $e")
        false
    }
}
