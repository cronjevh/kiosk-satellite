package me.jxl.kiosk_satellite.house

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewAssistRingTest {
    private val views = listOf(
        ViewAssistRing.View("clock", "Clock"),
        ViewAssistRing.View("music", "Music"),
        ViewAssistRing.View("camera?camera=camera.144_bhz_co_za&timeout=60", "Camera"),
    )

    @Test
    fun indexOnClock() {
        assertEquals(0, ViewAssistRing.indexFor("/view-assist/clock", "/view-assist", views))
    }

    @Test
    fun indexOnCameraLeaf() {
        assertEquals(2, ViewAssistRing.indexFor("/view-assist/camera", "/view-assist", views))
    }

    @Test
    fun stepWraps() {
        assertEquals(0, ViewAssistRing.step(2, 1, views))
        assertEquals(2, ViewAssistRing.step(0, -1, views))
    }

    @Test
    fun offRing() {
        assertEquals(-1, ViewAssistRing.indexFor("/lovelace/home", "/view-assist", views))
    }
}
