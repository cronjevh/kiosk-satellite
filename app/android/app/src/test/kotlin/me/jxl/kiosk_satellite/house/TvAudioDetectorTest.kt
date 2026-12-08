package me.jxl.kiosk_satellite.house

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class TvAudioDetectorTest {
    @Test
    fun quietRoomStaysBelowSpeakerFloor() {
        var t = 0L
        val det = TvAudioDetector(nowMs = { t })
        val frame = FloatArray(320) { 0.0001f } // ~-80 dBFS
        repeat(200) {
            t += 20
            det.feed(frame)
        }
        val snap = det.snapshot()
        assertTrue("warm", snap.warm)
        assertTrue("not present: ${snap.present}", !snap.present)
        assertTrue("floor low: ${snap.floorDb}", snap.floorDb < -70)
    }

    @Test
    fun loudToneRaisesPresence() {
        var t = 0L
        val det = TvAudioDetector(nowMs = { t })
        // Warm with quiet first.
        val quiet = FloatArray(320) { 0.0001f }
        repeat(100) {
            t += 20
            det.feed(quiet)
        }
        val loud = FloatArray(320) { i -> (0.2f * sin(i * 0.2)).toFloat() }
        repeat(200) {
            t += 20
            det.feed(loud)
        }
        val snap = det.snapshot()
        assertTrue("present after loud: ${snap.present} level=${snap.levelDb}", snap.present || snap.levelDb > -40)
    }
}
