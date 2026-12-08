package me.jxl.kiosk_satellite.house

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseConfigParseTest {
    @Test
    fun parsesEntitiesWithoutToken() {
        val cfg = HouseConfig.parse(
            """
            {
              "ha_base_url": "http://192.168.0.117:8123",
              "entities": {
                "tv_power": "binary_sensor.hisense_tv_power",
                "tv_muted": "binary_sensor.hisense_tv_muted"
              },
              "webhooks": { "turn": "example" },
              "remote": { "vendor_id": "0x1d5a", "product_id": "0xc580", "name": "TV BLE Remote" },
              "silence": { "usable_margin_db": 10, "timeout_ms": 10000 },
              "assist": { "wake_off": true }
            }
            """.trimIndent(),
        )
        assertEquals("http://192.168.0.117:8123", cfg.haBaseUrl)
        assertEquals(0x1d5a, cfg.remoteVendorId)
        assertEquals(0xc580, cfg.remoteProductId)
        assertTrue(cfg.wakeOff)
        assertEquals(10.0, cfg.usableMarginDb, 0.01)
        assertEquals("example", cfg.turnWebhookId)
    }
}
