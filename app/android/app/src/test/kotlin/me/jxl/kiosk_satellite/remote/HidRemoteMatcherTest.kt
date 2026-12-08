package me.jxl.kiosk_satellite.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HidRemoteMatcherTest {
    @Test
    fun keyMapVoiceIsSearch() {
        assertEquals(HidAction.VOICE, HidKeyMap.DEFAULT[android.view.KeyEvent.KEYCODE_SEARCH])
    }

    @Test
    fun scanMuteMapped() {
        assertEquals(HidAction.MUTE, HidKeyMap.SCAN_DEFAULT[145])
    }

    @Test
    fun specHoldsIds() {
        val spec = HidRemoteSpec(0x1d5a, 0xc580, listOf("TV BLE Remote"))
        assertEquals(0x1d5a, spec.vendorId)
        assertEquals(0xc580, spec.productId)
        assertTrue(spec.names.contains("TV BLE Remote"))
        assertFalse(spec.names.isEmpty())
    }
}
