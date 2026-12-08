package me.jxl.kiosk_satellite.remote

import android.view.InputDevice
import android.view.KeyEvent

/**
 * Generic HID remote matcher. Separable from house-specific entity ids.
 * Matches vendor/product and/or kernel name; ignores virtual devices.
 */
data class HidRemoteSpec(
    val vendorId: Int,
    val productId: Int,
    val names: List<String> = emptyList(),
) {
    fun matches(device: InputDevice?): Boolean {
        if (device == null || device.isVirtual) return false
        if (device.vendorId == vendorId && device.productId == productId) return true
        val name = device.name ?: return false
        return names.any { name.equals(it, ignoreCase = true) }
    }

    fun matches(event: KeyEvent): Boolean = matches(event.device)
}
