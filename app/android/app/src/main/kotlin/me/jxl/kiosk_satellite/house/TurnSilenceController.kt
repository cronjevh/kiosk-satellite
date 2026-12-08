package me.jxl.kiosk_satellite.house

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import me.jxl.kiosk_satellite.VoiceIntentBridge

/**
 * Mute Hisense for a turn, wait until recent listen median is within margin of floor,
 * then fire VOICE_WAKE. Refuse after timeout and show a silence wait toast.
 *
 * Mic floor feeding is [onPcm]; until wired to the live mic path, acoustic wait may
 * time out and fall back to firing wake after mute only when silence is already armed
 * and the set reports muted.
 */
class TurnSilenceController(
    private val context: Context,
    private val config: HouseConfig,
    private val ha: HisenseHaClient,
    private val detector: TvAudioDetector = TvAudioDetector(),
) {
    companion object {
        private const val TAG = "TurnSilence"
    }

    @Volatile private var epoch = 0
    @Volatile private var mutedByUs = false
    private val main = Handler(Looper.getMainLooper())

    fun onPcm(samples: FloatArray, length: Int = samples.size) {
        detector.feed(samples, length)
    }

    fun requestTurn(source: String) {
        val myEpoch = ++epoch
        Thread({
            try {
                runTurn(myEpoch, source)
            } catch (e: Exception) {
                Log.w(TAG, "turn failed: $e")
            }
        }, "TurnSilence").apply { isDaemon = true }.start()
    }

    fun cancel() {
        epoch++
        context.sendBroadcast(Intent(VoiceIntentBridge.ACTION_CANCEL).setPackage(context.packageName))
        restore("cancel")
    }

    fun onVoiceEnded() {
        restore("voice-ended")
    }

    private fun runTurn(myEpoch: Int, source: String) {
        Log.i(TAG, "turn requested by $source")
        val snap = detector.snapshot()
        val needMute = config.wakeOff && ha.isSilenceArmed() && (ha.isTvOn() || snap.present)
        if (needMute) {
            show("Waiting for silence")
            ha.postTurnMute()
            mutedByUs = true
            val deadline = System.currentTimeMillis() + config.silenceTimeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (myEpoch != epoch) {
                    restoreUnconfirmed()
                    return
                }
                val floor = detector.snapshot().floorDb
                val recent = detector.recentMedianDb(0.16)
                if (recent <= floor + config.usableMarginDb) {
                    Log.i(TAG, "room quiet enough (recent=$recent floor=$floor)")
                    fireWake()
                    return
                }
                // Sensor-only shortcut while mic feed is still stubbed.
                if (ha.readMutedNow() == true && !snap.warm) {
                    Log.i(TAG, "mute confirmed by HA; mic floor not warm yet — firing wake")
                    fireWake()
                    return
                }
                Thread.sleep(100)
            }
            Log.w(TAG, "silence timeout; refusing turn")
            show("Please try again when it's quieter")
            restore("too-noisy")
            return
        }
        fireWake()
    }

    private fun fireWake() {
        context.sendBroadcast(
            Intent(VoiceIntentBridge.ACTION_WAKE)
                .setPackage(context.packageName)
                .putExtra("slot", 1),
        )
    }

    private fun restore(reason: String) {
        if (!mutedByUs) return
        mutedByUs = false
        ha.postTurnUnmute()
        Log.i(TAG, "unmute after $reason")
    }

    private fun restoreUnconfirmed() {
        if (!mutedByUs) return
        mutedByUs = false
        ha.postTurnUnmute()
    }

    private fun show(msg: String) {
        main.post {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}
