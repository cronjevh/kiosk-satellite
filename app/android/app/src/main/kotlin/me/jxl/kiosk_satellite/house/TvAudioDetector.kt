package me.jxl.kiosk_satellite.house

import kotlin.math.log10
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Port of VACA's lounge TV acoustic detector (raw pre-DSP mic, 20 ms frames).
 * JVM-testable; clock injectable.
 */
class TvAudioDetector(
    private val sampleRate: Int = 16_000,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    data class Snapshot(
        val levelDb: Double,
        val floorDb: Double,
        val activeFraction: Double,
        val fastDb: Double,
        val present: Boolean,
        val continuousFraction: Double,
        val speakerBlocking: Boolean,
        val warm: Boolean,
    )

    companion object {
        private const val FRAME_MS = 20
        private const val WINDOW_SECONDS = 10
        private const val SHORT_WINDOW_SECONDS = 3
        private const val FAST_WINDOW_MS = 500
        private const val CONTINUOUS_WINDOW_MS = 1_500
        private const val CONTINUOUS_FRACTION = 0.80
        private const val BLOCK_FRACTION = 0.60
        private const val ACTIVE_DB = 8.0
        private const val SPEAKER_MIN_DB = -68.0
        private const val QUIET_DB = 12.0
        private const val OFF_HOLD_MS = 8_000L
        private const val ON_FRACTION = 0.50
        private const val WARMUP_MS = 1_500L
        private const val FLOOR_FALL = 0.30
        private const val FLOOR_RISE = 1.0e-4
    }

    private val frameSize = sampleRate * FRAME_MS / 1000
    private val windowFrames = WINDOW_SECONDS * 1000 / FRAME_MS
    private val shortFrames = SHORT_WINDOW_SECONDS * 1000 / FRAME_MS
    private val fastFrames = FAST_WINDOW_MS / FRAME_MS
    private val continuousFrames = CONTINUOUS_WINDOW_MS / FRAME_MS

    private val lock = Any()
    private val frame = FloatArray(frameSize)
    private var framePos = 0
    private val ring = FloatArray(windowFrames)
    private var ringPos = 0
    private var ringCount = 0
    private var framesSeen = 0L
    private var floorDb = -85.0
    private var present = false
    private var quietSinceMs = 0L

    fun feed(samples: FloatArray, length: Int = samples.size) {
        var i = 0
        synchronized(lock) {
            while (i < length) {
                val n = min(frameSize - framePos, length - i)
                System.arraycopy(samples, i, frame, framePos, n)
                framePos += n
                i += n
                if (framePos == frameSize) {
                    framePos = 0
                    processFrameLocked()
                }
            }
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) { snapshotLocked() }

    fun recentMedianDb(windowSeconds: Double): Double = loudLevelDb(windowSeconds, 0.50)

    fun loudLevelDb(windowSeconds: Double = 2.0, percentile: Double = 0.90): Double =
        synchronized(lock) {
            val frames = (windowSeconds * 1000.0 / FRAME_MS).toInt().coerceAtLeast(1)
            val n = min(frames, ringCount)
            if (n <= 0) return -100.0
            val values = DoubleArray(n)
            for (k in 1..n) {
                val idx = (ringPos - k + windowFrames) % windowFrames
                values[k - 1] = ring[idx].toDouble()
            }
            values.sort()
            values[((n - 1) * percentile).toInt().coerceIn(0, n - 1)]
        }

    private fun processFrameLocked() {
        var sum = 0.0
        for (s in frame) sum += s * s
        val rms = sqrt(sum / frameSize)
        val db = (20.0 * log10(if (rms < 1e-7) 1e-7 else rms)).coerceAtLeast(-100.0)
        floorDb = if (db < floorDb) {
            floorDb + (db - floorDb) * FLOOR_FALL
        } else if (!present) {
            floorDb + FLOOR_RISE
        } else {
            floorDb
        }
        ring[ringPos] = db.toFloat()
        ringPos = (ringPos + 1) % windowFrames
        if (ringCount < windowFrames) ringCount++
        framesSeen++
        val now = nowMs()
        if (!present) {
            if (framesSeen * FRAME_MS >= WARMUP_MS) {
                val fraction = activeFractionLocked(shortFrames)
                if (fraction >= ON_FRACTION && isSpeakerFrame(fastLevelLocked())) {
                    present = true
                    quietSinceMs = 0L
                }
            }
        } else {
            if (fastLevelLocked() < floorDb + QUIET_DB) {
                if (quietSinceMs == 0L) quietSinceMs = now
                if (now - quietSinceMs >= OFF_HOLD_MS) {
                    present = false
                    quietSinceMs = 0L
                }
            } else {
                quietSinceMs = 0L
            }
        }
    }

    private fun isSpeakerFrame(db: Double): Boolean =
        db > floorDb + ACTIVE_DB && db > SPEAKER_MIN_DB

    private fun activeFractionLocked(window: Int): Double {
        val n = min(window, ringCount)
        if (n <= 0) return 0.0
        var active = 0
        for (k in 1..n) {
            val idx = (ringPos - k + windowFrames) % windowFrames
            if (isSpeakerFrame(ring[idx].toDouble())) active++
        }
        return active.toDouble() / n
    }

    private fun fastLevelLocked(): Double {
        val n = min(fastFrames, ringCount)
        if (n <= 0) return -100.0
        val values = DoubleArray(n)
        for (k in 1..n) {
            val idx = (ringPos - k + windowFrames) % windowFrames
            values[k - 1] = ring[idx].toDouble()
        }
        values.sort()
        return values[n / 2]
    }

    private fun speakerBlockingLocked(): Boolean =
        present && (activeFractionLocked(shortFrames) >= BLOCK_FRACTION ||
            activeFractionLocked(continuousFrames) >= CONTINUOUS_FRACTION)

    private fun snapshotLocked(): Snapshot {
        val level = if (ringCount <= 0) {
            -100.0
        } else {
            val values = DoubleArray(ringCount)
            for (k in 1..ringCount) {
                val idx = (ringPos - k + windowFrames) % windowFrames
                values[k - 1] = ring[idx].toDouble()
            }
            values.sort()
            values[ringCount / 2]
        }
        return Snapshot(
            levelDb = level,
            floorDb = floorDb,
            activeFraction = activeFractionLocked(shortFrames),
            fastDb = fastLevelLocked(),
            present = present,
            continuousFraction = activeFractionLocked(continuousFrames),
            speakerBlocking = speakerBlockingLocked(),
            warm = framesSeen * FRAME_MS >= WARMUP_MS,
        )
    }
}
